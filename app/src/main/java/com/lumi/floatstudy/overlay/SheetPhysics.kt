package com.lumi.floatstudy.overlay

import kotlin.math.abs

/** Pixel-independent sheet release policy; deliberately has NO half/peek binary magnetism.
 * Slow release preserves the exact finger height; a deliberate fast fling selects one edge.
 * Isolated from Android/Compose so the policy can be tested with plain Kotlin. */
internal object SheetPhysics {
    const val FLING_DP_PER_SECOND = 960f
    const val MIN_FLING_TRAVEL_DP = 20f
    const val EDGE_TOLERANCE_DP = 6f

    data class Destination(val heightDp: Float, val animated: Boolean)

    fun release(
        heightDp: Float,
        minDp: Float,
        maxDp: Float,
        velocityDpPerSecond: Float,
        travelDp: Float
    ): Destination {
        val height = heightDp.coerceIn(minDp, maxDp)
        if (travelDp >= MIN_FLING_TRAVEL_DP && abs(velocityDpPerSecond) >= FLING_DP_PER_SECOND) {
            return Destination(if (velocityDpPerSecond > 0f) minDp else maxDp, true)
        }
        return when {
            height <= minDp + EDGE_TOLERANCE_DP -> Destination(minDp, false)
            height >= maxDp - EDGE_TOLERANCE_DP -> Destination(maxDp, false)
            else -> Destination(height, false)
        }
    }
}
