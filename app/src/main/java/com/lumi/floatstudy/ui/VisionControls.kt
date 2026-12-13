package com.lumi.floatstudy.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumi.floatstudy.capture.CapturePreferences
import com.lumi.floatstudy.capture.VisionTarget
import com.lumi.floatstudy.core.StudyEngine

/** An inline choice, not a dialog window (the overlay has no Activity token). */
@Composable
fun VisionControls() {
    val context = LocalContext.current
    val revision by CapturePreferences.changes.collectAsState()
    val ui by StudyEngine.ui.collectAsState()
    val model = CapturePreferences.selected()
    val target = VisionTarget.from(model)
    val active = remember(revision, ui.selectedModel, target) {
        CapturePreferences.allowed(context, model) != null
    }
    var pending by remember(target, revision) { mutableStateOf(false) }
    val duration = if (reducedMotion()) 0 else 230
    GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 15.dp, vertical = 13.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("视觉直传 · 一点识题", color = Ink, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(when {
                    target == null -> "请切换到支持图片的模型，例如 Agnes 3 Flash。"
                    active -> "单击悬浮球即把整屏发往 ${model?.title}，免框选、免 OCR。"
                    else -> "开启后，单击悬浮球直接识题。不开启则沿用框选或本地 OCR。"
                }, color = SoftText, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = active, enabled = target != null,
                onCheckedChange = { enabled ->
                    if (!enabled) CapturePreferences.setDirectVision(context, null)
                    else pending = !pending
                })
        }
        AnimatedVisibility(pending && target != null, enter = expandVertically(tween(duration)),
            exit = shrinkVertically(tween(duration))) {
            Column {
                Spacer(Modifier.height(9.dp))
                Text("仅在你点截图时发送整屏，可能包含通知和个人信息。请先隐藏敏感信息。仅授权当前模型，换地址后需重新确认。不会后台监控。", color = Ink,
                    style = MaterialTheme.typography.bodySmall)
                Text("${target?.model} · ${target?.endpoint}", color = SoftText,
                    style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { pending = false }) { Text("暂不开启") }
                    Button(onClick = {
                        CapturePreferences.setDirectVision(context, target)
                        pending = false
                    }) { Text("同意并开启") }
                }
            }
        }
    }
}

/** Home and earlier items in a multi-image answer keep the same reading order as the main card. */
@Composable
fun CompactAnswer(item: com.lumi.floatstudy.core.Answer) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("答案 · AI 推断", color = Lavender, style = MaterialTheme.typography.labelSmall)
        MarkdownRichText(markdown = item.answer, color = Ink,
            baseStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        Text("原题", color = SoftText, style = MaterialTheme.typography.labelSmall)
        Text(item.question, color = Ink, style = MaterialTheme.typography.bodyMedium)
        Text("解析", color = Lavender, style = MaterialTheme.typography.labelSmall)
        MarkdownRichText(markdown = item.analysis, color = Ink,
            baseStyle = MaterialTheme.typography.bodyMedium)
    }
}
