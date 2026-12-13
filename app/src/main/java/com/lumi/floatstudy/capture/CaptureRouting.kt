package com.lumi.floatstudy.capture

/** Rules for a single, explicit screenshot request (no automatic background capture). */
enum class CaptureRoute { ACCESSIBILITY, WAIT_FOR_SERVICE, MEDIA_PROJECTION }

object CaptureRouting {
    fun choose(androidApi: Int, enabled: Boolean, connected: Boolean): CaptureRoute = when {
        androidApi < 30 -> CaptureRoute.MEDIA_PROJECTION
        connected -> CaptureRoute.ACCESSIBILITY
        enabled -> CaptureRoute.WAIT_FOR_SERVICE
        else -> CaptureRoute.MEDIA_PROJECTION
    }
}
