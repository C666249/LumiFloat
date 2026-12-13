package com.lumi.floatstudy.updates

import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** A mutable "latest" lookup must resolve to one non-draft, version-pinned Stable release.
 * The APK and manifest each use a canonical URL in that exact repository and release.
 * Neither a filename substring nor a certificate shared by another app is sufficient. */
internal data class ReleaseAsset(
    val repo: String, val version: String, val code: Long,
    val name: String, val url: String, val size: Long, val sha256: String,
    val certificate: String, val commit: String
) {
    fun verifyBytes(file: File) {
        require(file.isFile && file.length() == size) { "安装包大小不符" }
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val bytes = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(bytes)
                if (n < 0) break
                digest.update(bytes, 0, n)
            }
        }
        require(digest.digest().hex() == sha256) { "安装包 SHA-256 不符，已拒绝安装" }
    }

    fun verifyIdentity(packageName: String, actualCode: Long, actualVersion: String?,
                       signers: Set<String>, installedCode: Long, installedSigners: Set<String>) {
        require(packageName == StableRelease.PACKAGE && actualCode == code && actualVersion == version &&
            actualCode > installedCode) { "安装包的包名或版本与目标版本不一致" }
        require(signers == setOf(certificate) && installedSigners == signers) {
            "签名不符，请使用与手机当前版本相同的原始签名"
        }
    }
}

internal fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

internal object StableRelease {
    const val PACKAGE = "com.lumi.floatstudy"
    const val MANIFEST = "stable-update.json"
    const val MAX_APK = 250L * 1024 * 1024
    private val versionRegex = Regex("(0|[1-9][0-9]{0,7})[.](0|[1-9][0-9]{0,7})[.](0|[1-9][0-9]{0,7})")
    private val digestRegex = Regex("[0-9a-f]{64}")

    fun read(repo: String, release: JSONObject, installedSigner: String,
             fetch: (url: String) -> ByteArray): ReleaseAsset {
        require(UpdatePolicy.validRepository(repo) &&
            release.opt("draft") == false && release.opt("prerelease") == false) { "不是正式发布版本" }
        val tag = release.getString("tag_name")
        val version = tag.removePrefix("v")
        require(tag == "v$version" && versionRegex.matches(version)) { "不是 Stable 正式版本标签" }
        val base = "https://github.com/$repo/releases/download/$tag/"
        val assets = release.getJSONArray("assets")
        fun asset(name: String): JSONObject {
            val item = (0 until assets.length()).map { assets.getJSONObject(it) }
                .singleOrNull { it.opt("name") == name }
            require(item != null && item.opt("browser_download_url") == base + name &&
                item.opt("state") == "uploaded") { "更新文件缺失、重名或下载来源不符" }
            return item
        }
        fun matchesDigest(obj: JSONObject, hash: String) {
            // GitHub may omit the metadata digest on older assets. The mandatory channel
            // hash is always checked, and any digest GitHub supplies must agree with it.
            require(obj.isNull("digest") || obj.opt("digest") == "sha256:$hash") {
                "GitHub 文件校验值不符"
            }
        }
        val metadata = asset(MANIFEST)
        val manifestSize = metadata.integer("size")
        require(manifestSize in 1..65536L) { "更新清单大小无效" }
        val bytes = fetch(base + MANIFEST)
        require(bytes.size.toLong() == manifestSize) { "更新清单大小不符" }
        matchesDigest(metadata, MessageDigest.getInstance("SHA-256").digest(bytes).hex())
        val doc = JSONObject(bytes.toString(Charsets.UTF_8))
        val name = "LumiFloat-Stable-V$version-Release.apk"
        val apk = asset(name)
        require(doc.integer("schema") == 1L && doc.opt("repository") == repo &&
            doc.opt("channel") == "stable" && doc.opt("packageName") == PACKAGE &&
            doc.opt("sourceBranch") == "main" && doc.opt("tag") == tag &&
            doc.opt("versionName") == version && doc.opt("apkUrl") == base + name) {
            "清单与当前仓库、正式通道或安装包不一致"
        }
        val digest = doc.getString("sha256")
        val cert = doc.getString("certSha256")
        val commit = doc.getString("sourceCommit")
        val size = doc.integer("size")
        val code = doc.integer("versionCode")
        require(code in 1..Int.MAX_VALUE.toLong() && size in 1..MAX_APK && apk.integer("size") == size &&
            commit.matches(Regex("[0-9a-f]{40}")) && digest.matches(digestRegex) &&
            cert.matches(digestRegex) && cert == installedSigner) {
            "版本、文件摘要或签名不匹配；请确认已安装原签名版本"
        }
        matchesDigest(apk, digest)
        return ReleaseAsset(repo, version, code, name, base + name, size, digest, cert, commit)
    }

    private fun JSONObject.integer(key: String): Long = when (val value = get(key)) {
        is Int -> value.toLong()
        is Long -> value
        else -> throw IllegalArgumentException("更新字段 $key 类型无效")
    }
}
