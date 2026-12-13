package com.lumi.floatstudy.ui

import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.lumi.floatstudy.core.WorkStage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Lumi Prism visual system — intentionally not a generic iOS clone.
val Night = Color(0xFFF5F6FB)
val Ink = Color(0xFF171B2C)
val Glass = Color(0xFFFEFEFF)
val SoftText = Color(0xFF66708A)
val Lavender = Color(0xFF6857EA)
val Aqua = Color(0xFF197C96)
val Violet = Color(0xFF9D7CFF)
val Mint = Color(0xFF77D8C5)
val Hairline = Color(0xFFE5E7F1)
val Success = Color(0xFF13846B)
val Warning = Color(0xFF9A641F)
val Danger = Color(0xFFB63F5B)

val LumiAccentBrush = Brush.linearGradient(
    listOf(Color(0xFF5F52E8), Color(0xFF876CFF), Color(0xFF61C9D1))
)
val LumiPearlBrush = Brush.linearGradient(
    listOf(Color(0xFFFFFFFF), Color(0xFFF8F5FF), Color(0xFFF0F5FF))
)

private val LumiTypography = Typography(
    headlineLarge = TextStyle(fontSize = 34.sp, lineHeight = 39.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.0).sp),
    headlineMedium = TextStyle(fontSize = 27.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .35.sp)
)

@Composable
fun LumiTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(
        primary = Lavender,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFEAE5FF),
        onPrimaryContainer = Color(0xFF35298E),
        secondary = Aqua,
        background = Night,
        surface = Glass,
        onBackground = Ink,
        onSurface = Ink,
        surfaceVariant = Color(0xFFF0F2F8),
        onSurfaceVariant = SoftText,
        outline = Hairline,
        error = Danger
    )
    MaterialTheme(colorScheme = colors, typography = LumiTypography, content = content)
}

@Composable
fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/** Ambient brand background: static structure with a very slow living highlight. */
@Composable
fun LumiBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val reduce = reducedMotion()
    val infinite = rememberInfiniteTransition(label = "lumi ambient")
    val drift by infinite.animateFloat(
        initialValue = -0.10f,
        targetValue = 0.10f,
        animationSpec = infiniteRepeatable(
            tween(if (reduce) 120000 else 9000, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ), label = "aurora drift"
    )
    Box(modifier.background(Night)) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(0xFFF8F9FD), Color(0xFFF2F4FA), Color(0xFFF6F6FB))
                )
            )
            val w = size.width
            val h = size.height
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFB9A8FF).copy(alpha = .23f), Color.Transparent),
                    center = Offset(w * (.82f + drift), h * .12f), radius = w * .62f
                ), radius = w * .62f, center = Offset(w * (.82f + drift), h * .12f)
            )
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFF77DCE1).copy(alpha = .15f), Color.Transparent),
                    center = Offset(w * (.05f - drift), h * .58f), radius = w * .55f
                ), radius = w * .55f, center = Offset(w * (.05f - drift), h * .58f)
            )
            drawCircle(Color.White.copy(alpha = .70f), radius = 1.2.dp.toPx(), center = Offset(w * .17f, h * .13f))
            drawCircle(Color(0xFF8E78F5).copy(alpha = .18f), radius = 1.6.dp.toPx(), center = Offset(w * .89f, h * .40f))
            drawCircle(Color(0xFF63BFCB).copy(alpha = .16f), radius = 1.3.dp.toPx(), center = Offset(w * .12f, h * .76f))
        }
        content()
    }
}

@Composable
fun LumiBadge(text: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    val bg = if (accent) Color(0xFFEAE5FF) else Color.White.copy(alpha = .72f)
    val fg = if (accent) Color(0xFF5743C9) else SoftText
    Box(
        modifier.clip(RoundedCornerShape(99.dp)).background(bg)
            .border(.7.dp, if (accent) Color(0xFFD8D0FF) else Hairline, RoundedCornerShape(99.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(text, color = fg, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun SectionEyebrow(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier = modifier, color = Lavender,
        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
}

@Composable
fun LumiIconTile(icon: @Composable () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(42.dp)
            .shadow(7.dp, RoundedCornerShape(15.dp), ambientColor = Color(0x22685BCE), spotColor = Color(0x22685BCE))
            .clip(RoundedCornerShape(15.dp))
            .background(LumiPearlBrush)
            .border(.8.dp, Color.White, RoundedCornerShape(15.dp)),
        contentAlignment = Alignment.Center
    ) { icon() }
}

/** FMV-STATUS-001: one status object continuously becomes progress / check / cross. */
@Composable
fun StatusMorph(stage: WorkStage, modifier: Modifier = Modifier) {
    val reduce = reducedMotion()
    val complete by animateFloatAsState(
        if (stage == WorkStage.DONE || stage == WorkStage.FAILED || stage == WorkStage.CANCELLED) 1f else 0f,
        animationSpec = if (reduce) snap() else tween(280), label = "status morph"
    )
    val transition = rememberInfiniteTransition(label = "working arc")
    val degree by transition.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(if (reduce) 120000 else 1150, easing = LinearEasing)), label = "arc rotation"
    )
    Canvas(modifier.size(28.dp)) {
        val color = when (stage) {
            WorkStage.DONE -> Success
            WorkStage.FAILED -> Danger
            WorkStage.CANCELLED -> SoftText
            else -> Aqua
        }
        val stroke = 2.6.dp.toPx()
        if (stage == WorkStage.THINKING || stage == WorkStage.RECOGNIZING) {
            drawArc(color.copy(alpha = .16f), 0f, 360f, false, style = Stroke(stroke))
            rotate(degree) { drawArc(color, 0f, 115f, false, style = Stroke(stroke, cap = StrokeCap.Round)) }
        } else {
            drawArc(color.copy(alpha = .22f), -90f, 360f, false, style = Stroke(stroke))
            drawArc(color, -90f, 360f * (1f - complete), false, style = Stroke(stroke, cap = StrokeCap.Round))
            if (complete > 0) {
                val path = Path()
                if (stage == WorkStage.DONE) {
                    path.moveTo(size.width * .27f, size.height * .52f)
                    path.lineTo(size.width * .45f, size.height * .69f)
                    path.lineTo(size.width * .77f, size.height * .33f)
                } else {
                    path.moveTo(size.width * .34f, size.height * .34f)
                    path.lineTo(size.width * .67f, size.height * .67f)
                    path.moveTo(size.width * .67f, size.height * .34f)
                    path.lineTo(size.width * .34f, size.height * .67f)
                }
                drawPath(path, color, style = Stroke(stroke * 1.1f * complete, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** Opal Current: async status is painted into the identity of the orb instead of replacing it. */
@Composable
fun FloatingOrb(pressed: Boolean = false, rippleSerial: Int = 0) {
    val reduce = reducedMotion()
    val current by com.lumi.floatstudy.core.StudyEngine.ui.collectAsState()
    val busy = current.stage == WorkStage.THINKING || current.stage == WorkStage.RECOGNIZING
    val ambient = rememberInfiniteTransition(label = "opal material")
    val breathing by ambient.animateFloat(
        0.986f, 1.026f,
        infiniteRepeatable(tween(if (reduce) 120000 else 2300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "orb breath"
    )
    val orbit by ambient.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(if (reduce) 120000 else 1720, easing = LinearEasing)), label = "opal orbit"
    )
    val lightLength by ambient.animateFloat(
        60f, 106f,
        infiniteRepeatable(tween(if (reduce) 120000 else 1050, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "traveling light"
    )
    val satelliteAngle by ambient.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(if (reduce) 120000 else 6400, easing = LinearEasing)), label = "satellite orbit"
    )
    val twinkle by ambient.animateFloat(
        .67f, 1f,
        infiniteRepeatable(tween(if (reduce) 120000 else 1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "satellite shimmer"
    )
    val pressScale by animateFloatAsState(
        if (pressed) .90f else 1f,
        if (reduce) snap() else spring(dampingRatio = .66f, stiffness = 680f), label = "orb rebound"
    )
    val wave = remember { Animatable(1f) }
    LaunchedEffect(rippleSerial) {
        if (rippleSerial > 0 && !reduce) {
            wave.snapTo(0f); wave.animateTo(1f, tween(430, easing = FastOutSlowInEasing))
        } else wave.snapTo(1f)
    }
    var wasBusy by remember { mutableStateOf(false) }
    val finishFlash = remember { Animatable(0f) }
    LaunchedEffect(current.stage) {
        if (busy) { wasBusy = true; finishFlash.snapTo(0f) } else {
            if (wasBusy && (current.stage == WorkStage.DONE || current.stage == WorkStage.FAILED)) {
                if (!reduce) {
                    finishFlash.animateTo(.68f, tween(125)); finishFlash.animateTo(0f, tween(410, easing = FastOutSlowInEasing))
                } else finishFlash.snapTo(0f)
            }
            wasBusy = false
        }
    }
    Box(
        Modifier.fillMaxSize().semantics {
            contentDescription = if (busy) "Lumi 正在${if (current.stage == WorkStage.RECOGNIZING) "识别" else "解答"}"
            else "Lumi 悬浮球，单击截图、双击最近聊天、长按粘贴题目，拖动移动"
        }, contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(com.lumi.floatstudy.R.drawable.ic_lumi_orb), contentDescription = null,
            modifier = Modifier.size(52.dp).graphicsLayer {
                scaleX = breathing * pressScale; scaleY = breathing * pressScale
            }
        )
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val unit = size.minDimension
            if (wave.value < 1f) {
                drawCircle(Color(0xFFC9B9FF).copy(alpha = (1f - wave.value) * .45f),
                    radius = unit * (.20f + wave.value * .27f), center = center,
                    style = Stroke(width = (2.1f - wave.value).dp.toPx()))
                drawCircle(Color.White.copy(alpha = (1f - wave.value) * .30f),
                    radius = unit * (.21f + wave.value * .19f), center = center,
                    style = Stroke(width = 1.dp.toPx()))
            }
            val orbitAngle = Math.toRadians((if (reduce) 45f else satelliteAngle).toDouble())
            fun satellite(angle: Double, radius: Float, brightness: Float) {
                val x = center.x + unit * .412f * cos(angle).toFloat()
                val y = center.y + unit * .359f * sin(angle).toFloat()
                val tailAngle = angle - .20
                val tail = Offset(center.x + unit * .412f * cos(tailAngle).toFloat(),
                    center.y + unit * .359f * sin(tailAngle).toFloat())
                drawLine(Color(0xFFC4ACFF).copy(alpha = .36f * brightness), tail, Offset(x, y),
                    1.25.dp.toPx(), StrokeCap.Round)
                drawCircle(Color(0xFFCCBEFF).copy(alpha = .30f * brightness), radius * 1.8f, Offset(x, y))
                val star = Path().apply {
                    moveTo(x, y - radius)
                    quadraticTo(x + radius * .23f, y - radius * .23f, x + radius, y)
                    quadraticTo(x + radius * .23f, y + radius * .23f, x, y + radius)
                    quadraticTo(x - radius * .23f, y + radius * .23f, x - radius, y)
                    quadraticTo(x - radius * .23f, y - radius * .23f, x, y - radius)
                    close()
                }
                drawPath(star, Color.White.copy(alpha = brightness))
            }
            satellite(orbitAngle, unit * .043f, twinkle)
            satellite(orbitAngle + PI * 1.10, unit * .026f, .66f * twinkle)
            if (busy) {
                val rimRadius = unit * .337f
                val diameter = rimRadius * 2f
                val topLeft = Offset(center.x - rimRadius, center.y - rimRadius)
                drawArc(
                    color = if (current.stage == WorkStage.RECOGNIZING) Color(0xFF72DDF3).copy(alpha = .18f)
                    else Color(0xFFB8A0FF).copy(alpha = .24f),
                    startAngle = orbit - 90f, sweepAngle = lightLength + 18f, useCenter = false,
                    topLeft = topLeft, size = Size(diameter, diameter), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color(0xFFB3A5FE), Color.White, Color(0xFF87F0F4), Color(0xFFD4B5FF), Color(0xFFB3A5FE)), center),
                    startAngle = orbit - 90f, sweepAngle = lightLength, useCenter = false,
                    topLeft = topLeft, size = Size(diameter, diameter), style = Stroke(2.3.dp.toPx(), cap = StrokeCap.Round)
                )
                val glowAngle = Math.toRadians((orbit - 90f + lightLength).toDouble())
                drawCircle(Color.White.copy(alpha = .98f), 1.75.dp.toPx(),
                    Offset(center.x + rimRadius * cos(glowAngle).toFloat(), center.y + rimRadius * sin(glowAngle).toFloat()))
                drawArc(Color(0xFFD9C6FF).copy(alpha = .72f), 90f - orbit * .55f, 37f, false,
                    topLeft, Size(diameter, diameter), style = Stroke(1.35.dp.toPx(), cap = StrokeCap.Round))
            }
            if (finishFlash.value > 0f) {
                val finishColor = if (current.stage == WorkStage.DONE) Color(0xFF94ECE0) else Color(0xFFF5B0D8)
                drawCircle(finishColor.copy(alpha = .55f * finishFlash.value),
                    unit * (.345f + (1f - finishFlash.value) * .06f), center,
                    style = Stroke((2.4f * finishFlash.value).dp.toPx()))
            }
        }
    }
}

/** FMV-NAV-GOOEY-001, adapted for Compose: one elastic identity moves between labels. */
@Composable
fun GooeyTabs(
    labels: List<String>, selected: Int, onPick: (Int) -> Unit,
    modifier: Modifier = Modifier, compact: Boolean = false
) {
    if (labels.isEmpty()) return
    val reduce = reducedMotion()
    val elastic = remember { Animatable(1f) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(selected) {
        if (initialized && !reduce) {
            elastic.snapTo(1.13f)
            elastic.animateTo(1f, spring(dampingRatio = .58f, stiffness = 360f))
        } else { elastic.snapTo(1f); initialized = true }
    }
    val height = if (compact) 38.dp else 50.dp
    val outer = if (compact) 20.dp else 26.dp
    val inner = if (compact) 17.dp else 22.dp
    BoxWithConstraints(
        modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(outer))
            .background(Color.White.copy(alpha = .62f))
            .border(.8.dp, Color.White.copy(alpha = .96f), RoundedCornerShape(outer))
    ) {
        val each = maxWidth / labels.size
        val x by animateDpAsState(
            each * selected,
            if (reduce) snap() else spring(dampingRatio = .82f, stiffness = 430f), label = "liquid tab offset"
        )
        Box(
            Modifier.offset(x = x).width(each).fillMaxHeight().padding(3.dp)
                .graphicsLayer { scaleX = elastic.value }
                .shadow(if (compact) 5.dp else 8.dp, RoundedCornerShape(inner),
                    ambientColor = Color(0x286756EA), spotColor = Color(0x286756EA))
                .background(LumiPearlBrush, RoundedCornerShape(inner))
                .border(.8.dp, Color.White, RoundedCornerShape(inner))
        )
        Row(Modifier.fillMaxSize()) {
            labels.forEachIndexed { i, label ->
                val interactions = remember { MutableInteractionSource() }
                val pressed by interactions.collectIsPressedAsState()
                val textScale by animateFloatAsState(
                    if (pressed) .94f else 1f,
                    if (reduce) snap() else spring(dampingRatio = .72f, stiffness = 750f), label = "tab press"
                )
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .clickable(interactionSource = interactions, indication = null) { if (i != selected) onPick(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (i == selected) Color(0xFF4D3DC0) else SoftText,
                        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.graphicsLayer { scaleX = textScale; scaleY = textScale }
                    )
                }
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    padding: PaddingValues = PaddingValues(17.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val bg = if (accent) Brush.linearGradient(
        listOf(Color(0xFFFDFBFF), Color(0xFFF3EFFF), Color(0xFFF2F9FC))
    ) else Brush.verticalGradient(listOf(Color.White.copy(alpha = .94f), Color(0xFFFBFBFE).copy(alpha = .96f)))
    Column(
        modifier.shadow(10.dp, shape, ambientColor = Color(0x1457689D), spotColor = Color(0x1857689D))
            .clip(shape).background(bg)
            .border(.8.dp, if (accent) Color(0xFFDCD4FF) else Color.White, shape)
            .padding(padding),
        content = content
    )
}
