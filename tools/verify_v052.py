"""Source-level regression for LumiFloat v0.5.2; no Android SDK required."""
from pathlib import Path
root = Path(__file__).resolve().parents[1]
def read(relative): return (root/relative).read_text(encoding='utf-8')
base = 'app/src/main/java/com/lumi/floatstudy/'
model = read(base+'core/Models.kt')
context = read(base+'core/StudyConversation.kt')
engine = read(base+'core/StudyEngine.kt')
client = read(base+'core/AnswerClient.kt')
panel = read(base+'overlay/OverlayPanel.kt')
service = read(base+'overlay/OverlayService.kt')
home = read(base+'ui/MainActivity.kt')
markdown = read(base+'ui/MarkdownRichText.kt')
manifest = read('app/src/main/AndroidManifest.xml')
gradle = read('app/build.gradle.kts')
assert 'versionCode = 14' in gradle and 'versionName = "0.5.2"' in gradle
assert 'applicationId = "com.lumi.floatstudy"' in gradle
assert 'OverlayPanel(panelMode,' in service and 'onOpenApp = { openMainApp() }' in service
assert 'MainActivity::class.java' in service and 'FLAG_ACTIVITY_NEW_TASK' in service
assert 'Icon(Icons.Rounded.OpenInNew, "进入 Lumi App"' in panel
assert 'onOpenChat' in home and 'openStudyChat' in home
assert 'openStudyChat' in home and 'ACTION_SHOW_RESULT' in home
assert 'StudyEngine.startFreshChat(); onResult()' in panel
assert 'LearningComposer(' in panel and 'Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll)' in panel
assert 'Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)' not in panel[panel.index('private fun ResultContent('):]
assert 'mode == PanelMode.RESULT' in service[service.index('val needsKeyboard'):]
assert 'maxLines = 3, minLines = 1' in panel
assert 'onSend = { StudyEngine' not in panel  # send is explicitly validated/guarded
assert 'StudyEngine.ask(question, freshTopic)' in panel
assert 'StudyEngine.retryLastChat()' in panel and 'StudyEngine.cancelChat()' in panel
assert 'MarkdownRichText(markdown = turn.text' in panel
assert 'markdown = answer.answer' in panel and 'markdown = answer.analysis' in panel
assert 'val chatTurns: List<ChatTurn>' in model and 'chatLoading' in model
assert 'fun ask(question: String, freshTopic: Boolean = false)' in engine
assert 'StudyConversation.messages(base.answer, newTurns)' in engine
assert 'fun retryLastChat()' in engine and 'fun startFreshChat()' in engine
assert 'fun chat(model: AiModel, key: String, context: List<ContextMessage>)' in client
assert '"role", line.role' in client and '"content", line.content' in client
assert 'turns.takeLast(14)' in context and 'if (root != null)' in context
assert 'answer.answer' in panel and 'answer.question' in panel and 'answer.analysis' in panel
assert 'StatusMorph(s.stage)' in panel and 'FloatingOrb(orbPressed, orbRippleSerial)' in service
assert 'LumiScreenshotAccessibilityService.capture(' in service
assert 'StudyEngine.recognizeAndSolve' in service
assert 'Tools' not in manifest  # normal manifest remains untouched
print('PASS: v0.5.2 fixed composer, app entry, context chat, old study chain and app identity')
