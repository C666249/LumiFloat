package com.lumi.floatstudy.core

enum class WorkStage { IDLE, RECOGNIZING, THINKING, DONE, FAILED, CANCELLED }

data class AiModel(
    val id: String,
    val title: String,
    val baseUrl: String,
    val modelId: String,
    val vision: Boolean,
    val maxTokens: Int = 1100
) {
    /** Only opt-in custom providers or exact documented DeepSeek models accept pictures. */
    val acceptsImages: Boolean get() {
        if (!vision || modelId.isBlank()) return false
        val endpoint = ApiUrl.endpoint(baseUrl) ?: return false
        val host = java.net.URI(endpoint).host.lowercase()
        return when (host) {
            "api.deepseek.com" -> modelId in setOf("deepseek-flash", "deepseek-v4-flash-vision-exp")
            "apihub.agnes-ai.com" -> modelId in setOf("agnes-3.0-flash", "agnes-2.5-flash", "agnes-2.0-flash")
            else -> true // Only when explicitly enabled for this custom gateway.
        }
    }
}

data class Answer(
    val answer: String,
    val question: String,
    val analysis: String,
    val provider: String,
    val time: Long = System.currentTimeMillis()
)

data class WorkUi(
    val stage: WorkStage = WorkStage.IDLE,
    val question: String = "",
    val answer: Answer? = null,
    val selectedModel: String = "agnes",
    val error: String = "",
    val fromCache: Boolean = false,
    val screenshotPath: String? = null,
    val directImage: Boolean = false,
    val batchResults: List<Answer> = emptyList(),
    val chatTurns: List<ChatTurn> = emptyList(),
    val chatLoading: Boolean = false,
    val chatError: String = "",
    // Monotonic timestamps, never wall-clock time: correct across clock changes.
    val solveStartedElapsedMs: Long? = null,
    val solveElapsedMs: Long? = null,
    val chatStartedElapsedMs: Long? = null,
    val chatElapsedMs: Long? = null
)

object ApiUrl {
    fun endpoint(base: String): String? {
        return try {
            val u = java.net.URI(base.trim().trimEnd('/'))
            if (u.scheme != "https" || u.host.isNullOrBlank() || u.userInfo != null ||
                u.query != null || u.fragment != null || u.port !in -1..65535) null
            else {
                val safe = u.toASCIIString().trimEnd('/')
                if (safe.endsWith("/chat/completions")) safe else "$safe/chat/completions"
            }
        } catch (_: Exception) { null }
    }
}
