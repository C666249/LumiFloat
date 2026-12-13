#!/usr/bin/env python3
"""Fast offline regression checks. Does NOT imply Android build or on-device success."""
from pathlib import Path
import xml.etree.ElementTree as ET
import re
root=Path(__file__).resolve().parents[1]
app=root/'app/src/main'
s=(app/'java/com/lumi/floatstudy/overlay/OverlayService.kt').read_text()
p=(app/'java/com/lumi/floatstudy/overlay/OverlayPanel.kt').read_text()
c=(app/'java/com/lumi/floatstudy/capture/CapturePermissionActivity.kt').read_text()
g=(app/'java/com/lumi/floatstudy/overlay/OverlayCrop.kt').read_text()
a=(root/'app/build.gradle.kts').read_text()
v=(app/'java/com/lumi/floatstudy/ui/Visuals.kt').read_text()
assert 'showPanel(PanelMode.PASTE)' in s and 'PasteActivity' not in s
assert 'OverlayCrop(bitmap' in s and 'ScreenCaptureService' not in s
assert 'ACTION_SHOW_CROP' in s and 'CropActivity::class.java' not in c
assert 'TYPE_APPLICATION_OVERLAY' in s and 'detectDragGestures' in g
assert 'panel?.visibility = View.VISIBLE' in s and 'current?.visibility = View.GONE' in s
hide=s.split('private fun hidePanel()')[1].split('private fun hideAll()')[0]
assert 'removeView' not in hide, 'X close must not remove WindowManager view'
assert 'FLAG_SECURE' not in s.split('private fun showPanel(mode: PanelMode)')[1].split('private fun hidePanel()')[0]
assert 'windowAnimations = 0' in s
assert 'lightColorScheme' in v and 'val Ink=Color(0xFF25334D)' in v
assert 'LumiFloat-Stable' in a or 'LumiFloat-Beta' in a
assert int(re.search(r'versionCode\s*=\s*(\d+)',a).group(1)) >= 4
ET.parse(app/'AndroidManifest.xml'); ET.parse(app/'res/values/styles.xml')
for f in ('ic_lumi_launcher.png','ic_lumi_beta.png'):
 assert (app/'res/drawable-nodpi'/f).stat().st_size>2000
print('PASS: overlay-only crop handoff and paste interaction')
print('PASS: pooled panel closes without removeView or menu FLAG_SECURE')
print('PASS: renamed versioned APK output, light theme, distinct icons, XML structure')
