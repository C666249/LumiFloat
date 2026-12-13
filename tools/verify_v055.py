from pathlib import Path
import sys, re
r=Path(sys.argv[1]); core=r/'app/src/main/java/com/lumi/floatstudy'
s=(core/'overlay/OverlayService.kt').read_text()
p=(core/'overlay/OverlayPanel.kt').read_text()
l=(core/'ui/LatticeThinking.kt').read_text()
h=s.split('holdTask=Runnable {',1)[1].split('handler.postDelayed(holdTask!!',1)[0]
m=s.split('MotionEvent.ACTION_MOVE ->',1)[1].split('MotionEvent.ACTION_UP ->',1)[0]
assert 'deleteZone?.visibility = View.VISIBLE' not in h
assert 'ensureDeleteZone()' not in h
assert m.index('if (active && deleteGestureActive)') < m.index('ensureDeleteZone()') < m.index('deleteZone?.visibility = View.VISIBLE')
assert 'hideDeleteZone()' in m and 'deleteArmed = false' in m
assert 'if (!deleteArmed) pulseDeleteHaptic()' in m
assert '"拖到此处关闭"' not in s and 'Text("松手关闭悬浮球"' in s
assert 'if (OrbDismissGesture.shouldDismiss(held, moving, deleteArmed))' in s
assert 'showInlineBrandIcon = solved' in p
assert 'Text("Lumi", color = SoftText, style = MaterialTheme.typography.labelMedium)' not in p
assert 'answerFocus.bringIntoView()' in p
assert 'Modifier.bringIntoViewRequester(answerFocus)' in p
assert 'Modifier.size(12.dp)' in l and 'showInlineBrandIcon: Boolean = false' in l
assert re.search(r'versionName = "0\.5\.5(?:-beta\.1)?"', (r/'app/build.gradle.kts').read_text())
print('PASS v055 UI/dismiss regression')
