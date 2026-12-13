#!/usr/bin/env python3
"""v0.4.3 structural regression; Android SDK + device validation still needed."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
code=root/'app/src/main/java/com/lumi/floatstudy'
panel=(code/'overlay/OverlayPanel.kt').read_text()
service=(code/'overlay/OverlayService.kt').read_text()
geometry=(code/'overlay/SheetViewportGeometry.kt').read_text()
physics=(code/'overlay/SheetPhysics.kt').read_text()
visuals=(code/'ui/Visuals.kt').read_text()
app=(root/'app/build.gradle.kts').read_text()
assert 'applicationId = "com.lumi.floatstudy"' in app
assert 'versionCode = 10' in app and 'versionName = "0.4.3"' in app
assert '${productName}-V${variant.versionName}-${fileSuffix}.apk' in app
assert 'Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter)' in panel
assert 'height(maxDp.dp)' not in panel and 'AnimatedVisibility(visible = mode != PanelMode.NONE' not in panel
assert 'SheetViewportGeometry.previewBlend(sheetDp)' in panel
assert 'graphicsLayer { alpha = previewBlend }' in panel
assert '.background(Color(0xFFFAFAFF))' in panel
assert 'onSheetPrepare(maxDp)' in panel and 'onSheetRest(bounded)' in panel
assert 'withFrameNanos { }' in panel
assert 'SheetPhysics.release' in panel and 'Destination(height, false)' in physics
assert 'if (d.animated && !reduce)' in panel
assert 'SheetViewportGeometry.viewportPx(' in service
assert 'SheetViewportGeometry.maxHeightDp(' in service
assert 'WindowManager.LayoutParams.WRAP_CONTENT' not in service
assert 'current?.visibility = View.GONE' in service
assert service.index('current?.visibility = View.GONE') < service.index('lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE',service.index('private fun hidePanel()'))
assert 'CaptureRouting.choose(' in service and 'fallbackToSystemCapture(request)' in service
assert 'satellite(orbitAngle' in visuals
assert 'fun previewBlend(' in geometry and 'fun viewportPx(' in geometry
print('PASS: viewport-aligned panel and shared sizing policy')
print('PASS: one height animation + internal preview blend, no outer alpha transition')
print('PASS: focus changed after window hidden, stable screenshot/visual logic')
print('PASS: unchanged package/signature requirements, versioned APK naming')
