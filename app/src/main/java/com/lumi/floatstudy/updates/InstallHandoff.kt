package com.lumi.floatstudy.updates

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import java.io.File
import java.security.MessageDigest

/** No exportable APK URI. Hand the system a verified snapshot, never a mutable cache path. */
internal object InstallHandoff {
    const val ACTION = "com.lumi.floatstudy.UPDATE_STATUS"
    private const val SESSION = "session"
    private const val STAGED = "staged"
    private const val TIME = "created"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("lumi_install_v1", Context.MODE_PRIVATE)
    private fun installer(ctx: Context) = ctx.packageManager.packageInstaller
    fun active(ctx: Context) = prefs(ctx).getInt(SESSION, -1)
    fun clear(ctx: Context) { prefs(ctx).edit().clear().apply() }

    fun abandon(ctx: Context, id: Int) {
        runCatching { installer(ctx).abandonSession(id) }
        if (active(ctx) == id) clear(ctx)
    }

    /** Run at process start (and before checking again). Never orphan a half-written
     * session. Leave a recently submitted system confirmation in the user's hands. */
    fun cleanup(ctx: Context) {
        val folder = File(ctx.cacheDir, "updates")
        listOf("incoming.apk.part", "verified-update.apk").forEach { File(folder,it).delete() }
        val id = active(ctx)
        if (id < 0) return
        val info = runCatching { installer(ctx).getSessionInfo(id) }.getOrNull()
        val age = System.currentTimeMillis() - prefs(ctx).getLong(TIME, 0L)
        if (info == null) clear(ctx)
        else if (!prefs(ctx).getBoolean(STAGED, false) || age !in 0..3_600_000L) abandon(ctx, id)
    }

    fun submit(ctx: Context, item: ReleaseAsset, file: File) {
        check(active(ctx) < 0) { "另一个更新已交给系统，请先完成或取消" }
        val settings = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(StableRelease.PACKAGE)
            setSize(item.size)
            if (Build.VERSION.SDK_INT >= 31) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
        }
        val pi = installer(ctx)
        val id = pi.createSession(settings)
        var committed = false
        try {
            check(prefs(ctx).edit().putInt(SESSION, id).putLong(TIME, System.currentTimeMillis())
                .putBoolean(STAGED, false).commit()) { "无法记录系统安装会话" }
            pi.openSession(id).use { session ->
                val digest = MessageDigest.getInstance("SHA-256")
                session.openWrite("base.apk", 0L, item.size).use { out ->
                    file.inputStream().buffered().use { input ->
                        val bytes = ByteArray(65536)
                        var total = 0L
                        while (true) {
                            val n = input.read(bytes)
                            if (n < 0) break
                            total += n
                            check(total <= item.size) { "安装文件已变化" }
                            digest.update(bytes, 0, n)
                            out.write(bytes, 0, n)
                        }
                        check(total == item.size && digest.digest().hex() == item.sha256) { "写入系统时摘要不符" }
                    }
                    session.fsync(out)
                }
                file.delete()
                val callback = Intent(ctx, UpdateStatusReceiver::class.java).setAction(ACTION)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                val sender = PendingIntent.getBroadcast(ctx, id, callback, flags).intentSender
                check(prefs(ctx).edit().putBoolean(STAGED, true).commit()) { "无法保存安装会话状态" }
                session.commit(sender)
                committed = true
            }
        } finally {
            file.delete()
            if (!committed) abandon(ctx, id)
        }
    }
}

/** Only our explicit, non-exported callback receives the system's confirmation Intent. */
class UpdateStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != InstallHandoff.ACTION) return
        val id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        if (id < 0 || id != InstallHandoff.active(context)) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            try {
                @Suppress("DEPRECATION")
                val confirmation = requireNotNull(intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))
                context.startActivity(confirmation.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                AppUpdater.status(UpdateState(Phase.HANDED_OFF, "请在系统安装器中确认", "尚未安装", 100f))
            } catch (_: Exception) {
                InstallHandoff.abandon(context, id)
                AppUpdater.status(UpdateState(Phase.ERROR, "未打开系统安装器", "请在前台重新检查更新"))
            }
            return
        }
        InstallHandoff.clear(context)
        AppUpdater.status(when (status) {
            PackageInstaller.STATUS_SUCCESS -> UpdateState(Phase.CURRENT,"系统已确认安装","请重新打开应用核对版本",100f)
            PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateState(Phase.ERROR,"已取消安装","原应用和数据不受影响")
            else -> UpdateState(Phase.ERROR,"系统未完成安装","错误码 $status，请重新检查更新")
        })
    }
}
