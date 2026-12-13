package com.lumi.floatstudy.overlay

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.Job
import kotlin.math.abs
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.lumi.floatstudy.core.*
import com.lumi.floatstudy.capture.CapturePreferences
import com.lumi.floatstudy.ui.*
import kotlinx.coroutines.delay
import java.util.UUID

/** A stable compositor-sized overlay. The visible sheet changes height INSIDE this surface;
 * WindowManager resizes only at drag start / when motion finishes (never every frame).
 * Slow release stays at any height. A decisive fling alone chooses an endpoint. */
@Composable
fun OverlayPanel(mode: PanelMode, onClose: () -> Unit, onCapture: () -> Unit,
                 onLegacyCapture: () -> Unit, onPaste: () -> Unit,
                 onSettings: () -> Unit, onResult: () -> Unit,
                 onTools: () -> Unit, onOpenApp: () -> Unit,
                 onSheetPrepare: (Float) -> Unit,
                 onSheetRest: (Float, String) -> Unit,
                 suspendAutoExpand: Boolean, resumeFromPreviewSignal: Int) {
    LumiTheme {
        val reduce = reducedMotion()
        val scope = rememberCoroutineScope()
        val keyboard = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current
        val density = LocalDensity.current
        val configuration = LocalConfiguration.current
        // Do not recalculate the maximum when the IME opens (same rotation/width).
        val maxDp = remember(configuration.orientation, configuration.screenWidthDp) {
            SheetViewportGeometry.maxHeightDp(configuration.screenHeightDp.toFloat())
        }
        val minDp = SheetViewportGeometry.MIN_PREVIEW_DP
        val pxPerDp = density.density
        val position = remember { Animatable(maxDp) }
        var tracking by remember { mutableStateOf(false) }
        var fingerHeight by remember { mutableFloatStateOf(maxDp) }
        var dragOrigin by remember { mutableFloatStateOf(maxDp) }
        var velocityTracker by remember { mutableStateOf(VelocityTracker()) }
        var motionJob by remember { mutableStateOf<Job?>(null) }
        var previousPage by remember { mutableStateOf(PanelMode.MENU) }
        var pasteDraft by remember { mutableStateOf("") }
        var followUpDraft by remember { mutableStateOf("") }
        // Pointer-input callbacks are long-lived; always read the latest draft.
        val latestPasteDraft by rememberUpdatedState(pasteDraft)
        val activeMode by rememberUpdatedState(mode)
        val currentPage = if (mode != PanelMode.NONE) mode else previousPage
        // Nearly critically-damped: no elastic overshoot, especially on short collapse distance.
        val controlledSpring = spring<Float>(dampingRatio = 1f, stiffness = 455f)

        val moveTo: (Float) -> Unit = { targetDp ->
            if (targetDp <= minDp + 1f) {
                keyboard?.hide()
                focusManager.clearFocus(force = true)
            }
            onSheetPrepare(maxDp)
            motionJob?.cancel()
            motionJob = scope.launch {
                position.stop()
                if (tracking) {
                    position.snapTo(fingerHeight.coerceIn(minDp, maxDp))
                    tracking = false
                }
                val bounded = targetDp.coerceIn(minDp, maxDp)
                if (reduce) position.snapTo(bounded)
                else position.animateTo(bounded, controlledSpring)
                if (activeMode != PanelMode.NONE) {
                    withFrameNanos { }
                    onSheetRest(bounded, pasteDraft)
                }
            }
        }

        LaunchedEffect(mode, maxDp) {
            if (mode != PanelMode.NONE) {
                motionJob?.cancel()
                if (mode == PanelMode.PASTE && previousPage == PanelMode.RESULT) {
                    pasteDraft = StudyEngine.ui.value.question
                }
                previousPage = mode
                tracking = false
                position.stop()
                // A collapsed preview is reopened when navigating to another full page;
                // intermediate user-chosen heights survive page changes.
                if (position.value <= minDp + 4f && !suspendAutoExpand) {
                    onSheetPrepare(maxDp)
                    if (reduce) position.snapTo(maxDp)
                    else position.animateTo(maxDp, controlledSpring)
                    if (activeMode != PanelMode.NONE) {
                        withFrameNanos { }
                        onSheetRest(maxDp, pasteDraft)
                    }
                }
            }
        }

        // The separate preview already covers the first frame. Start the
        // underlying panel's expansion only AFTER the hand-off is complete.
        LaunchedEffect(resumeFromPreviewSignal) {
            if (resumeFromPreviewSignal > 0 && mode != PanelMode.NONE) moveTo(maxDp)
        }
        val sheetDp = (if (tracking) fingerHeight else position.value).coerceIn(minDp, maxDp)
        // Only truly collapsed is the preview. Intermediate heights retain normal content.
        val handleDrag = Modifier.pointerInput(maxDp, pxPerDp) {
            detectVerticalDragGestures(
                onDragStart = { _ ->
                    motionJob?.cancel()
                    dragOrigin = position.value.coerceIn(minDp, maxDp)
                    fingerHeight = dragOrigin
                    // Keep velocity coordinates independent of the moving handle's local origin.
                    velocityTracker = VelocityTracker().apply {
                        addPosition(android.os.SystemClock.uptimeMillis(), Offset.Zero)
                    }
                    onSheetPrepare(maxDp)
                    tracking = true
                    scope.launch { position.stop() }
                },
                onVerticalDrag = { change, deltaY ->
                    if (tracking) {
                        change.consume()
                        // Strict 1:1 drag; no interpolation or spring under the finger.
                        fingerHeight = (fingerHeight - deltaY / pxPerDp).coerceIn(minDp, maxDp)
                        velocityTracker.addPosition(change.uptimeMillis,
                            Offset(0f, (dragOrigin - fingerHeight) * pxPerDp))
                    }
                },
                onDragEnd = {
                    if (tracking) {
                        val vPx = velocityTracker.calculateVelocity().y
                        val start = dragOrigin
                        val current = fingerHeight
                        val d = SheetPhysics.release(current, minDp, maxDp, vPx / pxPerDp,
                            abs(current - start))
                        if (d.heightDp <= minDp + 1f) {
                            keyboard?.hide(); focusManager.clearFocus(force = true)
                        }
                        motionJob?.cancel()
                        motionJob = scope.launch {
                            position.stop()
                            position.snapTo(current)
                            tracking = false
                            if (d.animated && !reduce) {
                                position.animateTo(d.heightDp, controlledSpring,
                                    initialVelocity = (-vPx / pxPerDp).coerceIn(-1450f, 1450f))
                            } else position.snapTo(d.heightDp)
                            if (activeMode != PanelMode.NONE) {
                                withFrameNanos { }
                                onSheetRest(d.heightDp, latestPasteDraft)
                            }
                        }
                    }
                },
                onDragCancel = {
                    if (tracking) {
                        motionJob?.cancel()
                        val stoppedAt = fingerHeight
                        motionJob = scope.launch {
                            position.stop(); position.snapTo(stoppedAt)
                            tracking = false
                            if (activeMode != PanelMode.NONE) {
                                withFrameNanos { }
                                onSheetRest(stoppedAt, latestPasteDraft)
                            }
                        }
                    }
                }
            )
        }
        val ui by StudyEngine.ui.collectAsState()
        // Layout against the REAL WindowManager viewport (not maxDp). During drag
        // the service enlarges that viewport once; at rest it can shrink it once.
        // Bottom alignment then stays invariant across both viewport sizes.
        if (mode != PanelMode.NONE) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Column(Modifier.fillMaxWidth().height(sheetDp.dp)
                    .shadow(13.dp, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                        ambientColor = Color(0x225B5F86), spotColor = Color(0x225B5F86))
                    .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                    // One stable pearl material sits beneath full and preview states.
                    .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF8F7FC))))
                    .border(.8.dp, Color.White, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))) {
                    Box(Modifier.fillMaxWidth().height(40.dp).then(handleDrag),
                        contentAlignment = Alignment.Center) {
                        Box(Modifier.size(38.dp, 4.dp).clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFC5C6D4)))
                    }
                    // Preview and full page are drawn above the SAME opaque sheet.
                    // Blend just the CONTENT near minimum height; never switch the
                    // whole panel at a magic threshold (the old sudden flash).
                    val previewBlend = SheetViewportGeometry.previewBlend(sheetDp)
                    val fullBlend = 1f - previewBlend
                    Box(Modifier.fillMaxSize().clipToBounds()
                        .background(Color(0xFFFCFCFF))) {
                        Column(Modifier.fillMaxSize()
                            .graphicsLayer { alpha = fullBlend }) {

                        val models = remember(ui.selectedModel) { StudyEngine.settings.models() }
                        val topModels = if (models.size <= 2) models else {
                            val selectedModel = models.firstOrNull { it.id == ui.selectedModel }
                            (models.take(1) + listOfNotNull(
                                selectedModel?.takeUnless { it.id == models.firstOrNull()?.id }
                                    ?: models.getOrNull(1))).distinctBy { it.id }
                        }
                        val modelIndex = topModels.indexOfFirst { it.id == ui.selectedModel }.coerceAtLeast(0)
                        Row(Modifier.fillMaxWidth().height(54.dp).padding(start=12.dp,end=10.dp),
                            verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            if (currentPage == PanelMode.RESULT) {
                                Box(Modifier.weight(1f)) {
                                    GooeyTabs(topModels.map { it.title.replace(" Flash", "") },
                                        modelIndex, { StudyEngine.select(topModels[it].id) }, compact = true)
                                }
                            } else {
                                Text(when (currentPage) {
                                    PanelMode.PASTE -> "粘贴 / 编辑题目"
                                    PanelMode.SETTINGS -> "模型设置"
                                    else -> "Lumi · 工具台"
                                }, Modifier.weight(1f).padding(start=5.dp), color=Ink,
                                    fontWeight=FontWeight.Bold, style=MaterialTheme.typography.titleMedium)
                            }
                            IconButton(onClick=onOpenApp, modifier=Modifier.size(42.dp)) {
                                Icon(Icons.Rounded.OpenInNew, "进入 Lumi App", tint=Lavender,
                                    modifier=Modifier.size(20.dp))
                            }
                            IconButton(onClick=onTools, modifier=Modifier.size(42.dp),
                                enabled = currentPage != PanelMode.MENU) {
                                Icon(Icons.Rounded.Dashboard, "切换到工具台",
                                    tint=if(currentPage == PanelMode.MENU) SoftText else Lavender,
                                    modifier=Modifier.size(21.dp))
                            }
                            IconButton(onClick={ moveTo(minDp) },modifier=Modifier.size(42.dp)) {
                                Icon(Icons.Rounded.KeyboardArrowDown, "收起为底部卡片", tint=Ink)
                            }
                            IconButton(onClick=onClose,modifier=Modifier.size(42.dp)) {
                                Icon(Icons.Rounded.Close, "关闭悬浮窗", tint=Ink)
                            }
                        }
                        // Stable opaque container stays in place across all page transitions.
                        Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFFFCFCFF))) {
                            AnimatedContent(targetState=currentPage,
                                transitionSpec={
                                    (fadeIn(tween(if(reduce) 1 else 140)) +
                                        slideInHorizontally(initialOffsetX={it/12},
                                            animationSpec=tween(if(reduce) 1 else 175))) togetherWith
                                        (fadeOut(tween(if(reduce) 1 else 105)) +
                                            slideOutHorizontally(targetOffsetX={-it/12},
                                                animationSpec=tween(if(reduce) 1 else 155)))
                                }, label="unified floating workstation") { page ->
                                when(page) {
                                    PanelMode.MENU -> ToolMenu(onCapture,onLegacyCapture,onPaste,onSettings,onResult)
                                    PanelMode.PASTE -> PasteContent(onResult,pasteDraft,{pasteDraft=it})
                                    PanelMode.SETTINGS -> SettingsContent(onResult)
                                    PanelMode.RESULT -> ResultContent(onCapture,onPaste,onSettings,
                                        followUpDraft, { followUpDraft = it })
                                    PanelMode.NONE -> Unit
                                }
                            }
                        }
                    
                        }
                        if (previewBlend > 0f) {
                            SheetPeekRow(currentPage, ui, pasteDraft,
                                Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                                    .height((minDp - 40f).dp)
                                    .graphicsLayer { alpha = previewBlend },
                                enabled = previewBlend > .98f, onExpand = { moveTo(maxDp) })
                        }
                    }
                }
            }
        }
    }
}

/** The *same* preview body is rendered inside the travelling sheet and
 * inside the tiny independent preview window. Its coordinates never change
 * during the compositor handoff. */
@Composable
internal fun SheetPeekRow(
    page: PanelMode, ui: WorkUi, draft: String,
    modifier: Modifier = Modifier, enabled: Boolean = true,
    onExpand: () -> Unit
) {
    Row(
        modifier.clickable(enabled = enabled, indication = null,
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { onExpand() }
            .padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LumiIconTile({
            Icon(
                when (page) {
                    PanelMode.RESULT -> Icons.Rounded.AutoAwesome
                    PanelMode.PASTE -> Icons.Rounded.ContentPaste
                    PanelMode.SETTINGS -> Icons.Rounded.Tune
                    else -> Icons.Rounded.Dashboard
                }, null, tint = Lavender, modifier = Modifier.size(21.dp)
            )
        })
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    when (page) {
                        PanelMode.RESULT -> "答案预览"
                        PanelMode.PASTE -> "粘贴题目"
                        PanelMode.SETTINGS -> "模型设置"
                        else -> "Lumi 工具台"
                    }, color = SoftText, style = MaterialTheme.typography.labelSmall
                )
                if (page == PanelMode.RESULT && (ui.stage == WorkStage.THINKING || ui.stage == WorkStage.RECOGNIZING)) {
                    LatticeThinking(working = true, finished = false,
                        startedElapsedMs = ui.chatStartedElapsedMs ?: ui.solveStartedElapsedMs,
                        showLabel = false)
                }
            }
            Text(
                when (page) {
                    PanelMode.RESULT -> ui.answer?.answer?.replace('\n', ' ')
                        ?: ui.chatTurns.lastOrNull()?.text?.replace('\n', ' ')?.take(80)
                        ?: if (ui.stage == WorkStage.THINKING || ui.stage == WorkStage.RECOGNIZING) "正在为你处理…" else "点击展开继续学习"
                    PanelMode.PASTE -> draft.ifBlank { "点击展开，粘贴或编辑题目" }
                    PanelMode.SETTINGS -> "选择模型 · API · 图片输入"
                    else -> "截图 · 粘贴 · 答案 · 模型"
                },
                color = Ink, fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium
            )
        }
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFFF0EDFF)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, "点击展开", tint = Lavender, modifier = Modifier.size(20.dp))
        }
    }
}

/** Dedicated, already-mounted preview surface. Geometry matches the travelling preview exactly. */
@Composable
internal fun OverlayPeek(mode: PanelMode, draft: String, onExpand: () -> Unit) {
    LumiTheme {
        val state by StudyEngine.ui.collectAsState()
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.fillMaxWidth().height(SheetViewportGeometry.MIN_PREVIEW_DP.dp)
                    .shadow(13.dp, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                        ambientColor = Color(0x225B5F86), spotColor = Color(0x225B5F86))
                    .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF8F7FC))))
                    .border(.8.dp, Color.White, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
            ) {
                Box(
                    Modifier.fillMaxWidth().height(40.dp).clickable(onClick = onExpand),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(38.dp, 4.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFC5C6D4)))
                }
                SheetPeekRow(mode, state, draft, Modifier.fillMaxWidth().weight(1f), onExpand = onExpand)
            }
        }
    }
}

@Composable
private fun ToolMenu(
    onCapture: () -> Unit, onLegacyCapture: () -> Unit,
    onPaste: () -> Unit, onSettings: () -> Unit, onResult: () -> Unit
) {
    val context = LocalContext.current
    var autoScreenshot by remember { mutableStateOf(CapturePreferences.isAutomatic(context)) }
    var directVision by remember { mutableStateOf(CapturePreferences.isDirectVision(context)) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolActionTile("快速截图", "主动截取当前题目", Icons.Rounded.CropFree, onCapture, Modifier.weight(1f))
            ToolActionTile("粘贴题目", "编辑文字再发送", Icons.Rounded.ContentPaste, onPaste, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolActionTile("当前答案", "继续上一次结果", Icons.Rounded.AutoAwesome, onResult, Modifier.weight(1f))
            ToolActionTile("模型设置", "模型、密钥与图片", Icons.Rounded.Tune, onSettings, Modifier.weight(1f))
        }
        GlassCard(
            Modifier.fillMaxWidth().clickable(onClick = onLegacyCapture),
            padding = PaddingValues(horizontal = 15.dp, vertical = 13.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LumiIconTile({ Icon(Icons.Rounded.PhotoCamera, null, tint = Aqua, modifier = Modifier.size(20.dp)) })
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("系统授权截图", color = Ink, fontWeight = FontWeight.SemiBold)
                    Text("无障碍不可用时的 MediaProjection 备用通道", color = SoftText,
                        style = MaterialTheme.typography.labelSmall)
                }
                LumiBadge("备用")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.ChevronRight, null, tint = SoftText)
            }
        }
        GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 15.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("视觉直传 · 截图即答", color = Ink, fontWeight = FontWeight.SemiBold)
                    Text("支持图片的模型：整屏截图直接发给 AI，不经 OCR 或框选。截图可能包含隐私信息。",
                        color = SoftText, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.width(8.dp))
                Switch(checked = directVision, onCheckedChange = { enabled ->
                    directVision = enabled
                    CapturePreferences.setDirectVision(context, enabled)
                })
            }
        }
        GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 15.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("自动识别题目 · 免框选", color = Ink, fontWeight = FontWeight.SemiBold)
                    Text("视觉直传关闭或模型不支持图片时，开启它可走旧版整屏 OCR；关闭则手动框选。",
                        color = SoftText, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.width(8.dp))
                Switch(checked = autoScreenshot, onCheckedChange = { enabled ->
                    autoScreenshot = enabled
                    CapturePreferences.setAutomatic(context, enabled)
                })
            }
        }
        Text("截图只会在你主动触发后执行。", color = SoftText,
            style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ToolActionTile(
    title: String, detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit, modifier: Modifier = Modifier
) {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduce = reducedMotion()
    val scale by animateFloatAsState(
        if (pressed) .966f else 1f,
        if (reduce) snap() else spring(dampingRatio = .72f, stiffness = 720f), label = "tool tile press"
    )
    Column(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .height(132.dp)
            .shadow(8.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x125D6094), spotColor = Color(0x145D6094))
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color.White, Color(0xFFF7F5FF))))
            .border(.8.dp, Color.White, RoundedCornerShape(24.dp))
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(15.dp)
    ) {
        LumiIconTile({ Icon(icon, null, tint = Lavender, modifier = Modifier.size(21.dp)) })
        Spacer(Modifier.weight(1f))
        Text(title, color = Ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Text(detail, color = SoftText, style = MaterialTheme.typography.labelSmall, maxLines = 2)
    }
}

@Composable
private fun PasteContent(onResult: () -> Unit, input: String, setInput: (String) -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        if (input.isBlank()) {
            delay(220)
            val clip = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val value = runCatching { clip.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString() }.getOrNull()
            if (!value.isNullOrBlank()) setInput(value)
        }
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LumiBadge("TEXT INPUT", accent = true)
            Spacer(Modifier.width(8.dp))
            Text("支持直接修改 OCR / 剪贴板内容", color = SoftText, style = MaterialTheme.typography.labelSmall)
        }
        OutlinedTextField(
            input, { setInput(it) }, modifier = Modifier.fillMaxWidth().weight(1f),
            label = { Text("题目与选项") }, minLines = 3,
            placeholder = { Text("粘贴题目，或在这里直接输入…") },
            shape = RoundedCornerShape(22.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF8B79F6), unfocusedBorderColor = Hairline,
                focusedContainerColor = Color.White.copy(alpha = .72f), unfocusedContainerColor = Color.White.copy(alpha = .60f)
            )
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            OutlinedButton(
                onClick = {
                    val clip = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val value = runCatching { clip.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString() }.getOrNull()
                    if (!value.isNullOrBlank()) setInput(value)
                    else Toast.makeText(ctx, "剪贴板为空，可手动输入", Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("读取剪贴板")
            }
            Button(
                onClick = { StudyEngine.solveText(input); onResult() }, enabled = input.isNotBlank(),
                modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(18.dp)
            ) { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("发送解题") }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SettingsContent(onResult: () -> Unit) {
    val settings = StudyEngine.settings
    var models by remember { mutableStateOf(settings.models()) }
    var creating by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("https://") }
    var newModelId by remember { mutableStateOf("") }
    var newApiKey by remember { mutableStateOf("") }
    var newVision by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(settings.selected) }
    var key by remember(selected) { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    val existing = models.firstOrNull { it.id == selected }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LumiBadge("MODEL ROUTER", accent = true)
            Spacer(Modifier.width(8.dp))
            Text("当前模型会立即用于下一次请求", color = SoftText, style = MaterialTheme.typography.labelSmall)
        }
        models.forEach { m ->
            val active = selected == m.id
            GlassCard(
                Modifier.fillMaxWidth().clickable { selected = m.id; StudyEngine.select(m.id) },
                accent = active, padding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LumiIconTile({ Icon(if (m.vision) Icons.Rounded.Visibility else Icons.Rounded.SmartToy, null, tint = Lavender) })
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(m.title, fontWeight = FontWeight.SemiBold, color = Ink)
                            if (active) LumiBadge("ACTIVE", accent = true)
                        }
                        Text(m.modelId, color = SoftText, style = MaterialTheme.typography.bodySmall)
                    }
                    RadioButton(active, onClick = { selected = m.id; StudyEngine.select(m.id) })
                }
            }
        }
        existing?.let { model ->
            GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(15.dp)) {
                Text(if (settings.getKey(model.id).isBlank()) "配置 API Key" else "更新 API Key",
                    color = Ink, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    key, { key = it }, label = { Text("新的 API Key（留空不修改）") },
                    visualTransformation = if (showKey) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "显示或隐藏密钥")
                        }
                    }
                )
                Spacer(Modifier.height(9.dp))
                Button(
                    onClick = { if (key.isNotBlank()) { settings.setKey(model.id, key); key = "" }; onResult() },
                    modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(17.dp)
                ) { Text("保存并返回答案") }
            }
        }
        OutlinedButton(
            onClick = { creating = !creating }, modifier = Modifier.fillMaxWidth().height(49.dp), shape = RoundedCornerShape(18.dp)
        ) {
            Icon(if (creating) Icons.Rounded.ExpandLess else Icons.Rounded.Add, null)
            Spacer(Modifier.width(6.dp)); Text(if (creating) "收起新增模型" else "新增 OpenAI 兼容模型")
        }
        AnimatedVisibility(creating) {
            GlassCard(Modifier.fillMaxWidth(), accent = true) {
                Text("新模型", color = Ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(9.dp))
                OutlinedTextField(newTitle, { newTitle = it }, label = { Text("模型显示名") }, shape = RoundedCornerShape(17.dp))
                Spacer(Modifier.height(7.dp))
                OutlinedTextField(newUrl, { newUrl = it }, label = { Text("API Base URL · HTTPS") }, shape = RoundedCornerShape(17.dp))
                Spacer(Modifier.height(7.dp))
                OutlinedTextField(newModelId, { newModelId = it }, label = { Text("模型 ID") }, shape = RoundedCornerShape(17.dp))
                Spacer(Modifier.height(7.dp))
                OutlinedTextField(newApiKey, { newApiKey = it }, label = { Text("API Key") },
                    visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(17.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("支持图片输入", color = Ink)
                        Text("用于发送裁剪原图", color = SoftText, style = MaterialTheme.typography.labelSmall)
                    }
                    Switch(newVision, onCheckedChange = { newVision = it })
                }
                Button(
                    onClick = {
                        val model = AiModel(UUID.randomUUID().toString(), newTitle.trim(), newUrl.trim(), newModelId.trim(), newVision)
                        models = models + model
                        settings.saveModels(models)
                        if (newApiKey.isNotBlank()) settings.setKey(model.id, newApiKey)
                        selected = model.id; StudyEngine.select(model.id)
                        newApiKey = ""; creating = false
                    },
                    enabled = newTitle.isNotBlank() && newModelId.isNotBlank() && ApiUrl.endpoint(newUrl) != null,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(17.dp)
                ) { Text("添加并选中") }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

/** Conversation-first answer sheet. Everything above the composer scrolls; the compact
 * capture/paste capsule and input remain anchored and never overlap the host app. */
@Composable
private fun ResultContent(
    onCapture: () -> Unit, onPaste: () -> Unit, onSettings: () -> Unit,
    draft: String, onDraftChange: (String) -> Unit
) {
    val state by StudyEngine.ui.collectAsState()
    val scroll = rememberScrollState()
    val answerFocus = remember { BringIntoViewRequester() }
    // Once the model finishes a question, reveal the actual answer immediately,
    // not the top of a potentially long OCR question or the bottom of the analysis.
    LaunchedEffect(state.answer) {
        if (state.answer != null) {
            withFrameNanos { }
            delay(90)
            answerFocus.bringIntoView()
        }
    }
    val busy = state.chatLoading || state.stage == WorkStage.THINKING ||
        state.stage == WorkStage.RECOGNIZING
    LaunchedEffect(state.chatTurns.size, state.chatLoading) {
        if (state.chatTurns.isNotEmpty()) {
            withFrameNanos { }
            scroll.animateScrollTo(scroll.maxValue)
        }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFFFCFCFF))) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Keep 0.5.2 solve/ask/network/context pipeline unchanged. Only move
            // the 3x3 status row below its triggering question in the scroll view.
            if (state.question.isNotBlank()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(state.question, Modifier.fillMaxWidth(.88f)
                        .clip(RoundedCornerShape(18.dp)).background(Color(0xFFF0ECFF))
                        .padding(12.dp), maxLines = 7, overflow = TextOverflow.Ellipsis,
                        color = Ink, style = MaterialTheme.typography.bodyMedium)
                }
            }
            val solving = state.stage == WorkStage.THINKING || state.stage == WorkStage.RECOGNIZING
            val solveFailed = state.stage == WorkStage.FAILED || state.stage == WorkStage.CANCELLED
            val solved = state.stage == WorkStage.DONE && state.answer != null
            if (state.question.isNotBlank() && (solving || solveFailed || solved)) {
                LatticeThinking(working = solving, finished = solved, failed = solveFailed,
                    startedElapsedMs = state.solveStartedElapsedMs,
                    completedElapsedMs = state.solveElapsedMs,
                    modifier = Modifier.padding(start = 9.dp),
                    onStop = if (solving) ({ StudyEngine.cancel() }) else null,
                    showInlineBrandIcon = false)
            }
            if (state.directImage) {
                // Actual host state only: do not simulate OCR or internal reasoning.
                val traceLabel = when {
                    solved -> "截图已发送 · 题目与解析已返回（AI 推断）"
                    solveFailed -> "视觉识题未完成"
                    else -> "已取得截图 · 正在请求视觉模型"
                }
                Text(traceLabel, Modifier.padding(horizontal = 9.dp),
                    color = SoftText, style = MaterialTheme.typography.labelSmall)
            }
            if (state.error.isNotBlank()) {
                Text(state.error, Modifier.padding(horizontal = 8.dp),
                    color = Danger, style = MaterialTheme.typography.bodySmall)
                if (state.directImage && state.screenshotPath != null && !busy) {
                    TextButton(onClick = { StudyEngine.rerun() }) { Text("重试原图识题") }
                }
            }
            state.answer?.let { answer ->
                // The completed-status row above already carries the tiny brand mark.
                // No second icon + Lumi label here: show the answer immediately.
                Column(Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 21.dp,
                        bottomStart = 21.dp, bottomEnd = 21.dp))
                    .background(Color.White)
                    .border(.8.dp, Hairline, RoundedCornerShape(topStart = 8.dp,
                        topEnd = 21.dp, bottomStart = 21.dp, bottomEnd = 21.dp))
                    .padding(15.dp)) {
                    Column(Modifier.bringIntoViewRequester(answerFocus)) {
                        Text("AI 推断 · 答案", color = Lavender, fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.height(7.dp))
                        MarkdownRichText(markdown = answer.answer, color = Ink,
                            baseStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            paragraphSpacing = 5.dp)
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = Hairline)
                    Spacer(Modifier.height(11.dp))
                    Text("原题", color = SoftText, fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(5.dp))
                    Text(answer.question, color = Ink, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    var explanationOpen by remember(answer) { mutableStateOf(true) }
                    Row(Modifier.fillMaxWidth().clickable(indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {
                            explanationOpen = !explanationOpen
                        }, verticalAlignment = Alignment.CenterVertically) {
                        Text("解析", color = Lavender, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
                        Icon(if (explanationOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            "展开或收起解析", tint = SoftText, modifier = Modifier.size(18.dp))
                    }
                    AnimatedVisibility(explanationOpen) {
                        MarkdownRichText(markdown = answer.analysis, color = Ink,
                            modifier = Modifier.padding(top = 7.dp),
                            baseStyle = MaterialTheme.typography.bodyMedium,
                            paragraphSpacing = 6.dp)
                    }
                }
            }
            if (state.answer == null && state.chatTurns.isEmpty() && !busy && state.question.isBlank()) {
                Column(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Lavender, modifier = Modifier.size(24.dp))
                    Text("想学什么？", color = Ink, style = MaterialTheme.typography.titleMedium)
                    Text("截图一道题，或直接开始提问", color = SoftText,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            val latestUserIndex = state.chatTurns.indexOfLast { it.role == ChatRole.USER }
            state.chatTurns.forEachIndexed { idx, turn ->
                val mine = turn.role == ChatRole.USER
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine)
                    Arrangement.End else Arrangement.Start) {
                    Column(Modifier.fillMaxWidth(if (mine) .88f else .96f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (mine) Color(0xFFF0ECFF) else Color.White)
                        .border(.7.dp, if (mine) Color(0xFFE1D9FF) else Hairline,
                            RoundedCornerShape(18.dp)).padding(12.dp)) {
                        if (mine) Text(turn.text, color = Ink, style = MaterialTheme.typography.bodyMedium)
                        else MarkdownRichText(turn.text, color = Ink,
                            baseStyle = MaterialTheme.typography.bodyMedium, paragraphSpacing = 6.dp)
                    }
                }
                // The status belongs to THIS question, not a global header.
                // Place it after the most recent user turn and before AI response.
                if (idx == latestUserIndex && turn.role == ChatRole.USER) {
                    val answered = state.chatTurns.drop(idx + 1).any { it.role == ChatRole.ASSISTANT }
                    if (state.chatLoading || state.chatError.isNotBlank() ||
                        (answered && state.chatElapsedMs != null)) {
                        LatticeThinking(working = state.chatLoading,
                            finished = answered && !state.chatLoading,
                            failed = state.chatError.isNotBlank() && !state.chatLoading,
                            startedElapsedMs = state.chatStartedElapsedMs,
                            completedElapsedMs = state.chatElapsedMs,
                            modifier = Modifier.padding(start = 9.dp),
                            onStop = if (state.chatLoading) ({ StudyEngine.cancelChat() }) else null)
                    }
                    if (state.chatError.isNotBlank() && !state.chatLoading) {
                        Text(state.chatError, color = Danger, style = MaterialTheme.typography.bodySmall)
                        if (!answered) TextButton(onClick = { StudyEngine.retryLastChat() }) { Text("重试") }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        MiniLearningComposer(text = draft, onTextChange = onDraftChange,
            busy = busy,
            canFresh = state.answer != null || state.chatTurns.isNotEmpty(),
            onCapture = onCapture, onPaste = onPaste,
            onFresh = { StudyEngine.startFreshChat(); onDraftChange("") },
            onSend = {
                val q = draft.trim()
                if (q.isNotBlank()) {
                    StudyEngine.ask(q)
                    onDraftChange("")
                }
            })
    }
}

/** Minimal anchored input surface: attachment pill floats immediately above the composer. */
@Composable
private fun MiniLearningComposer(
    text: String, onTextChange: (String) -> Unit, busy: Boolean, canFresh: Boolean,
    onCapture: () -> Unit, onPaste: () -> Unit, onFresh: () -> Unit, onSend: () -> Unit
) {
    Column(Modifier.fillMaxWidth().background(Color(0xFFFCFCFF))
        .padding(start = 13.dp, end = 13.dp, top = 3.dp, bottom = 5.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Row(Modifier.height(31.dp)
                .clip(RoundedCornerShape(18.dp)).background(Color(0xFFF4F0FF))
                .border(.7.dp, Color(0xFFE6DFFD), RoundedCornerShape(18.dp))
                .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCapture, modifier = Modifier.size(29.dp), enabled = !busy) {
                    Icon(Icons.Rounded.CropFree, "截图搜题", tint = Lavender, modifier = Modifier.size(17.dp))
                }
                Box(Modifier.width(1.dp).height(14.dp).background(Color(0xFFDAD1F8)))
                IconButton(onClick = onPaste, modifier = Modifier.size(29.dp), enabled = !busy) {
                    Icon(Icons.Rounded.ContentPaste, "粘贴题目", tint = Lavender, modifier = Modifier.size(16.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.weight(1f).heightIn(min = 44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .border(1.dp, Color(0xFFE0DDED), RoundedCornerShape(22.dp))
                .padding(start = 10.dp, end = 11.dp, top = 9.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (canFresh) {
                    IconButton(onClick = onFresh, modifier = Modifier.size(25.dp)) {
                        Icon(Icons.Rounded.Add, "新话题", tint = SoftText,
                            modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                }
                androidx.compose.foundation.text.BasicTextField(
                    value = text,
                    onValueChange = { if (it.length <= 4000) onTextChange(it) },
                    modifier = Modifier.weight(1f).heightIn(min = 22.dp, max = 78.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (text.isNotBlank() && !busy) onSend()
                    }),
                    decorationBox = { inner ->
                        Box {
                            if (text.isBlank()) Text("输入问题…", color = SoftText,
                                style = MaterialTheme.typography.bodyMedium)
                            inner()
                        }
                    }
                )
            }
            FilledIconButton(onClick = onSend, enabled = text.isNotBlank() && !busy,
                modifier = Modifier.size(43.dp), shape = RoundedCornerShape(17.dp)) {
                Icon(Icons.Rounded.ArrowUpward, "发送提问", modifier = Modifier.size(20.dp))
            }
        }
    }
}
