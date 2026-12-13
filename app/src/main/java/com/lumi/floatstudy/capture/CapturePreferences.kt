package com.lumi.floatstudy.capture

import android.content.Context
import com.lumi.floatstudy.core.AiModel
import com.lumi.floatstudy.core.StudyEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object CapturePreferences {
    private const val FILE = "lumi_capture_options"
    private const val AUTO_QUESTION = "auto_question_full_screen"
    // v058 defaulted to true without an explicit choice. Never migrate that to consent.
    private const val DIRECT_TARGET = "vision_target_v0510"
    private val revision = MutableStateFlow(0)
    val changes = revision.asStateFlow()
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun selected() = StudyEngine.settings.models().firstOrNull { it.id == StudyEngine.settings.selected }
    fun allowed(context: Context, model: AiModel? = selected()): VisionTarget? =
        VisionTarget.from(model)?.takeIf { prefs(context).getString(DIRECT_TARGET, null) == it.key }

    fun setDirectVision(context: Context, target: VisionTarget?) {
        if (target != null && target != VisionTarget.from(selected())) return
        prefs(context).edit().putString(DIRECT_TARGET, target?.key).apply()
        revision.value++
        StudyEngine.revokeFrame()
    }

    fun isAutomatic(context: Context) = prefs(context).getBoolean(AUTO_QUESTION, false)
    fun setAutomatic(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(AUTO_QUESTION, enabled).apply()
        revision.value++
    }
}
