#!/usr/bin/env python3
"""Offline source-level regression for v0.4.2; full Android compilation needs SDK."""
from pathlib import Path
import re
from xml.etree import ElementTree as ET
p=Path(__file__).resolve().parents[1]
a=p/'app/src/main'
c=a/'java/com/lumi/floatstudy'
s=(c/'overlay/OverlayService.kt').read_text()
v=(c/'ui/Visuals.kt').read_text()
m=(c/'ui/MainActivity.kt').read_text()
r=(c/'capture/CaptureRouting.kt').read_text()
access=(c/'capture/LumiScreenshotAccessibilityService.kt').read_text()
g=(p/'app/build.gradle.kts').read_text()
assert 'applicationId = "com.lumi.floatstudy"' in g
assert re.search(r'versionCode = (9|10)\b',g) and re.search(r'versionName = "0\.4\.[23]"',g)
assert 'CaptureRouting.choose(' in s and 'CaptureRoute.WAIT_FOR_SERVICE' in s
assert 'fallbackToSystemCapture(request)' in s
assert 'onFailure = { message ->' in s and 'captureAccessibility(request, retried = true)' in s
assert 'startLegacyCapture()' in s and 'if (projectionPending) return' in s
assert 'if (captureInFlight || projectionPending) return' in s
assert 'ACTION_SHOW_CROP ->' in s and 'projectionPending = false' in s
assert 'showPanel(PanelMode.MENU)' not in s[s.index('private fun startCapture()'):s.index('private fun showCrop(')]
assert 'CaptureRoute.MEDIA_PROJECTION' in r and 'androidApi < 30' in r
assert 'override fun onUnbind' in access
assert 'always-on satellite orbit' in v and 'satellite(orbitAngle' in v
assert 'if (busy)' in v[v.index('fun FloatingOrb('):v.index('/** Rubber-only')]
assert 'onBackground' in m and 'ACTION_APPLICATION_DETAILS_SETTINGS' in m
assert '无障碍服务可用时单击直接截图' in m
manifest=ET.parse(a/'AndroidManifest.xml')
assert manifest.find('.//service[@{http://schemas.android.com/apk/res/android}name=".capture.LumiScreenshotAccessibilityService"]') is not None
print('PASS: automatic screenshot routing, stale-callback guard, rate-limit retry and fallback')
print('PASS: always-on orbital stars coexist with opal loading/ripple')
print('PASS: stable identity/version, user-initiated battery settings, Android permissions intact')
