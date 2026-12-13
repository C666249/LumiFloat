import com.lumi.floatstudy.capture.ScreenshotAction
import com.lumi.floatstudy.capture.ScreenshotDecision
import com.lumi.floatstudy.updates.UpdatePolicy

fun main() {
    check(ScreenshotDecision.choose(true, true, false) == ScreenshotAction.DIRECT_IMAGE)
    check(ScreenshotDecision.choose(true, true, true) == ScreenshotAction.DIRECT_IMAGE)
    check(ScreenshotDecision.choose(false, true, true) == ScreenshotAction.AUTO_OCR)
    check(ScreenshotDecision.choose(false, true, false) == ScreenshotAction.MANUAL_CROP)
    check(ScreenshotDecision.choose(true, false, false) == ScreenshotAction.MANUAL_CROP)
    check(ScreenshotDecision.choose(true, false, true) == ScreenshotAction.AUTO_OCR)
    check(UpdatePolicy.compareVersion("v0.5.8", "0.5.7") > 0)
    check(UpdatePolicy.compareVersion("0.5.8", "0.5.8") == 0)
    check(UpdatePolicy.compareVersion("0.5.7", "0.5.8") < 0)
    check(UpdatePolicy.validRepository("C666249/LumiFloat"))
    check(!UpdatePolicy.validRepository("https://evil.com/repo"))
    check(UpdatePolicy.allowedAssetUrl("https://github.com/C666249/LumiFloat/releases/download/v0.5.8/Lumi.apk"))
    check(!UpdatePolicy.allowedAssetUrl("http://github.com/C666249/LumiFloat/releases/download/v0.5.8/Lumi.apk"))
    check(!UpdatePolicy.allowedAssetUrl("https://evil.com/releases/download/v0.5.8/Lumi.apk"))
    check(!UpdatePolicy.allowedAssetUrl("https://github.com.evil.com/releases/download/v0.5.8/Lumi.apk"))
    println("PASS: 15 screenshot-routing and update-policy checks")
}
