package com.lumi.floatstudy.overlay

import kotlin.math.ceil

/** Shared sizing policy for the Compose sheet and the Android overlay window.
 * Keeping them on the same scale is essential: a max-height Compose root
 * inside a shrunk WindowManager window clips the bottom-aligned preview. */
internal object SheetViewportGeometry {
    const val MIN_PREVIEW_DP = 102f
    const val PREVIEW_BLEND_RANGE_DP = 52f

    fun maxHeightDp(screenHeightDp: Float): Float =
        (screenHeightDp * .60f).coerceAtMost(620f).coerceAtLeast(230f)

    fun viewportPx(sheetDp: Float, density: Float, displayHeightPx: Int): Int =
        (ceil(sheetDp * density).toInt() + 1)
            .coerceIn(ceil(MIN_PREVIEW_DP * density).toInt(), displayHeightPx)

    fun previewBlend(sheetHeightDp: Float): Float =
        ((MIN_PREVIEW_DP + PREVIEW_BLEND_RANGE_DP - sheetHeightDp) / PREVIEW_BLEND_RANGE_DP)
            .coerceIn(0f, 1f)

    /** Screen top position of the card must not depend on the viewport extent,
     * provided the Compose parent fills the viewport and bottom-aligns the card. */
    fun cardTopPx(screenBottomPx: Int, sheetDp: Float, density: Float): Float =
        screenBottomPx - sheetDp * density
}
