#!/usr/bin/env python3
"""Offline structural QA; not a replacement for Gradle or device tests."""
from pathlib import Path
import xml.etree.ElementTree as ET
p = Path(__file__).resolve().parents[1]
a = p/'app/src/main'
manifest = ET.parse(a/'AndroidManifest.xml')
ns='{http://schemas.android.com/apk/res/android}'
permissions = {e.attrib[ns+'name'] for e in manifest.getroot().findall('uses-permission')}
for perm in ('android.permission.INTERNET','android.permission.SYSTEM_ALERT_WINDOW',
             'android.permission.FOREGROUND_SERVICE','android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION'):
    assert perm in permissions, f'missing permission {perm}'
svc={e.attrib[ns+'name']:e for e in manifest.findall('.//service')}
assert svc['.capture.ScreenCaptureService'].attrib[ns+'foregroundServiceType']=='mediaProjection'
assert svc['.capture.LumiScreenshotAccessibilityService'].attrib[ns+'permission']=='android.permission.BIND_ACCESSIBILITY_SERVICE'
assert all(e.attrib.get(ns+'exported')=='false' for name,e in svc.items() if 'LumiScreenshotAccessibilityService' not in name)
for f in (a/'res/values').glob('*.xml'): ET.parse(f)
for f in (a/'res/drawable').glob('*.xml'): ET.parse(f)
source='\n'.join(p.read_text(encoding='utf-8') for p in (a/'java').rglob('*.kt'))
required=('MediaProjectionManager','ImageReader','ChineseTextRecognizerOptions',
          'TextRecognizerOptions','AndroidKeyStore','suspendCancellableCoroutine',
          'WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY','detectDragGestures',
          'GooeyTabs','StatusMorph','ACTION_SEND','ACTION_PROCESS_TEXT')
for name in required: assert name in source, f'missing component {name}'
assert 'API_SECRET=' not in source and 'sk-12345' not in source
assert '.github/workflows/android-debug.yml' and (p/'.github/workflows/android-debug.yml').exists()
print('PASS: manifest permissions, service privacy, Android XML, core component presence, no demo API key')
print(f'Kotlin files: {len(list((a/"java").rglob("*.kt")))}')
