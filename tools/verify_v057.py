from pathlib import Path
r = Path(__file__).resolve().parents[1]
s = r / 'app/src/main/java/com/lumi/floatstudy'
service = (s/'overlay/OverlayService.kt').read_text()
engine = (s/'core/StudyEngine.kt').read_text()
menu = (s/'overlay/OverlayPanel.kt').read_text()
access = (s/'capture/LumiScreenshotAccessibilityService.kt').read_text()
assert 'CapturePreferences.isAutomatic(this)' in service
assert 'StudyEngine.recognizeAndSolve(path, autoScreen = true)' in service
assert 'else showCrop(path)' in service
assert 'captureUnavailable(request' in service
assert 'Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES' in access
assert '自动识别题目 · 免框选' in menu and 'Switch(checked = autoScreenshot' in menu
assert 'fun recognizeAndSolve(path: String, autoScreen: Boolean = false)' in engine
assert 'ScreenQuestionExtractor.extract(recognized)' in engine
assert 'versionName = "0.5.7' in (r/'app/build.gradle.kts').read_text()
print('PASS: v0.5.7 automatic/manual capture and accessibility status assertions')
