#!/usr/bin/env python3
"""Offline regression checks for two Android Studio errors reported on v0.1.0.
Not a substitute for compiling with Android SDK/Compose artifacts."""
from pathlib import Path
import re
p=Path(__file__).resolve().parents[1]
svc=(p/'app/src/main/java/com/lumi/floatstudy/overlay/OverlayService.kt').read_text(encoding='utf-8')
visual=(p/'app/src/main/java/com/lumi/floatstudy/ui/Visuals.kt').read_text(encoding='utf-8')
assert 'import com.lumi.floatstudy.ui.FloatingOrb\n' in svc, 'FloatingOrb import missing'
assert 'setContent { FloatingOrb(' in svc, 'FloatingOrb call unexpectedly removed'
assert 'fun FloatingOrb(' in visual, 'FloatingOrb declaration missing'
assert 'join=StrokeJoin.Round' in visual, 'StrokeJoin.Round path style missing'
assert 'import androidx.compose.ui.graphics.*' in visual or 'import androidx.compose.ui.graphics.StrokeJoin' in visual, 'StrokeJoin not imported'
assert 'PathJoin.Round' not in visual, 'invalid PathJoin returned'
assert int(re.search(r'versionCode\s*=\s*(\d+)', (p/'app/build.gradle.kts').read_text()).group(1)) >= 4, 'version not bumped'
print('PASS: FloatingOrb is declared and explicitly imported')
print('PASS: Compose StrokeJoin.Round replaces invalid PathJoin.Round')
print('PASS: versionCode bumped; compile against Android SDK remains outstanding')
