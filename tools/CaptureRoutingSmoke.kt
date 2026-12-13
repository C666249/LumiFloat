import com.lumi.floatstudy.capture.CaptureRoute
import com.lumi.floatstudy.capture.CaptureRouting

fun main() {
    val cases = listOf(
        Triple(29, true, true) to CaptureRoute.MEDIA_PROJECTION,
        Triple(26, false, false) to CaptureRoute.MEDIA_PROJECTION,
        Triple(30, true, true) to CaptureRoute.ACCESSIBILITY,
        Triple(35, false, true) to CaptureRoute.ACCESSIBILITY,
        Triple(30, true, false) to CaptureRoute.WAIT_FOR_SERVICE,
        Triple(35, true, false) to CaptureRoute.WAIT_FOR_SERVICE,
        Triple(30, false, false) to CaptureRoute.MEDIA_PROJECTION,
        Triple(35, false, false) to CaptureRoute.MEDIA_PROJECTION)
    cases.forEachIndexed { index, (args, expected) ->
        val actual = CaptureRouting.choose(args.first,args.second,args.third)
        check(actual == expected) { "case $index: expected $expected, got $actual" }
    }
    println("PASS: ${cases.size} offline screenshot-routing cases")
}
