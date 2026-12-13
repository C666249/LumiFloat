from pathlib import Path

root = Path(__file__).resolve().parents[1]
overlay = (root / 'app/src/main/java/com/lumi/floatstudy/overlay/OverlayPanel.kt').read_text(encoding='utf-8')
renderer = (root / 'app/src/main/java/com/lumi/floatstudy/ui/MarkdownRichText.kt').read_text(encoding='utf-8')
client = (root / 'app/src/main/java/com/lumi/floatstudy/core/AnswerClient.kt').read_text(encoding='utf-8')
gradle = (root / 'app/build.gradle.kts').read_text(encoding='utf-8')

assert 'versionName = "0.5.2"' in gradle and 'versionCode = 14' in gradle
assert 'MarkdownRichText(' in overlay
assert 'markdown = answer.answer' in overlay
assert 'markdown = answer.analysis' in overlay
assert 'Text(answer.answer' not in overlay
assert 'Text(answer.analysis' not in overlay
for token in ['FontWeight.Bold', 'FontStyle.Italic', 'TextDecoration.LineThrough', 'FontFamily.Monospace', 'MarkdownBlock.ListItem', 'MarkdownBlock.Quote', 'MarkdownBlock.Code']:
    assert token in renderer, token
assert 'Markdown 富文本' in client
print('PASS: v0.5.1 result-only Markdown rich text rendering checks')
