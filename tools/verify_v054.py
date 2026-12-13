from pathlib import Path
import hashlib, re, sys
root=Path(sys.argv[1])
source=root/'app/src/main/java/com/lumi/floatstudy'
# Canonical v0.5.3 baseline hashes for unchanged v0.5.2-era request pipeline.
EXPECTED={'core/StudyEngine.kt': '20aa46ad23c109d8d52a03e344e13524a55fc22b6b212614ce031d0d07319955', 'core/AnswerClient.kt': '0b4598ff185e29d6011c7a46c42a67a964e9103b6b7e086ea1f8a26e1c29f6fd', 'core/StudyConversation.kt': '675f531555fe03079c32d43e1d8dd4ff9712b2b0cc5e8c18e332757204af8f6e', 'core/History.kt': '0817d5aa8c296198dc526a7b416cec1965760e5d2848fcc88b5c4e4cc43d459d', 'core/Models.kt': '515830faecfc58a8f7f6e746eff0d26ba8cb93073cf211a7edfffbcd9dc8bbdf', 'core/SecureSettings.kt': 'c80dc3a378c2e367cc5a66afdc3ea156ac2183a52d11cd34dfb6e25be3c753fc', 'capture/CaptureRouting.kt': 'ba961f9e02c6ae70cb92bb57b03288627fe52cc313daf886edfbb4feb7471eaf', 'capture/LumiScreenshotAccessibilityService.kt': '5c7700167d5d3567c23d6468a9adba951f7841315d3d78f3df231a8abb603a89'}
for sub, expected in EXPECTED.items():
    assert hashlib.sha256((source/sub).read_bytes()).hexdigest() == expected, f'CORE CHANGED: {sub}'
geom=(source/'overlay/SheetViewportGeometry.kt').read_text()
service=(source/'overlay/OverlayService.kt').read_text()
panel=(source/'overlay/OverlayPanel.kt').read_text()
loader=(source/'ui/LatticeThinking.kt').read_text()
assert '(screenHeightDp * .60f)' in geom
assert 'Modifier.size(3.5.dp)' in loader
assert 'Arrangement.spacedBy(1.5.dp)' in loader
assert panel.index('if (state.question.isNotBlank())')<panel.index('LatticeThinking(working = solving')<panel.index('state.answer?.let { answer ->')
assert panel.index('state.chatTurns.forEachIndexed { idx, turn ->')<panel.index('LatticeThinking(working = state.chatLoading')
assert 'MiniLearningComposer(text = draft' in panel
assert 'Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)' in panel
assert 'holdTask=Runnable {' in service
hold_block=service.split('holdTask=Runnable {',1)[1].split('handler.postDelayed(holdTask!!',1)[0]
assert 'ensureDeleteZone()' not in hold_block and 'showPanel(PanelMode.MENU)' not in hold_block
assert 'else if (held)' in service and 'showPanel(PanelMode.MENU)' in service.split('} else if (held) {',1)[1].split('} else {',1)[0]
assert 'if (OrbDismissGesture.shouldDismiss(held, moving, deleteArmed))' in service
assert 'deleteZone?.visibility = View.VISIBLE' not in hold_block
assert 'deleteZone?.visibility = View.VISIBLE' in service.split('MotionEvent.ACTION_MOVE ->',1)[1]
assert 'pulseDeleteHaptic()' in service and 'VIBRATE' in (root/'app/src/main/AndroidManifest.xml').read_text()
assert re.search(r'versionName = "0\.5\.5(?:-beta\.1)?"', (root/'app/build.gradle.kts').read_text())
print('PASS v0.5.5 compatible regression: 8 core/capture files unchanged, position/timer/sticky, hidden-until-enter delete and version')
