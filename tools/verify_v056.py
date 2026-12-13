#!/usr/bin/env python3
"""Lumi v0.5.6: check the three orb actions without changing business modules."""
from pathlib import Path
import re, sys
root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[1]
p = root / "app/src/main/java/com/lumi/floatstudy"
s = (p / "overlay/OverlayService.kt").read_text(encoding="utf-8")
listener = s[s.index("private fun installOrbGestures("):s.index("/** Long-hold drag-to-dismiss")]
release = listener[listener.index("MotionEvent.ACTION_UP ->"):listener.index("MotionEvent.ACTION_CANCEL ->")]
assert re.search(r"else if \(held\) \{[\s\S]*?showPanel\(PanelMode\.PASTE\)", release), "long hold must open paste editor"
assert "showPanel(PanelMode.MENU)" not in release, "long hold must not open tools"
assert "showPanel(PanelMode.RESULT)" in release, "double tap must open most recent chat"
assert "singleTask=Runnable { startCapture() }" in release, "single tap must always capture"
assert "handler.postDelayed(singleTask!!,315)" in release
assert "if(now-lastTap < 310)" in release
assert "OrbDismissGesture.shouldDismiss(held, moving, deleteArmed)" in release
assert "pulseDeleteHaptic()" in listener
assert "ensureDeleteZone()" in listener
assert "onTools = { showPanel(PanelMode.MENU) }" in s, "tools remain accessible from sheet"
main=(p / "ui/MainActivity.kt").read_text(encoding="utf-8")
assert 'GestureTile("双击", "最近聊天",' in main
assert 'GestureTile("长按", "粘贴题目",' in main
visual=(p / "ui/Visuals.kt").read_text(encoding="utf-8")
assert "单击截图、双击最近聊天、长按粘贴题目" in visual
build=(root / "app/build.gradle.kts").read_text(encoding="utf-8")
if "applicationId = \"com.lumi.floatstudy.beta\"" in build:
    assert 'versionCode = 12' in build and 'versionName = "0.5.6-beta.1"' in build
else:
    assert 'versionCode = 18' in build and 'versionName = "0.5.6"' in build
    assert 'applicationId = "com.lumi.floatstudy"' in build
print("PASS v0.5.6: single=capture, double=result, long=paste, drag-dismiss preserved, versions verified")
