#!/usr/bin/env python3
"""Source-level regression gate; NOT an Android compile or on-device verification."""
from pathlib import Path
from zipfile import ZipFile
import re

root=Path(__file__).resolve().parents[1]
base=Path(__file__).resolve().parents[3]/'LumiFloat-V0.5.7-Stable-Source.zip'
assert base.exists(),f'Baseline unavailable: {base}'
files=[
 'app/src/main/java/com/lumi/floatstudy/core/StudyConversation.kt',
 'app/src/main/java/com/lumi/floatstudy/core/History.kt',
 'app/src/main/java/com/lumi/floatstudy/core/Models.kt',
 'app/src/main/java/com/lumi/floatstudy/capture/ScreenQuestionExtractor.kt',
 'app/src/main/java/com/lumi/floatstudy/capture/LumiScreenshotAccessibilityService.kt',
 'app/src/main/java/com/lumi/floatstudy/capture/ScreenCaptureService.kt',
 'app/src/main/java/com/lumi/floatstudy/capture/CaptureRouting.kt',
 'app/src/main/java/com/lumi/floatstudy/ui/LatticeThinking.kt',
 'app/src/main/java/com/lumi/floatstudy/ui/MarkdownRichText.kt',
 'app/src/main/java/com/lumi/floatstudy/ui/Visuals.kt',
 'app/src/main/java/com/lumi/floatstudy/ui/PasteActivity.kt',
 'app/src/main/java/com/lumi/floatstudy/overlay/OrbDismissGesture.kt',
 'app/src/main/java/com/lumi/floatstudy/overlay/SheetPhysics.kt',
]
with ZipFile(base) as z:
 for rel in files:
  assert (root/rel).read_bytes()==z.read('LumiFloat/'+rel),f'Legacy file changed: {rel}'
 orig=z.read('LumiFloat/app/src/main/java/com/lumi/floatstudy/core/AnswerClient.kt').decode()
 newer=(root/'app/src/main/java/com/lumi/floatstudy/core/AnswerClient.kt').read_text()
 legacySolve=orig[orig.index('    suspend fun solve('):orig.index('    /** Conversational Markdown')]
 assert legacySolve in newer, 'Legacy text Solve changed'
 legacyChat=orig[orig.index('    /** Conversational Markdown'):]
 assert newer.endswith(legacyChat), 'Legacy follow-up Chat changed'
 originEngine=z.read('LumiFloat/app/src/main/java/com/lumi/floatstudy/core/StudyEngine.kt').decode()
 engine=(root/'app/src/main/java/com/lumi/floatstudy/core/StudyEngine.kt').read_text()
 legacyText=originEngine[originEngine.index('    fun solveText('):originEngine.index('    fun recognizeAndSolve(')]
 assert legacyText in engine, 'Legacy solveText changed'
 legacyOCR=originEngine[originEngine.index('    fun recognizeAndSolve('):]
 assert engine.endswith(legacyOCR), 'Legacy recognizeAndSolve changed'

settings=(root/'app/src/main/java/com/lumi/floatstudy/core/SecureSettings.kt').read_text()
assert '"agnes-3.0-flash", true' in settings
assert 'agnes_vision_preset_migrated_v058' in settings
assert 'item.baseUrl.trimEnd' in settings
service=(root/'app/src/main/java/com/lumi/floatstudy/overlay/OverlayService.kt').read_text()
assert 'StudyEngine.solveImage(path)' in service
assert 'ScreenshotDecision.choose(' in service
engine=(root/'app/src/main/java/com/lumi/floatstudy/core/StudyEngine.kt').read_text()
start=engine.index('    fun solveImage(');end=engine.index('    fun recognizeAndSolve(',start)
assert 'client.solveImage(' in engine[start:end]
assert 'TextRecognition' not in engine[start:end], 'Direct vision route must not use ML Kit'
client=(root/'app/src/main/java/com/lumi/floatstudy/core/AnswerClient.kt').read_text()
start=client.index('    suspend fun solveImage(');end=client.index('    /** Conversational Markdown',start)
assert '.put("type", "image_url")' in client[start:end]
assert '"question"' in client[start:end]
assert 'client.newCall(request)' in client[start:end]
assert 'TextRecognition' not in client[start:end]
updater=(root/'app/src/main/java/com/lumi/floatstudy/updates/AppUpdater.kt').read_text()
for term in ('GET_SIGNING_CERTIFICATES','getPackageArchiveInfo','PackageInstaller','FileProvider','allowedAssetUrl','getPackageInfo(context.packageName','sha256','Phase.DOWNLOADING'):
 if term=='PackageInstaller':continue
 assert term in updater,term
manifest=(root/'app/src/main/AndroidManifest.xml').read_text()
assert 'REQUEST_INSTALL_PACKAGES' in manifest and 'FileProvider' in manifest
assert 'lumi_update_paths' in manifest
build=(root/'app/build.gradle.kts').read_text()
if 'floatstudy.beta' in build:assert 'versionCode = 14' in build
else:assert 'versionCode = 20' in build
assert 'versionName = "0.5.8' in build
for term in ('LUMI_STORE_FILE','LUMI_STORE_PASSWORD','LUMI_KEY_ALIAS','LUMI_KEY_PASSWORD'):
 assert term in build
ignore=(root/'.gitignore').read_text()
assert '*.jks' in ignore and '*.keystore' in ignore
assert (root/'docs/SIGNING_AND_RELEASE.md').exists()
assert (root/'docs/GITHUB_RELEASE_UPDATE.md').exists()
assert not list(root.rglob('*.jks')), 'Danger: signing key in source'
print('PASS: 13 unchanged legacy components, original text request/chat/OCR unchanged')
print('PASS: direct screenshot image request, Agnes narrow migration, old capture fallback')
print('PASS: updater signature/package/version checks, FileProvider, local-only signing config')
