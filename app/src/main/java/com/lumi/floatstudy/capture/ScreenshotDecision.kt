package com.lumi.floatstudy.capture

enum class ScreenshotAction { DIRECT_IMAGE, AUTO_OCR, MANUAL_CROP }

/** Capture routing is separate from networking; never issues an extra AI call. */
object ScreenshotDecision {
    fun choose(modelSupportsImages: Boolean, directVision: Boolean,
               automaticOcr: Boolean): ScreenshotAction = when {
        modelSupportsImages && directVision -> ScreenshotAction.DIRECT_IMAGE
        automaticOcr -> ScreenshotAction.AUTO_OCR
        else -> ScreenshotAction.MANUAL_CROP
    }
}
