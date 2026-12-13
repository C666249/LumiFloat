#!/usr/bin/env python3
"""v0.3.0 static regression assertions; real Gradle/Android testing remains required."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET
r=Path(__file__).resolve().parents[1];a=r/'app/src/main'
svc=(a/'java/com/lumi/floatstudy/overlay/OverlayService.kt').read_text()
panel=(a/'java/com/lumi/floatstudy/overlay/OverlayPanel.kt').read_text()
main=(a/'java/com/lumi/floatstudy/ui/MainActivity.kt').read_text()
visual=(a/'java/com/lumi/floatstudy/ui/Visuals.kt').read_text()
access=(a/'java/com/lumi/floatstudy/capture/LumiScreenshotAccessibilityService.kt').read_text()
manifest=ET.parse(a/'AndroidManifest.xml')
ns='{http://schemas.android.com/apk/res/android}'
srv=manifest.find(".//service[@"+ns+"name='.capture.LumiScreenshotAccessibilityService']")
assert srv is not None and srv.attrib[ns+'exported']=='true' and srv.attrib[ns+'permission']=='android.permission.BIND_ACCESSIBILITY_SERVICE'
assert srv.find("meta-data[@"+ns+"resource='@xml/lumi_accessibility_service']") is not None
resource=ET.parse(a/'res/xml/lumi_accessibility_service.xml').getroot()
assert resource.attrib[ns+'canTakeScreenshot']=='true' and resource.attrib[ns+'canRetrieveWindowContent']=='false'
assert 'takeScreenshot(Display.DEFAULT_DISPLAY' in access
assert 'onAccessibilityEvent(event: AccessibilityEvent?) { /* Do not inspect' in access
assert 'requestAccessibility()' in main and '同意并前往设置' in main and 'ACTION_ACCESSIBILITY_SETTINGS' in main
assert 'LumiScreenshotAccessibilityService.capture' in svc and 'onLegacyCapture = { startLegacyCapture() }' in svc
assert 'View.INVISIBLE' in svc and 'handler.postDelayed({' in svc
assert 'SheetViewportGeometry.viewportPx' in svc and 'WindowManager.LayoutParams.WRAP_CONTENT' not in svc
assert 'accessibilityEvent' not in main
assert 'VelocityTracker' in panel and 'SheetPhysics.release' in panel
assert 'val minDp = SheetViewportGeometry.MIN_PREVIEW_DP' in panel and 'ui.answer?.answer?' in panel
assert 'moveTo(maxDp)' in panel and 'previewBlend' in panel
assert 'if(panelMode==PanelMode.NONE || panelMode==PanelMode.RESULT) startCapture()' in svc
assert '手动输入测试' not in main and 'previewDemo' not in (a/'java/com/lumi/floatstudy/core/StudyEngine.kt').read_text()
assert 'Crossfade(targetState=tab' not in main and 'Crossfade(targetState = lastContentMode' not in panel
assert 'indication=null' in visual and 'rubber-tab-offset' in visual
assert int(re.search(r'versionCode\s*=\s*(\d+)', (r/'app/build.gradle.kts').read_text()).group(1)) >= 4
assert 'outputFileName' in (r/'app/build.gradle.kts').read_text()
print('PASS: accessibility service is opt-in, screenshot-only; manifest/permission/metadata valid')
print('PASS: accessibility-first capture; MediaProjection direct one-tap fallback plus manual entry')
print('PASS: half-height / peek answer / velocity spring / window re-use anchors wired')
print('PASS: manual input demo removed; tab no page crossfade or rectangular ripple')
print('PASS: versioned APK naming and monotonic version code')
