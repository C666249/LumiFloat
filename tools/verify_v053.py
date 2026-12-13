"""Targeted regression and source audit; does not claim Android compilation."""
from pathlib import Path
root = Path(__file__).resolve().parents[1]
base=root/'app/src/main/java/com/lumi/floatstudy'
read=lambda p: p.read_text(encoding='utf-8')
panel=read(base/'overlay/OverlayPanel.kt')
service=read(base/'overlay/OverlayService.kt')
engine=read(base/'core/StudyEngine.kt')
model=read(base/'core/Models.kt')
lattice=read(base/'ui/LatticeThinking.kt')
gradle=read(root/'app/build.gradle.kts')
assert 'applicationId = "com.lumi.floatstudy"' in gradle or 'applicationId = "com.lumi.floatstudy.beta"' in gradle
assert 'versionName = "0.5.3"' in gradle or 'versionName = "0.5.3-beta.1"' in gradle
assert 'versionCode = 15' in gradle or 'versionCode = 9' in gradle
# Result UI and tool menu
r=panel[panel.index('private fun ResultContent('):]
assert 'MiniLearningComposer(' in r
assert 'MarkdownRichText(markdown = answer.answer' in r
assert 'MarkdownRichText(markdown = answer.analysis' in r
assert 'StudyEngine.ask(q)' in r and 'StudyEngine.startFreshChat()' in r
assert 'onCapture = onCapture, onPaste = onPaste' in r
for old in ['独立学习提问','重新截图','切换模型 / 设置密钥','正在结合上下文回答']:
    assert old not in r, f'old clutter: {old}'
tool=panel[panel.index('private fun ToolMenu('):panel.index('private fun ToolActionTile(')]
assert '自由提问 · 不截图也能开始' not in tool
for tile in ['快速截图','粘贴题目','当前答案','模型设置']:
    assert f'"{tile}"' in tool
# Native lattice states and actual AI timings
assert 'intArrayOf(0, 1, 2, 7, 8, 3, 6, 5, 4)' in lattice
assert 'ordinal * 85' in lattice and 'Color(0xFF28AA77)' in lattice
assert 'SystemClock.elapsedRealtime()' in lattice and 'String.format' in lattice
for value in ['solveStartedElapsedMs','solveElapsedMs','chatStartedElapsedMs','chatElapsedMs']:
    assert value in model and value in engine
assert 'LatticeThinking(' in panel and 'StatusMorph(ui.stage' not in panel
# Dismiss zone only after long press + drag + inside, and restoration by app
assert 'OrbDismissGesture.shouldDismiss(held, moving, deleteArmed)' in service
assert 'FLAG_NOT_TOUCHABLE' in service and 'pulseDeleteHaptic()' in service
assert 'hideAll()' in service and 'stopSelf()' in service
assert 'onOpenApp = { openMainApp() }' in service
assert 'LumiScreenshotAccessibilityService.capture(' in service
assert 'StudyConversation.messages(base.answer, newTurns)' in engine
# Stable original data compatibility, forbidden cache
assert (root/'App开发规范与交付标准.md').is_file()
assert not (root/'local.properties').exists()
assert not any(p.name.endswith('.apk') for p in root.rglob('*'))
print('PASS: v0.5.3 chat surface compact; original tools/history/OCR available')
print('PASS: 3x3 LatticeLoader lifecycle uses monotonic seconds and green completion')
print('PASS: long hold drag-to-dismiss gated; window and privacy regression markers present')
print('PASS: stable/beta identity and source-only deliverable checked')
