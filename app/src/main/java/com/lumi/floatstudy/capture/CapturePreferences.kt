package com.lumi.floatstudy.capture

import android.content.Context

/** User-selected one-tap capture behavior; default remains the safe manual crop flow. */
object CapturePreferences {
    private const val FILE = "lumi_capture_options"
    private const val AUTO_QUESTION = "auto_question_full_screen"

    fun isAutomatic(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(AUTO_QUESTION, false)

    fun setAutomatic(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(AUTO_QUESTION, enabled).apply()
    }
}
