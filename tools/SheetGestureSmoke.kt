package com.lumi.floatstudy.overlay

fun main() {
    check(kotlin.math.abs(SheetViewportGeometry.maxHeightDp(800f) - 480f) < 0.01f)
    check(SheetViewportGeometry.maxHeightDp(1100f) == 620f)
    check(SheetViewportGeometry.maxHeightDp(300f) == 230f)
    check(SheetViewportGeometry.MIN_PREVIEW_DP == 102f)
    check(SheetViewportGeometry.viewportPx(480f, 3f, 3000) >= 1440)
    check(!OrbDismissGesture.shouldDismiss(false, true, true))
    check(!OrbDismissGesture.shouldDismiss(true, false, true))
    check(!OrbDismissGesture.shouldDismiss(true, true, false))
    check(OrbDismissGesture.shouldDismiss(true, true, true))
    check(OrbDismissGesture.inDropZone(2340f, 2400, 3f))
    check(!OrbDismissGesture.inDropZone(1000f, 2400, 3f))
    println("PASS 11 Kotlin smoke checks: 3/5 viewport, preview and long-press dismiss guard")
}
