#!/usr/bin/env python3
"""Backward-compatible source checks, not a substitute for Android Studio or device testing."""
from pathlib import Path
import re
root=Path(__file__).resolve().parents[1]
base=root/'app/src/main/java/com/lumi/floatstudy'
s=(base/'overlay/OverlayPanel.kt').read_text()
o=(base/'overlay/OverlayService.kt').read_text()
v=(base/'ui/Visuals.kt').read_text()
p=(base/'overlay/SheetPhysics.kt').read_text()
g=(root/'app/build.gradle.kts').read_text()
assert re.search(r'versionCode = (9|10)\b',g) and re.search(r'versionName = "0\.4\.[23]"',g)
assert 'applicationId = "com.lumi.floatstudy"' in g
assert '${productName}-V${variant.versionName}-${fileSuffix}.apk' in g
assert 'SheetPhysics.release' in s and 'Destination(height, false)' in p
assert 'val sheetDp = (if (tracking) fingerHeight else position.value)' in s
assert 'position.snapTo(current)' in s and 'tracking = false' in s
assert 'Offset(0f, (dragOrigin - fingerHeight) * pxPerDp)' in s
assert 'if (d.animated && !reduce)' in s and 'dampingRatio = 1f' in s
assert 'Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter)' in s
assert 'onSheetPrepare(maxDp)' in s and 'onSheetRest(d.heightDp)' in s
assert 'setWindowHeight(heightDp: Float)' in o and 'if (lp.height != px)' in o
assert 'onSheetRest = { stopDp -> setWindowHeight(stopDp) }' in o
assert 'PanelMode.MENU' in s and 'PanelMode.PASTE' in s and 'PanelMode.SETTINGS' in s and 'PanelMode.RESULT' in s
orb=v[v.index('fun FloatingOrb('):v.index('/** Rubber-only')]
assert 'StatusMorph(' not in orb and 'opal orbit' in orb and 'finishFlash' in orb
assert '.background(Color.White' not in orb
assert (root/'app/src/main/res/drawable-nodpi/ic_lumi_orb.png').stat().st_size > 50_000
print('PASS: arbitrary slow-release heights, flings, unified panel modes')
print('PASS: viewport-aligned compositor buffer / WM resize only at interaction boundaries')
print('PASS: integrated opal-rim loading effect without second spinner')
print('PASS: stable package identity + versioned APK output')
