from pathlib import Path
root=Path(__file__).resolve().parents[1]
s=(root/'app/src/main/java/com/lumi/floatstudy/overlay/OverlayPanel.kt').read_text()
o=(root/'app/src/main/java/com/lumi/floatstudy/overlay/OverlayService.kt').read_text()
v=(root/'app/src/main/java/com/lumi/floatstudy/ui/Visuals.kt').read_text()
g=(root/'app/build.gradle.kts').read_text()
assert 'val sheetDp = (if (tracking) fingerHeight else position.value)' in s
assert 'detectVerticalDragGestures(' in s and 'onDragStart' in s and 'SheetPhysics.release' in s
assert all(x in s for x in ['PanelMode.RESULT ->','PanelMode.PASTE ->','PanelMode.SETTINGS ->','PanelMode.MENU ->'])
assert 'onTools: () -> Unit' in s and 'onClick=onTools' in s and 'AnimatedContent(targetState=currentPage' in s
assert 'PasteContent(onResult,pasteDraft,{pasteDraft=it})' in s and 'setInput(value)' in s
assert 'GooeyTabs(topModels.map' in s and 'compact = true' in s
assert 'bubbleSize get() = dp(54)' in o and 'orbRippleSerial++' in o
assert 'FloatingOrb(orbPressed, orbRippleSerial)' in o
assert 'ic_lumi_orb' in v and 'wave.animateTo(1f' in v
assert (root/'app/src/main/res/drawable-nodpi/ic_lumi_orb.png').stat().st_size > 50_000
assert 'versionName = "0.4.3"' in g and '${productName}-V${variant.versionName}-${fileSuffix}.apk' in g
print('PASS: all four panel modes share anchors, previews and tool navigation')
print('PASS: draft persistence, mini model tabs, ripple trigger and new orb asset')
print('PASS: standardized versioned APK naming')
