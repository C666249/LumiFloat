#!/usr/bin/env python3
"""Regression for the v0.4.2 Compose drawLine named-argument error.
Source inspection only, not Android compiler verification.
"""
from pathlib import Path
import re
root=Path(__file__).resolve().parents[1]
visuals=(root/'app/src/main/java/com/lumi/floatstudy/ui/Visuals.kt').read_text(encoding='utf-8')
assert 'start = tail, end = Offset(x,y), strokeWidth = 1.25.dp.toPx()' in visuals
assert 'start = tail, end = Offset(x,y), width =' not in visuals
assert 'fun FloatingOrb(pressed: Boolean = false, rippleSerial: Int = 0)' in visuals
assert 'satellite(orbitAngle, unit*.043f, twinkle)' in visuals
build=(root/'app/build.gradle.kts').read_text(encoding='utf-8')
assert 'applicationId = "com.lumi.floatstudy"' in build
assert re.search(r'versionCode = (9|10)\b',build) and re.search(r'versionName = "0\.4\.[23]"',build)
print('PASS: drawLine uses supported strokeWidth argument')
print('PASS: orbital star visual and Stable package/version track remains valid')
