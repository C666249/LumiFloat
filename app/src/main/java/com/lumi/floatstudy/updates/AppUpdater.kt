package com.lumi.floatstudy.updates

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

/** GitHub Releases updater. Does not fetch credentials, execute arbitrary URLs or install silently.
 * Downloaded APK must have the SAME Android package and signing certificate as installed app. */
data class UpdateState(
    val phase: Phase = Phase.IDLE,
    val title: String = "",
    val detail: String = "",
    val progress: Int = 0
)
enum class Phase { IDLE, CHECKING, AVAILABLE, DOWNLOADING, READY, CURRENT, ERROR }

private data class ReleaseAsset(val tag: String, val name: String, val url: String,
    val size: Long, val sha256: String?)

object UpdateRepository {
    private const val FILE = "lumi_updates_v1"
    private const val KEY = "repository"
    const val DEFAULT = "C666249/LumiFloat"

    fun get(context: Context): String = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        .getString(KEY, DEFAULT).orEmpty().ifBlank { DEFAULT }

    fun set(context: Context, value: String): Boolean {
        val trimmed = value.trim().removePrefix("https://github.com/").trimEnd('/')
        if (!UpdatePolicy.validRepository(trimmed)) return false
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY, trimmed).apply()
        return true
    }
}

object AppUpdater {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(UpdateState())
    val state = _state.asStateFlow()
    private var candidate: ReleaseAsset? = null
    private var download: File? = null
    private var busy = false

    fun reset() { if (!busy) { candidate = null; download = null; _state.value = UpdateState() } }

    fun check(context: Context) {
        if (busy) return
        busy = true
        candidate = null
        download = null
        _state.value = UpdateState(Phase.CHECKING, "正在检查版本", "连接 GitHub Releases…")
        val app = context.applicationContext
        scope.launch(Dispatchers.IO) {
            try {
                val repo = UpdateRepository.get(app)
                val url = "https://api.github.com/repos/$repo/releases/latest"
                val request = Request.Builder().url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "LumiFloat-Android-Updater")
                    .build()
                val response = client.newCall(request).execute().use { resp ->
                    if (resp.code == 404) throw IllegalStateException("尚未找到公开 Release。请先创建公开 GitHub 仓库并发布签名 APK。")
                    if (!resp.isSuccessful) throw IllegalStateException("GitHub 检查失败：HTTP ${resp.code}")
                    resp.body?.string() ?: throw IllegalStateException("GitHub 没有返回版本信息")
                }
                val release = JSONObject(response)
                val tag = release.optString("tag_name").removePrefix("v").removePrefix("V")
                val current = currentVersion(app)
                if (UpdatePolicy.compareVersion(tag, current) <= 0) {
                    _state.value = UpdateState(Phase.CURRENT, "已是最新版本", "当前 $current · 线上 $tag")
                    return@launch
                }
                val assets = release.optJSONArray("assets")
                    ?: throw IllegalStateException("新版本尚未上传 APK")
                val mark = if (app.packageName.endsWith(".beta")) "beta" else "stable"
                val matches = (0 until assets.length()).map { assets.getJSONObject(it) }
                    .filter { it.optString("name").endsWith(".apk", ignoreCase = true) }
                val chosen = matches.firstOrNull { it.optString("name").lowercase(Locale.ROOT).contains(mark)
                    && !it.optString("name").contains("debug", ignoreCase = true) }
                    ?: throw IllegalStateException("Release 缺少 $mark 的签名 Release APK")
                val address = chosen.optString("browser_download_url")
                if (!UpdatePolicy.allowedAssetUrl(address))
                    throw IllegalStateException("更新地址不符合 GitHub 下载安全规则")
                val sz = chosen.optLong("size", 0)
                if (sz !in 1L..(250L * 1024 * 1024))
                    throw IllegalStateException("APK 体积无效或超过 250MB")
                val digest = chosen.optString("digest").takeIf { it.startsWith("sha256:") }
                    ?.removePrefix("sha256:")?.lowercase(Locale.ROOT)
                candidate = ReleaseAsset(tag, chosen.optString("name"), address, sz, digest)
                _state.value = UpdateState(Phase.AVAILABLE, "发现新版 $tag",
                    "${chosen.optString("name")} · ${sz / 1024 / 1024} MB")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                _state.value = UpdateState(Phase.ERROR, "检查失败", e.message ?: "未知错误")
            } finally { busy = false }
        }
    }

    fun download(context: Context) {
        if (busy) return
        val item = candidate ?: return
        busy = true
        val app = context.applicationContext
        _state.value = UpdateState(Phase.DOWNLOADING, "正在下载签名安装包", item.name, 0)
        scope.launch(Dispatchers.IO) {
            val folder = File(app.cacheDir, "updates").apply { mkdirs() }
            val part = File(folder, "incoming.apk.part")
            val done = File(folder, "verified-update.apk")
            try {
                val response = client.newCall(Request.Builder().url(item.url)
                    .header("User-Agent", "LumiFloat-Android-Updater").build()).execute()
                response.use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("下载失败：HTTP ${resp.code}")
                    val input = resp.body?.byteStream() ?: throw IllegalStateException("下载内容为空")
                    val digest = MessageDigest.getInstance("SHA-256")
                    var total = 0L
                    var lastTick = 0L
                    FileOutputStream(part).use { out ->
                        input.use { stream ->
                            val block = ByteArray(64 * 1024)
                            while (true) {
                                val n = stream.read(block)
                                if (n < 0) break
                                total += n
                                if (total > 250L * 1024 * 1024) throw IllegalStateException("安装包超出大小限制")
                                digest.update(block, 0, n)
                                out.write(block, 0, n)
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastTick > 130L) {
                                    lastTick = now
                                    _state.value = UpdateState(Phase.DOWNLOADING,
                                        "正在下载 · ${total / 1024 / 1024} MB",
                                        item.name, (total * 100 / item.size).toInt().coerceIn(0, 99))
                                }
                            }
                        }
                        out.fd.sync()
                    }
                    if (total != item.size) throw IllegalStateException("下载体积不符，请重试")
                    val actual = digest.digest().joinToString("") { "%02x".format(it) }
                    if (item.sha256 != null && !actual.equals(item.sha256, ignoreCase = true))
                        throw IllegalStateException("SHA-256 校验失败，已拒绝安装")
                }
                if (!part.renameTo(done)) throw IllegalStateException("安装包写入失败")
                validateApk(app, done)
                download = done
                _state.value = UpdateState(Phase.READY, "已验证安装包", "签名与包名均匹配 · 点击安装", 100)
            } catch (e: CancellationException) { part.delete(); throw e }
            catch (e: Exception) {
                part.delete(); done.delete()
                _state.value = UpdateState(Phase.ERROR, "下载或验证失败", e.message ?: "请检查网络")
            } finally { busy = false }
        }
    }

    fun install(context: Context) {
        val file = download ?: return
        if (!file.exists()) { _state.value = UpdateState(Phase.ERROR, "安装失败", "安装包不存在，请重新下载"); return }
        try {
            validateApk(context, file)  // re-check immediately before handoff
            if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                _state.value = UpdateState(Phase.READY, "请授权安装更新", "在系统设置允许 Lumi 安装应用，返回后再次点击安装", 100)
                context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            }
            val uri = FileProvider.getUriForFile(context,
                "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent) // Android package installer shows the user's approval UI.
        } catch (e: Exception) {
            _state.value = UpdateState(Phase.ERROR, "安装失败", e.message ?: "无法打开安装器")
        }
    }

    private fun validateApk(context: Context, apk: File) {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
                    else PackageManager.GET_SIGNATURES
        @Suppress("DEPRECATION")
        val archive = pm.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: throw IllegalStateException("文件不是有效 APK")
        if (archive.packageName != context.packageName)
            throw IllegalStateException("安装包包名不匹配，已拒绝升级")
        @Suppress("DEPRECATION")
        val installed = pm.getPackageInfo(context.packageName, flags)
        @Suppress("DEPRECATION")
        val proposedCode = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode
                           else archive.versionCode.toLong()
        @Suppress("DEPRECATION")
        val existingCode = if (Build.VERSION.SDK_INT >= 28) installed.longVersionCode
                           else installed.versionCode.toLong()
        if (proposedCode <= existingCode)
            throw IllegalStateException("新 APK 版本号没有高于当前版本")
        if (signerDigests(archive) != signerDigests(installed) || signerDigests(archive).isEmpty())
            throw IllegalStateException("签名证书不一致！请使用手机现有版本的原签名重新构建")
    }

    private fun signerDigests(info: PackageInfo): Set<String> {
        @Suppress("DEPRECATION")
        val certs = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners
                    else info.signatures
        return certs.orEmpty().map {
            MessageDigest.getInstance("SHA-256").digest(it.toByteArray())
                .joinToString("") { b -> "%02x".format(b) }
        }.toSet()
    }

    private fun currentVersion(context: Context): String {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return info.versionName ?: "0.0.0"
    }


}
