package com.lumi.floatstudy.capture

import com.lumi.floatstudy.core.AiModel
import com.lumi.floatstudy.core.ApiUrl

/** A screen tap can only be consumed once, on the originally authorised provider.
 * A model result or a restored Activity never grants another capture. */
data class VisionTarget(val profile: String, val model: String, val endpoint: String) {
    val key get() = listOf(profile, model, endpoint).joinToString("") { "${it.length}:$it" }
    companion object {
        fun from(model: AiModel?): VisionTarget? {
            if (model == null || !model.acceptsImages || model.modelId.isBlank()) return null
            return VisionTarget(model.id, model.modelId, ApiUrl.endpoint(model.baseUrl) ?: return null)
        }
    }
}

class VisionPermit(val target: VisionTarget?, private val issuedMs: Long) {
    private var spent = false
    @Synchronized fun consume(current: VisionTarget?, nowMs: Long): Boolean {
        if (spent) return false
        spent = true
        return target != null && current == target && nowMs - issuedMs in 0..120_000L
    }
}

/** Keep a short-lived retry only after a failed user-initiated request. */
data class RetryFrame(val path: String, val target: VisionTarget, val issuedMs: Long,
                      val wholeScreen: Boolean) {
    fun matches(current: VisionTarget?, nowMs: Long) =
        current == target && nowMs - issuedMs in 0 until TTL_MS
    companion object { const val TTL_MS = 300_000L }
}
