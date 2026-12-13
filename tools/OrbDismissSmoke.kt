import com.lumi.floatstudy.overlay.OrbDismissGesture

fun main() {
    val g = OrbDismissGesture
    check(!g.shouldDismiss(false, true, true)) // normal drag cannot delete
    check(!g.shouldDismiss(true, false, true)) // long press only opens tools
    check(!g.shouldDismiss(true, true, false)) // released outside is safe
    check(g.shouldDismiss(true, true, true))
    check(!g.inDropZone(1200f, 2000, 3f))
    check(g.inDropZone(1970f, 2000, 3f))
    println("PASS: only long-press drag into bottom zone dismisses the orb")
}
