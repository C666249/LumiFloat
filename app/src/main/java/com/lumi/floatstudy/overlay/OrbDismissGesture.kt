package com.lumi.floatstudy.overlay

/** Pure policy for the explicit long-hold drag-to-dismiss gesture.
 * Ordinary taps and normal bubble drags can never stop the overlay service. */
internal object OrbDismissGesture {
    const val DROP_ZONE_DP = 154f
    fun inDropZone(pointerYPx: Float, screenHeightPx: Int, density: Float): Boolean =
        pointerYPx >= screenHeightPx - DROP_ZONE_DP * density
    fun shouldDismiss(longPressed: Boolean, dragging: Boolean, inZone: Boolean): Boolean =
        longPressed && dragging && inZone
}
