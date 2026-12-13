from pathlib import Path

p = Path(__file__).resolve().parents[1] / "app/src/main/java/com/lumi/floatstudy/overlay/OverlayPanel.kt"
src = p.read_text(encoding="utf-8")
assert src.count("import androidx.compose.ui.graphics.graphicsLayer") == 1
assert src.count(".graphicsLayer { alpha = fullBlend }") == 1
assert src.count(".graphicsLayer { alpha = previewBlend }") == 1
print("PASS: graphicsLayer import and both usages are present")
