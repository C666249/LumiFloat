#!/usr/bin/env python3
"""Static v0.5.0 regression/identity checks. Not an Android build or device test."""
from pathlib import Path
r = Path(__file__).resolve().parents[1]
main = (r/'app/src/main/java/com/lumi/floatstudy/ui/MainActivity.kt').read_text()
vis = (r/'app/src/main/java/com/lumi/floatstudy/ui/Visuals.kt').read_text()
panel = (r/'app/src/main/java/com/lumi/floatstudy/overlay/OverlayPanel.kt').read_text()
service = (r/'app/src/main/java/com/lumi/floatstudy/overlay/OverlayService.kt').read_text()
settings = (r/'app/src/main/java/com/lumi/floatstudy/core/SecureSettings.kt').read_text()
gradle = (r/'app/build.gradle.kts').read_text()
manifest = (r/'app/src/main/AndroidManifest.xml').read_text()

assert 'applicationId = "com.lumi.floatstudy"' in gradle
assert 'versionCode = 12' in gradle and 'versionName = "0.5.0"' in gradle
assert 'android:label="Lumi 悬浮学习"' in manifest
assert 'android:icon="@drawable/ic_lumi_launcher"' in manifest
assert 'getSharedPreferences("lumi_v1"' in settings and 'private val alias = "LumiApiKeyV1"' in settings

# Prism system and branded information architecture.
for token in ['fun LumiBackdrop(', 'val LumiAccentBrush', 'fun LumiBadge(', 'fun SectionEyebrow(', 'fun LumiIconTile(']:
    assert token in vis, token
for copy in ['SYSTEM READINESS', 'GESTURE LANGUAGE', 'MODEL DECK', 'Prism UI'.upper()]:
    assert copy in main.upper(), copy

# FMV semantics remain native and reduced-motion aware.
assert 'fun StatusMorph(' in vis and 'FMV-STATUS-001' in vis
assert 'fun GooeyTabs(' in vis and 'FMV-NAV-GOOEY-001' in vis
assert 'reducedMotion()' in vis
assert '.blur(' not in vis and 'RenderEffect' not in vis

# Direct manipulation / handoff logic preserved.
assert 'fingerHeight = (fingerHeight - deltaY / pxPerDp)' in panel
assert 'SheetPhysics.release' in panel and 'initialVelocity' in panel
assert 'height(40.dp).then(handleDrag)' in panel
assert '.height((minDp - 40f).dp)' in panel
assert 'Modifier.size(48.dp)' in panel
assert 'internal fun SheetPeekRow(' in panel and 'internal fun OverlayPeek(' in panel
assert 'OverlayPeek(peekMode, peekDraft)' in service
assert 'peekView.postOnAnimation' in service and 'resumeFromPeekSignal++' in service
assert 'serial == handoffSerial' in service

# No accidental business-path regression markers.
assert 'CaptureRouting.choose(' in service
assert 'fallbackToSystemCapture(request)' in service
assert 'onCapture = { startCapture() }' in service

print('PASS: Stable identity/version and existing encrypted-data keys preserved')
print('PASS: Lumi Prism design primitives and rebuilt main information architecture present')
print('PASS: FMV status/nav semantics and Reduced Motion path present')
print('PASS: arbitrary-height direct drag, velocity release and v0.4.4 preview handoff preserved')
print('PASS: overlay drag region expanded to 40dp and header action hit boxes to 48dp')
print('WARN: Android assemble, TalkBack, OEM compositor and device frame pacing still require real environment')
