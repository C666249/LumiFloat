package com.lumi.floatstudy.overlay

import kotlin.math.abs

fun main() {
    val g = SheetViewportGeometry
    // 0.5.4 replaced the older half-screen viewport with 3/5 (230–620dp).
    // Retain the density, bottom-anchor and preview interpolation checks below.
    check(abs(g.maxHeightDp(800f) - 480f) < .01f)
    check(g.maxHeightDp(1800f) == 620f)
    check(g.maxHeightDp(300f) == 230f)
    for (height in 400..1000 step 25) {
        check(abs(g.maxHeightDp(height.toFloat()) - height * 3f / 5f) < .01f)
    }
    for (density in listOf(1f, 2.625f, 3.5f)) {
        for (h in listOf(102f, 133f, 209f, 309f, 400f)) {
            val extent = g.viewportPx(h,density,3000)
            check(extent >= h*density)
            val rootTop = 3000 - extent
            val sheetLocalTop = extent - h*density
            val sheetScreenTop = rootTop + sheetLocalTop
            check(abs(sheetScreenTop - g.cardTopPx(3000,h,density)) < .02f) {
                "preview shifted at height $h, density $density"
            }
        }
    }
    check(g.previewBlend(102f) == 1f)
    check(g.previewBlend(154f) == 0f)
    check(g.previewBlend(128f) > 0f && g.previewBlend(128f) < 1f)
    check(g.previewBlend(410f) == 0f)
    println("PASS: 15 viewport sizes share same bottom anchor, preview blends continuously")
}
