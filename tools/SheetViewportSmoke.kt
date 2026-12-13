package com.lumi.floatstudy.overlay

import kotlin.math.abs

fun main() {
    val g = SheetViewportGeometry
    check(g.maxHeightDp(800f) == 400f)
    check(g.maxHeightDp(1800f) == 480f)
    check(g.maxHeightDp(300f) == 210f)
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
