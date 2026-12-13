package com.lumi.floatstudy.updates

import java.net.URI

/** Pure safeguards: independently testable without Android or network. */
object UpdatePolicy {
    private val repository = Regex("^[A-Za-z0-9_.-]{1,39}/[A-Za-z0-9_.-]{1,100}$")
    fun validRepository(value: String): Boolean = repository.matches(value) &&
        value.split('/').all { it != "." && it != ".." && !it.endsWith(".git", true) }
    fun allowedAssetUrl(value: String): Boolean = try {
        val uri = URI(value)
        uri.scheme == "https" && uri.host == "github.com" && uri.userInfo == null &&
            uri.port == -1 && uri.rawQuery == null && uri.rawFragment == null &&
            uri.rawPath.matches(Regex("/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/releases/download/v[0-9]+[.][0-9]+[.][0-9]+/[A-Za-z0-9_.-]+[.]apk")) &&
            validRepository(uri.rawPath.substringAfter('/').substringBefore("/releases/"))
    } catch (_: Exception) { false }
    fun compareVersion(remote: String, local: String): Int {
        fun parts(s: String) = s.removePrefix("v").removePrefix("V")
            .split('-', '.').take(3).map { it.toIntOrNull() ?: 0 }
        val a = parts(remote); val b = parts(local)
        return (0..2).map { a.getOrElse(it) { 0 }.compareTo(b.getOrElse(it) { 0 }) }
            .firstOrNull { it != 0 } ?: 0
    }
}
