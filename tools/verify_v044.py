#!/usr/bin/env python3
"""Static regression checks only. Device/runtime and complete Android builds are separate."""
from pathlib import Path
import re
r=Path(__file__).resolve().parents[1]
code=r/'app/src/main/java/com/lumi/floatstudy'
s=(code/'overlay/OverlayService.kt').read_text()
p=(code/'overlay/OverlayPanel.kt').read_text()
g=(r/'app/build.gradle.kts').read_text()
assert 'applicationId = "com.lumi.floatstudy"' in g
assert 'versionCode = 11' in g and 'versionName = "0.4.4"' in g
assert '${productName}-V${variant.versionName}-${fileSuffix}.apk' in g
assert 'OverlayPeek(peekMode, peekDraft)' in s and 'ensurePeek()  // Pre-mount' in s
assert 'private fun finishSheetMotion' in s and 'SheetHandoff.resizeAtRest(heightDp)' in s
smin=s[s.index('private fun finishSheetMotion'):s.index('private fun showPanel')]
assert smin.index('return') < smin.index('peek?.visibility = View.VISIBLE')
assert 'peekView.postOnAnimation' in smin and 'panelMode = PanelMode.NONE' in smin
assert 'current?.visibility = View.GONE' in smin
assert 'setWindowHeight(heightDp)' in smin[:smin.index('return')]  # intermediate only
assert 'setWindowHeight(heightDp)' not in smin[smin.index('peek?.visibility = View.VISIBLE'):]
assert 'fullView.postOnAnimation' in s and 'resumeFromPeekSignal++' in s
assert 'serial == handoffSerial' in s
assert 'suspendAutoExpand: Boolean' in p and 'resumeFromPreviewSignal: Int' in p
assert 'LaunchedEffect(resumeFromPreviewSignal)' in p
assert 'SheetPeekRow(currentPage, ui, pasteDraft' in p and 'internal fun SheetPeekRow(' in p
assert 'internal fun OverlayPeek(' in p
assert 'align(Alignment.BottomCenter)' in p
assert 'import androidx.compose.ui.graphics.graphicsLayer' in p
assert 'CaptureRouting.choose(' in s and 'fallbackToSystemCapture(request)' in s
assert 'if (d.animated && !reduce)' in p and 'SheetPhysics.release' in p
assert 'OnComputeInternalInsetsListener' not in s  # no hidden API
print('PASS: stable identity, version, signing path and expected APK filename')
print('PASS: min preview uses pre-mounted independent surface, not endpoint WM resize')
print('PASS: two-frame render handoff + interruption generation guards')
print('PASS: shared preview geometry, existing gesture and capture routes intact')
print('WARN: Android full compilation and OEM device compositor not verified')
