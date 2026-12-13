package com.lumi.floatstudy.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** No keys are hardcoded or included in a backup. Keys are AES-GCM encrypted at rest. */
class SecureSettings(private val context: Context) {
    private val prefs = context.getSharedPreferences("lumi_v1", Context.MODE_PRIVATE)
    private val alias = "LumiApiKeyV1"

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(alias, null) as? SecretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build())
        return gen.generateKey()
    }

    fun getKey(id: String): String { return try {
        val blob = prefs.getString("key_$id", null) ?: return ""
        val data = Base64.decode(blob, Base64.NO_WRAP)
        if (data.size < 13) return ""
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, data.copyOfRange(0, 12)))
        String(cipher.doFinal(data.copyOfRange(12, data.size)), Charsets.UTF_8)
    } catch (_: Exception) { "" }
    }

    fun setKey(id: String, value: String) {
        if (value.isBlank()) { prefs.edit().remove("key_$id").apply(); return }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val bytes = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        prefs.edit().putString("key_$id", Base64.encodeToString(bytes, Base64.NO_WRAP)).apply()
    }

    fun models(): List<AiModel> {
        val initial = listOf(
            AiModel("agnes", "Agnes Flash", "https://apihub.agnes-ai.com/v1", "agnes-3.0-flash", true),
            AiModel("deepseek", "DeepSeek Flash", "https://api.deepseek.com", "deepseek-flash", true)
        )
        val raw = prefs.getString("models", "") ?: ""
        if (raw.isBlank()) return initial
        return try {
            val arr = JSONArray(raw)
            val loaded = (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                AiModel(o.getString("id"), o.getString("title"), o.getString("baseUrl"),
                    o.getString("modelId"), o.optBoolean("vision"), o.optInt("maxTokens", 1100))
            }
            // One-time, narrowly scoped migration for the exact built-in Agnes 3 Flash preset.
            // Do not turn on vision for a user's custom model or overwrite later choices.
            if (!prefs.getBoolean("agnes_vision_preset_migrated_v058", false)) {
                val upgraded = loaded.map { item ->
                    if (item.id == "agnes" && item.modelId == "agnes-3.0-flash" &&
                        item.baseUrl.trimEnd('/') == "https://apihub.agnes-ai.com/v1" && !item.vision)
                        item.copy(vision = true) else item
                }
                saveModels(upgraded)
                prefs.edit().putBoolean("agnes_vision_preset_migrated_v058", true).apply()
                upgraded.ifEmpty { initial }
            } else loaded.ifEmpty { initial }
        } catch (_: Exception) { initial }
    }

    fun saveModels(models: List<AiModel>) {
        val arr = JSONArray()
        models.forEach { m -> arr.put(JSONObject().put("id", m.id).put("title", m.title)
            .put("baseUrl", m.baseUrl).put("modelId", m.modelId).put("vision", m.vision)
            .put("maxTokens", m.maxTokens)) }
        prefs.edit().putString("models", arr.toString()).apply()
    }

    var selected: String
        get() = prefs.getString("selected", "agnes") ?: "agnes"
        set(v) { prefs.edit().putString("selected", v).apply() }

    var preferVision: Boolean
        get() = prefs.getBoolean("preferVision", false)
        set(v) { prefs.edit().putBoolean("preferVision", v).apply() }

    var includeCache: Boolean
        get() = prefs.getBoolean("includeCache", true)
        set(v) { prefs.edit().putBoolean("includeCache", v).apply() }
}
