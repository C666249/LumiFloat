package com.lumi.floatstudy.updates

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class StableReleaseTest {
    private val repository = "C666249/LumiFloat"
    private val tag = "v0.5.10"
    private val name = "LumiFloat-Stable-V0.5.10-Release.apk"
    private val origin = "https://github.com/$repository/releases/download/$tag/"
    private val signer = "a".repeat(64)
    private val apk = byteArrayOf(7,2,3,4)
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).hex()
    private fun manifest() = JSONObject().put("schema",1).put("repository",repository)
        .put("tag",tag).put("sourceBranch","main").put("sourceCommit","2".repeat(40))
        .put("channel","stable").put("versionCode",22).put("versionName","0.5.10")
        .put("packageName","com.lumi.floatstudy").put("certSha256",signer)
        .put("apkUrl",origin + name).put("size",apk.size).put("sha256",hash(apk))
    private fun asset(file: String, bytes: ByteArray) = JSONObject().put("name",file)
        .put("browser_download_url",origin + file).put("size",bytes.size)
        .put("state","uploaded").put("digest","sha256:" + hash(bytes))
    private fun parse(doc: JSONObject = manifest(), mutate: (JSONObject) -> Unit = {}): ReleaseAsset {
        val bytes = doc.toString().toByteArray()
        val assets = JSONArray().put(asset(name,apk)).put(asset(StableRelease.MANIFEST,bytes))
        val release = JSONObject().put("draft",false).put("prerelease",false)
            .put("tag_name",tag).put("assets",assets)
        mutate(release)
        return StableRelease.read(repository,release,signer) {
            assertEquals(origin + StableRelease.MANIFEST,it)
            bytes
        }
    }
    @Test fun bindsDigestVersionAndSignerAndRechecksAfterInstallPrompt() {
        val valid = parse()
        valid.verifyIdentity(StableRelease.PACKAGE,22,"0.5.10",setOf(signer),21,setOf(signer))
        val file = File.createTempFile("fixture", ".test")
        try {
            file.writeBytes(apk)
            valid.verifyBytes(file)
            file.writeBytes(byteArrayOf(7,2,4,4)) // same length, swapped file after download
            assertThrows(IllegalArgumentException::class.java) { valid.verifyBytes(file) }
        } finally { file.delete() }
        fun nope(pkg: String = StableRelease.PACKAGE, version: String = "0.5.10",
                 code: Long = 22, installed: Long = 21, signers: Set<String> = setOf(signer)) {
            assertThrows(IllegalArgumentException::class.java) {
                valid.verifyIdentity(pkg,code,version,signers,installed,setOf(signer))
            }
        }
        nope(pkg="com.lumi.floatstudy.beta"); nope(version="1.0.0"); nope(code=23); nope(installed=22)
        nope(signers=emptySet()); nope(signers=setOf("b".repeat(64)))
    }
    @Test fun rejectsWrongSourceMalformedHashesAndCrossChannelAssets() {
        for ((key,value) in listOf("schema" to "1", "versionCode" to 22.9, "packageName" to "other",
            "tag" to "v0.5.11", "channel" to "beta","repository" to "other/LumiFloat",
            "apkUrl" to origin.replace("C666249","evil") + name, "apkUrl" to origin+"debug.apk",
            "sha256" to "b".repeat(64), "certSha256" to "c".repeat(64), "size" to 5,
            "sourceBranch" to "dev","sourceCommit" to "main")) {
            assertTrue(key,runCatching { parse(manifest().put(key,value)) }.isFailure)
        }
        assertTrue(runCatching { parse(manifest().apply { remove("sha256") }) }.isFailure)
        for ((k,v) in listOf("draft" to true, "prerelease" to true, "tag_name" to "0.5.10",
            "tag_name" to "v0.5.10-alpha")) {
            assertTrue(k,runCatching { parse { it.put(k,v) } }.isFailure)
        }
        assertTrue(runCatching { parse { it.getJSONArray("assets").put(asset(name,apk)) } }.isFailure)
        assertTrue(runCatching { parse { it.getJSONArray("assets").getJSONObject(1)
            .put("browser_download_url",origin.replace("C666249","evil")+StableRelease.MANIFEST) } }.isFailure)
        assertFalse(UpdatePolicy.validRepository("../LumiFloat"))
    }
    @Test fun absentGitHubDigestStillRequiresPinnedManifestDigest() {
        parse { it.getJSONArray("assets").getJSONObject(0).remove("digest") }
        assertTrue(runCatching { parse(manifest().put("sha256","")) {
            it.getJSONArray("assets").getJSONObject(0).remove("digest")
        } }.isFailure)
    }
}
