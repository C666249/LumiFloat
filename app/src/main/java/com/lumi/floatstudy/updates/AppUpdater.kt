package com.lumi.floatstudy.updates

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** GitHub Releases updater. Does not fetch credentials, execute arbitrary URLs or install silently.
 * Downloaded APK must have the SAME Android package and signing certificate as installed app. */
data class UpdateState(
    val phase: Phase = Phase.IDLE,
    val title: String = "",
    val detail: String = "",
    val progress: Float = 0f
)
enum class Phase { IDLE, CHECKING, AVAILABLE, DOWNLOADING, VERIFYING, READY, HANDED_OFF, CURRENT, ERROR }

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
        .callTimeout(5, TimeUnit.MINUTES)
        .followRedirects(true).followSslRedirects(false)
        .addNetworkInterceptor { chain ->
            val req = chain.request()
            val original = chain.call().request().url
            val url = req.url
            // Initial URLs are canonical and caller-bound. Only GitHub's HTTPS
            // signed asset CDNs are permitted to receive redirect requests.
            if (!url.isHttps || url.port != 443 || url.username.isNotEmpty() || url.password.isNotEmpty() ||
                (url != original && (original.host != "github.com" ||
                    url.host !in setOf("release-assets.githubusercontent.com", "objects.githubusercontent.com"))))
                throw java.io.IOException("拒绝更新来源重定向")
            chain.proceed(req)
        }
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(UpdateState())
    val state = _state.asStateFlow()
    @Volatile private var candidate: ReleaseAsset? = null
    @Volatile private var download: File? = null
    @Volatile private var busy = false

    internal fun status(update: UpdateState) {
        download = null
        candidate = null
        _state.value = update
    }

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
                InstallHandoff.cleanup(app)
                check(InstallHandoff.active(app) < 0) { "请先确认或取消系统中的安装请求" }
                val repo = UpdateRepository.get(app)
                require(UpdatePolicy.validRepository(repo) && app.packageName == StableRelease.PACKAGE) {
                    "请先确认更新仓库与应用通道"
                }
                val release = JSONObject(readSmall("https://api.github.com/repos/$repo/releases/latest",
                    1_048_576).toString(Charsets.UTF_8))
                val installed = installedInfo(app)
                val signer = signerDigests(installed).singleOrNull()
                    ?: throw IllegalStateException("无法确认当前应用签名")
                val item = StableRelease.read(repo, release, signer) { readSmall(it, 65536) }
                val current = installed.versionName.orEmpty()
                check(repo == UpdateRepository.get(app)) { "更新仓库已变化，请重新检查" }
                if (item.code <= code(installed)) {
                    check(UpdatePolicy.compareVersion(item.version, current) <= 0) { "线上版本号与版本编码不一致" }
                    _state.value = UpdateState(Phase.CURRENT, "已是最新版本", "当前 $current · 线上 ${item.version}")
                    return@launch
                }
                check(UpdatePolicy.compareVersion(item.version, current) > 0) { "线上版本号与版本编码不一致" }
                candidate = item
                _state.value = UpdateState(Phase.AVAILABLE, "发现新版 ${item.version}",
                    "${item.name} · ${item.size / 1024 / 1024} MB")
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
        _state.value = UpdateState(Phase.DOWNLOADING, "正在下载签名安装包", item.name, 0f)
        scope.launch(Dispatchers.IO) {
            val folder = File(app.cacheDir, "updates").apply { mkdirs() }
            val part = File(folder, "incoming.apk.part")
            val done = File(folder, "verified-update.apk")
            try {
                check(item.repo == UpdateRepository.get(app)) { "更新仓库已变化，请重新检查" }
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
                                if (total > item.size) throw IllegalStateException("安装包超出大小限制")
                                digest.update(block, 0, n)
                                out.write(block, 0, n)
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastTick > 130L) {
                                    lastTick = now
                                    _state.value = UpdateState(Phase.DOWNLOADING,
                                        "正在下载 · ${total / 1024 / 1024} MB",
                                        item.name, (total * 1000 / item.size).coerceAtMost(999L) / 10f)
                                }
                            }
                        }
                        out.fd.sync()
                    }
                    if (total != item.size) throw IllegalStateException("下载体积不符，请重试")
                    val actual = digest.digest().hex()
                    if (actual != item.sha256)
                        throw IllegalStateException("SHA-256 校验失败，已拒绝安装")
                }
                if (!part.renameTo(done)) throw IllegalStateException("安装包写入失败")
                _state.value = UpdateState(Phase.VERIFYING, "正在核对签名和版本", item.name, 100f)
                validateApk(app, done, item)
                download = done
                _state.value = UpdateState(Phase.READY, "已验证安装包", "摘要、签名、包名、版本匹配 · 点击安装", 100f)
            } catch (e: CancellationException) { part.delete(); throw e }
            catch (e: Exception) {
                part.delete(); done.delete()
                _state.value = UpdateState(Phase.ERROR, "下载或验证失败", e.message ?: "请检查网络")
            } finally { busy = false }
        }
    }

    /** Recheck the exact file off the UI thread on every hand-off, including after a
     * detour through unknown-sources permission. Only Android's installer can install. */
    fun install(context: Context) {
        if (busy) return
        val file = download ?: return
        val item = candidate ?: return
        busy = true
        _state.value = UpdateState(Phase.VERIFYING, "安装前复核文件", item.name, 100f)
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    item.verifyBytes(file)
                    validateApk(context, file, item)
                }
                check(item.repo == UpdateRepository.get(context)) { "更新仓库已变化，请重新检查" }
                if (!context.packageManager.canRequestPackageInstalls()) {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    _state.value = UpdateState(Phase.READY, "请授权安装更新", "允许后返回并再次点击安装", 100f)
                    return@launch
                }
                _state.value = UpdateState(Phase.VERIFYING, "正在写入系统安装会话", item.name, 100f)
                withContext(Dispatchers.IO) {
                    InstallHandoff.submit(context.applicationContext, item, file)
                }
                // The OS can reply before submit() returns. Don't overwrite a terminal callback.
                if (_state.value.phase == Phase.VERIFYING) {
                    status(UpdateState(Phase.HANDED_OFF, "已交给系统安装器", "请按系统提示确认，不要卸载原应用", 100f))
                }
            } catch (e: Exception) {
                download = null
                file.delete()
                _state.value = UpdateState(Phase.ERROR, "安装未完成", e.message ?: "无法打开安装器")
            } finally { busy = false }
        }
    }

    private fun readSmall(url: String, limit: Long): ByteArray {
        val request = Request.Builder().url(url)
            .header("User-Agent", "LumiFloat-Android-Updater").get().build()
        return client.newCall(request).execute().use { resp ->
            if (resp.code == 404) throw IllegalStateException("尚未发布可核验的 Stable 签名版")
            check(resp.isSuccessful) { "GitHub 检查失败：HTTP ${resp.code}" }
            val source = requireNotNull(resp.body).source()
            check(!source.request(limit + 1)) { "版本信息过大" }
            source.readByteArray()
        }
    }

    @Suppress("DEPRECATION")
    private fun code(info: PackageInfo): Long = if (Build.VERSION.SDK_INT >= 28)
        info.longVersionCode else info.versionCode.toLong()

    @Suppress("DEPRECATION")
    private val flags = if (Build.VERSION.SDK_INT >= 28)
        PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

    @Suppress("DEPRECATION")
    private fun installedInfo(app: Context) = app.packageManager.getPackageInfo(app.packageName, flags)

    private fun validateApk(context: Context, apk: File, item: ReleaseAsset) {
        check(item.repo == UpdateRepository.get(context) && context.packageName == StableRelease.PACKAGE) {
            "应用或更新仓库已变化，请重新检查"
        }
        @Suppress("DEPRECATION")
        val archive = context.packageManager.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: throw IllegalStateException("文件不是有效 APK")
        val installed = installedInfo(context)
        item.verifyIdentity(archive.packageName, code(archive), archive.versionName,
            signerDigests(archive), code(installed), signerDigests(installed))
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

}
