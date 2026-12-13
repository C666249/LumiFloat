package com.lumi.floatstudy.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

class History(context: Context) {
    private val prefs = context.getSharedPreferences("lumi_history", Context.MODE_PRIVATE)
    fun all(): List<Answer> = try {
        val arr = JSONArray(prefs.getString("items", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Answer(o.getString("answer"), o.getString("question"), o.getString("analysis"),
                o.getString("provider"), o.getLong("time"))
        }
    } catch (_: Exception) { emptyList() }

    private fun normal(s: String) = s.lowercase().replace(Regex("\\s+"), "")
        .replace(Regex("[，。！？、;；:：]"), "")

    fun find(question: String, provider: String): Answer? =
        all().firstOrNull { normal(it.question) == normal(question) && it.provider == provider }

    fun insert(a: Answer) {
        // Keep only the latest answer for a normalized question + model; capped at 100.
        val newest = listOf(a) + all().filterNot {
            normal(it.question) == normal(a.question) && it.provider == a.provider
        }.take(99)
        val array = JSONArray()
        newest.forEach { item -> array.put(JSONObject().put("answer", item.answer)
            .put("question", item.question).put("analysis", item.analysis)
            .put("provider", item.provider).put("time", item.time)) }
        prefs.edit().putString("items", array.toString()).apply()
    }
    fun clear() { prefs.edit().remove("items").apply() }
}
