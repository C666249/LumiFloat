package com.lumi.floatstudy.overlay

/** Stable endpoint policy: collapsing to the bottom swaps to a separate small
 * pre-mounted overlay. For slow stops, keep the user's arbitrary height. */
internal object SheetHandoff {
    fun useSmallPreview(restingHeightDp: Float): Boolean =
        restingHeightDp <= SheetViewportGeometry.MIN_PREVIEW_DP + 1f
    fun resizeAtRest(restingHeightDp: Float): Boolean = !useSmallPreview(restingHeightDp)
}
