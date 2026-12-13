package com.lumi.floatstudy.overlay

fun main() {
    val lo = 102f; val hi = 430f
    for (h in listOf(118f, 165f, 221f, 307f, 401f)) {
        val end = SheetPhysics.release(h, lo, hi, 230f, 85f)
        check(end.heightDp == h && !end.animated) { "Slow drag did not retain $h: $end" }
    }
    check(SheetPhysics.release(255f, lo, hi, 1800f, 45f) == SheetPhysics.Destination(lo, true))
    check(SheetPhysics.release(255f, lo, hi, -1800f, 45f) == SheetPhysics.Destination(hi, true))
    check(SheetPhysics.release(255f, lo, hi, 1800f, 10f) == SheetPhysics.Destination(255f, false))
    check(SheetPhysics.release(103f, lo, hi, 0f, 100f) == SheetPhysics.Destination(lo, false))
    check(SheetPhysics.release(429f, lo, hi, 0f, 100f) == SheetPhysics.Destination(hi, false))
    check(SheetPhysics.release(180f, lo, hi, 0f, 100f) == SheetPhysics.Destination(180f, false))
    println("PASS: 11 sheet physics checks (5 intermediate stops, fling both ways, speed gate, edges)")
}
