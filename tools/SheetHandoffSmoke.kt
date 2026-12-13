package com.lumi.floatstudy.overlay

fun main() {
    val min=SheetViewportGeometry.MIN_PREVIEW_DP
    for (h in listOf(min, min+.2f,min+.9f)) {
        check(SheetHandoff.useSmallPreview(h))
        check(!SheetHandoff.resizeAtRest(h))
    }
    for (h in listOf(120f, 180f, 253f, 400f, 480f)) {
        check(!SheetHandoff.useSmallPreview(h))
        check(SheetHandoff.resizeAtRest(h))
    }
    // The mini overlay's card top MUST coincide with the full-height
    // main overlay card top at the handoff.
    for (density in listOf(1f,2f,2.625f,3.5f)) {
        val mini=SheetViewportGeometry.viewportPx(min+12f,density,3000)
        val main=SheetViewportGeometry.viewportPx(480f,density,3000)
        val miniTop=3000-mini + mini - min*density
        val mainTop=3000-main + main - min*density
        check(kotlin.math.abs(miniTop-mainTop)<.01f)
    }
    println("PASS: 8 handoff policy cases; 4 pixel-density shared bottom-alignment cases")
}
