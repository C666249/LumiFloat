package com.lumi.floatstudy.ui

import android.Manifest
import android.app.*
import android.content.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.lumi.floatstudy.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.lumi.floatstudy.capture.CaptureStorage
import com.lumi.floatstudy.capture.CapturePreferences
import com.lumi.floatstudy.capture.VisionTarget
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.lumi.floatstudy.capture.LumiScreenshotAccessibilityService
import com.lumi.floatstudy.capture.CropActivity
import com.lumi.floatstudy.core.*
import com.lumi.floatstudy.overlay.OverlayService
import com.lumi.floatstudy.updates.AppUpdater
import com.lumi.floatstudy.updates.UpdateRepository
import com.lumi.floatstudy.updates.Phase
import java.util.UUID

class MainActivity : ComponentActivity() {
    private val hasOverlay = mutableStateOf(false)
    private val hasAccess = mutableStateOf(false)
    private val notif = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if(Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
        if (savedInstanceState == null) processShare(intent)
        setContent { LumiTheme { AppHome(hasOverlay.value, hasAccess.value,
            ::requestOverlay, ::requestAccessibility, ::openBackgroundSettings,
            ::startOrb, ::stopOrb, ::openStudyChat) } }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        processShare(intent)
    }
    override fun onResume() {
        super.onResume()
        hasOverlay.value = Settings.canDrawOverlays(this)
        hasAccess.value = Build.VERSION.SDK_INT >= 30 && LumiScreenshotAccessibilityService.isEnabled(this)
    }
    private fun requestAccessibility() {
        if (Build.VERSION.SDK_INT >= 30 && LumiScreenshotAccessibilityService.isEnabled(this)) {
            Toast.makeText(this, "系统已授权无障碍截图；连接暂时不可用时无需重新开启", Toast.LENGTH_LONG).show()
            return
        }
        if (Build.VERSION.SDK_INT < 30) {
            Toast.makeText(this, "Android 11 以下自动使用系统截图授权", Toast.LENGTH_LONG).show()
            return
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("开启 Lumi 主动截图服务")
            .setMessage("Lumi 请求无障碍服务的截屏能力，仅在你主动点击悬浮球或截图按钮时执行截图。不会读取界面无障碍文字，不监控其他应用，也不会连续截屏。截图先保存在本机；开启视觉直传时，你主动截图的整屏图片将发送给所选视觉模型，可能包含其他页面信息。关闭后可使用 OCR 或手动框选模式。你可以随时在系统设置关闭此服务。是否前往系统设置授权？")
            .setNegativeButton("暂不开启", null)
            .setPositiveButton("同意并前往设置") { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }.show()
    }
    private fun openBackgroundSettings() {
        // OEMs differ: guide the user to this app's own settings, not a privileged toggle.
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)))
    }
    private fun requestOverlay() {
        val uri=Uri.parse("package:$packageName")
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,uri))
    }
    private fun startOrb() {
        if(!Settings.canDrawOverlays(this)) {requestOverlay();return}
        startService(Intent(this,OverlayService::class.java).setAction(OverlayService.ACTION_START))
        Toast.makeText(this,"悬浮球已启用，可返回作业 App",Toast.LENGTH_LONG).show()
    }
    private fun openStudyChat() {
        if (!Settings.canDrawOverlays(this)) { requestOverlay(); return }
        StudyEngine.startFreshChat()
        startService(Intent(this, OverlayService::class.java)
            .setAction(OverlayService.ACTION_SHOW_RESULT))
        // Let the user continue in the floating sheet above the previous application.
        moveTaskToBack(true)
    }
    private fun stopOrb() {
        startService(Intent(this,OverlayService::class.java).setAction(OverlayService.ACTION_STOP))
        Toast.makeText(this,"已关闭悬浮球",Toast.LENGTH_SHORT).show()
    }
    private fun confirmSharedImages(images: List<Uri>) {
        if (images.size !in 1..6 || images.any { it.scheme != "content" }) {
            Toast.makeText(this, "请一次分享 1 到 6 张图片", Toast.LENGTH_LONG).show()
            return
        }
        val model = CapturePreferences.selected()
        val target = VisionTarget.from(model)
        val ready = Settings.canDrawOverlays(this) && target != null
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("确认这次分享 · ${images.size} 张题图")
            .setMessage(if (ready)
                "将依次发送给 ${model?.title}（${target?.endpoint}）。每张最多一次请求，可能含隐私信息，或产生模型费用。不会自动发送其他图片。"
                else "请先开启悬浮窗并配置视觉模型。单张图片也可以先手动框选。")
            .setNegativeButton("取消", null)
        if (ready) dialog.setPositiveButton("发送并识题") { _, _ ->
            if (!Settings.canDrawOverlays(this) || target != VisionTarget.from(CapturePreferences.selected())) {
                Toast.makeText(this,"权限或模型已更改，请重新分享",Toast.LENGTH_SHORT).show()
                return@setPositiveButton
            }
            startService(Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_SHOW_RESULT))
            StudyEngine.solveShared(images, target)
            moveTaskToBack(true)
        }
        if (images.size == 1) dialog.setNeutralButton("先框选") { _, _ ->
            lifecycleScope.launch {
                try {
                    val path = withContext(Dispatchers.IO) { CaptureStorage.importImage(this@MainActivity, images.single()) }
                    startActivity(Intent(this@MainActivity,CropActivity::class.java)
                        .putExtra(CropActivity.EXTRA_PATH,path))
                } catch (_: Exception) { Toast.makeText(this@MainActivity,"图片导入失败",Toast.LENGTH_SHORT).show() }
            }
        }
        dialog.show()
    }

    private fun processShare(intent: Intent?) {
        if(intent==null) return
        when(intent.action) {
            Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE -> {
                if (intent.type?.startsWith("image/") == true) {
                    @Suppress("DEPRECATION")
                    val images = if (intent.action == Intent.ACTION_SEND_MULTIPLE)
                        intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                    else listOfNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
                    confirmSharedImages(images.distinct())
                } else if (intent.action == Intent.ACTION_SEND) {
                    intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf{it.isNotBlank()}?.let {
                        startActivity(Intent(this,PasteActivity::class.java).putExtra(PasteActivity.EXTRA_TEXT,it))
                    }
                }
            }
            Intent.ACTION_PROCESS_TEXT -> {
                intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.let {
                    startActivity(Intent(this,PasteActivity::class.java).putExtra(PasteActivity.EXTRA_TEXT,it))
                }
            }
        }
        intent.action=null // no duplicate processing after configuration changes
    }
}

@Composable
private fun AppHome(
    hasOverlay: Boolean, access: Boolean, onAsk: () -> Unit, onAskAccess: () -> Unit,
    onBackground: () -> Unit, onStart: () -> Unit, onStop: () -> Unit,
    onOpenChat: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    val ctx = LocalContext.current
    val names = listOf("控制台", "历史", "模型")
    LumiBackdrop(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val iconRes = if (ctx.packageName.endsWith(".beta")) R.drawable.ic_lumi_beta else R.drawable.ic_lumi_launcher
                Box(
                    Modifier.size(54.dp)
                        .shadow(12.dp, RoundedCornerShape(18.dp), ambientColor = Color(0x226857EA), spotColor = Color(0x226857EA))
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = .72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(painterResource(iconRes), "Lumi", Modifier.size(48.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Lumi", style = MaterialTheme.typography.headlineMedium, color = Ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("FLOATING STUDY", style = MaterialTheme.typography.labelSmall, color = SoftText)
                        Box(Modifier.size(3.dp).clip(CircleShape).background(Color(0xFF9A90C7)))
                        Text("PRISM UI", style = MaterialTheme.typography.labelSmall, color = Lavender)
                    }
                }
                LumiBadge(if (StudyEngine.ui.collectAsState().value.stage == WorkStage.IDLE) "READY" else "ACTIVE", accent = true)
            }
            GooeyTabs(names, tab, { tab = it })
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> HomeScreen(hasOverlay, access, onAsk, onAskAccess, onBackground, onStart, onStop, onOpenChat)
                    1 -> HistoryScreen(onHome = { tab = 0 })
                    else -> ModelsScreen()
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    hasOverlay: Boolean, access: Boolean, onAsk: () -> Unit,
    onAskAccess: () -> Unit, onBackground: () -> Unit,
    onStart: () -> Unit, onStop: () -> Unit, onOpenChat: () -> Unit
) {
    val ui by StudyEngine.ui.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlassCard(Modifier.fillMaxWidth(), accent = true, padding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        LumiBadge("LIVE OVERLAY", accent = true)
                        LumiBadge(if (hasOverlay) "权限就绪" else "待授权")
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("留在题目现场，\n让答案来到你面前。",
                        color = Ink, style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("截图直传 AI 看题，或使用 OCR / 手动框选；答案与解析悬浮显示。",
                        color = SoftText, style = MaterialTheme.typography.bodyMedium)
                }
                Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(96.dp)) {
                        drawCircle(Brush.radialGradient(listOf(Color(0x336F5BFF), Color.Transparent)), radius = size.minDimension / 2)
                    }
                    Box(Modifier.size(82.dp)) { FloatingOrb() }
                }
            }
            Spacer(Modifier.height(16.dp))
            PrimaryGradientButton(
                text = if (hasOverlay) "开启悬浮助手" else "先授予悬浮窗权限",
                icon = if (hasOverlay) Icons.Rounded.BubbleChart else Icons.Rounded.Security,
                onClick = if (hasOverlay) onStart else onAsk
            )
            if (hasOverlay) {
                OutlinedButton(onClick = onOpenChat, modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)) {
                    Icon(Icons.Rounded.Forum, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("打开学习问答 · 直接提问")
                }
                TextButton(onClick = onStop, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("关闭当前悬浮助手", color = SoftText)
                }
            }
        }

        VisionControls()
        SectionEyebrow("SYSTEM READINESS", Modifier.padding(start = 4.dp, top = 2.dp))
        GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(0.dp)) {
            PermissionRow(
                icon = Icons.Rounded.Layers,
                title = "悬浮显示",
                detail = if (hasOverlay) "已允许覆盖其他应用" else "用于显示悬浮球与答案卡片",
                ready = hasOverlay,
                action = if (hasOverlay) null else onAsk
            )
            HorizontalDivider(color = Hairline.copy(alpha = .72f), modifier = Modifier.padding(horizontal = 16.dp))
            PermissionRow(
                icon = Icons.Rounded.CropFree,
                title = "快速截图",
                detail = if (access) {
                    if (LumiScreenshotAccessibilityService.isReady()) "无障碍已授权并连接"
                    else "系统仍已授权，正在等待服务连接"
                } else "未开启无障碍；单击将使用系统截图授权",
                ready = access,
                action = if (access) null else onAskAccess
            )
            HorizontalDivider(color = Hairline.copy(alpha = .72f), modifier = Modifier.padding(horizontal = 16.dp))
            PermissionRow(
                icon = Icons.Rounded.BatterySaver,
                title = "后台稳定性",
                detail = "在系统应用信息中调整电池与后台策略",
                ready = true,
                neutral = true,
                action = onBackground
            )
        }

        SectionEyebrow("GESTURE LANGUAGE", Modifier.padding(start = 4.dp, top = 2.dp))
        GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GestureTile("单击", "截图", Icons.Rounded.CropFree, Modifier.weight(1f))
                GestureTile("双击", "最近聊天", Icons.Rounded.ContentPaste, Modifier.weight(1f))
                GestureTile("长按", "粘贴题目", Icons.Rounded.Dashboard, Modifier.weight(1f))
            }
            Spacer(Modifier.height(13.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SwipeDown, null, tint = Lavender, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("答案卡可 1:1 跟手停在任意高度；快速甩动才进入预览或完全展开。",
                    color = SoftText, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (ui.stage != WorkStage.IDLE) {
            GlassCard(Modifier.fillMaxWidth(), accent = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusMorph(ui.stage)
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("当前任务", color = SoftText, style = MaterialTheme.typography.labelSmall)
                        Text(workStageLabel(ui.stage), color = Ink, fontWeight = FontWeight.SemiBold)
                    }
                    ui.answer?.let { LumiBadge(it.provider) }
                }
                (ui.batchResults + listOfNotNull(ui.answer)).forEach {
                    Spacer(Modifier.height(12.dp))
                    CompactAnswer(it)
                }
                if (ui.error.isNotBlank()) Text(ui.error, color = Danger)
            }
        }

        UpdateCenter()

        Text("相册可一次分享 1–6 张题图给 Lumi，确认后逐张识题。直传整屏可能含隐私，切勿发送敏感画面。",
            color = SoftText, style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun UpdateCenter() {
    val context = LocalContext.current
    val state by AppUpdater.state.collectAsState()
    var repo by remember { mutableStateOf(UpdateRepository.get(context)) }
    var editRepo by remember { mutableStateOf(false) }
    val isBusy = state.phase in setOf(Phase.CHECKING, Phase.DOWNLOADING, Phase.VERIFYING)
    GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(15.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LumiIconTile({ Icon(Icons.Rounded.SystemUpdate, null, tint = Lavender) })
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("应用内更新", color = Ink, fontWeight = FontWeight.SemiBold)
                Text("当前 v" + (LocalContext.current.packageManager.getPackageInfo(LocalContext.current.packageName, 0).versionName ?: "未知") + " · GitHub Release", color = SoftText,
                    style = MaterialTheme.typography.labelSmall)
            }
            TextButton(enabled = !isBusy, onClick = { editRepo = true }) { Text("来源") }
        }
        Spacer(Modifier.height(8.dp))
        if (state.phase != Phase.IDLE) {
            Text(state.title, color = Ink, style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium)
            if (state.detail.isNotBlank()) {
                Text(state.detail, color = SoftText, style = MaterialTheme.typography.labelSmall)
            }
            if (state.phase == Phase.DOWNLOADING) {
                Spacer(Modifier.height(7.dp))
                LinearProgressIndicator(progress = { state.progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(8.dp)))
            }
            Spacer(Modifier.height(9.dp))
        }
        OutlinedButton(modifier = Modifier.fillMaxWidth(),
            enabled = !isBusy,
            onClick = {
                when (state.phase) {
                    Phase.AVAILABLE -> AppUpdater.download(context)
                    Phase.READY -> AppUpdater.install(context)
                    else -> AppUpdater.check(context)
                }
            }, shape = RoundedCornerShape(16.dp)) {
            Icon(if (state.phase == Phase.READY) Icons.Rounded.InstallMobile else Icons.Rounded.Update,
                contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(when (state.phase) {
                Phase.AVAILABLE -> "下载签名更新"
                Phase.READY -> "安装更新"
                Phase.CHECKING -> "正在检查…"
                Phase.VERIFYING -> "正在核验…"
                Phase.DOWNLOADING -> "正在下载 · ${state.progress}%"
                else -> "检查更新"
            })
        }
    }
    if (editRepo) {
        AlertDialog(onDismissRequest = { editRepo = false },
            title = { Text("GitHub 更新来源") },
            text = {
                Column {
                    Text("填入你发布签名 APK 的公开仓库，格式：用户/仓库。")
                    OutlinedTextField(value = repo, onValueChange = { repo = it },
                        label = { Text("仓库") }, singleLine = true)
                }
            },
            confirmButton = { TextButton(onClick = {
                if (UpdateRepository.set(context, repo)) {
                    AppUpdater.reset(); editRepo = false
                } else Toast.makeText(context, "仓库格式应为 用户/仓库", Toast.LENGTH_SHORT).show()
            }) { Text("保存") } },
            dismissButton = { TextButton(onClick = { editRepo = false }) { Text("取消") } })
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    detail: String,
    ready: Boolean,
    neutral: Boolean = false,
    action: (() -> Unit)?
) {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduce = reducedMotion()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (pressed) .985f else 1f,
        if (reduce) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = .78f, stiffness = 700f),
        label = "permission press"
    )
    Row(
        Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(enabled = action != null, interactionSource = source, indication = null) { action?.invoke() }
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LumiIconTile({ Icon(icon, null, tint = if (ready || neutral) Lavender else Warning, modifier = Modifier.size(20.dp)) })
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontWeight = FontWeight.SemiBold)
            Text(detail, color = SoftText, style = MaterialTheme.typography.bodySmall)
        }
        if (!neutral) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(if (ready) Success else Warning))
        } else Icon(Icons.Rounded.ChevronRight, null, tint = SoftText)
    }
}

@Composable
private fun GestureTile(
    title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xFFF6F5FB))
            .border(.7.dp, Color.White, RoundedCornerShape(20.dp)).padding(12.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Icon(icon, null, tint = Lavender, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, color = Ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, color = SoftText, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun PrimaryGradientButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduce = reducedMotion()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (pressed) .975f else 1f,
        if (reduce) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = .70f, stiffness = 760f),
        label = "primary press"
    )
    Box(
        Modifier.fillMaxWidth().height(52.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(12.dp, RoundedCornerShape(20.dp), ambientColor = Color(0x336857EA), spotColor = Color(0x336857EA))
            .clip(RoundedCornerShape(20.dp)).background(LumiAccentBrush)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun workStageLabel(stage: WorkStage): String = when (stage) {
    WorkStage.IDLE -> "准备就绪"
    WorkStage.RECOGNIZING -> "正在识别截图文字"
    WorkStage.THINKING -> "正在生成答案"
    WorkStage.DONE -> "答案已完成"
    WorkStage.FAILED -> "处理失败，可重试"
    WorkStage.CANCELLED -> "任务已取消"
}

@Composable
private fun HistoryScreen(onHome: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val items = remember(version) { StudyEngine.history.all() }
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 4.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                SectionEyebrow("MEMORY")
                Text("最近题目", style = MaterialTheme.typography.headlineMedium, color = Ink)
                Text("本机最多保留 100 条", color = SoftText, style = MaterialTheme.typography.bodySmall)
            }
            if (items.isNotEmpty()) TextButton(onClick = { confirm = true }) { Text("清空", color = Danger) }
        }
        Spacer(Modifier.height(12.dp))
        if (items.isEmpty()) {
            GlassCard(Modifier.fillMaxWidth(), accent = true) {
                LumiIconTile({ Icon(Icons.Rounded.History, null, tint = Lavender) })
                Spacer(Modifier.height(13.dp))
                Text("还没有解题记录", color = Ink, style = MaterialTheme.typography.titleLarge)
                Text("完成第一道题后，答案会自动留在这里。", color = SoftText)
            }
        } else {
            androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items.size, key = { idx -> items[idx].time }) { idx ->
                    val item = items[idx]
                    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val pressed by source.collectIsPressedAsState()
                    val reduce = reducedMotion()
                    val scale by androidx.compose.animation.core.animateFloatAsState(
                        if (pressed) .982f else 1f,
                        if (reduce) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = .78f, stiffness = 720f),
                        label = "history press"
                    )
                    GlassCard(
                        Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
                            .clickable(interactionSource = source, indication = null) { StudyEngine.showPast(item); onHome() },
                        padding = PaddingValues(15.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFECE8FF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text((idx + 1).toString().padStart(2, '0'), color = Lavender,
                                    style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text("答案 · ${item.answer}", maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    color = Ink, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(7.dp))
                                Text("原题 · ${item.question}", maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    color = Aqua, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(6.dp))
                                LumiBadge(item.provider)
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = SoftText, modifier = Modifier.size(19.dp))
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("删除全部历史记录？") },
        text = { Text("此操作不能撤销，但不会删除你的模型配置和 API Key。") },
        confirmButton = { TextButton(onClick = { StudyEngine.history.clear(); version++; confirm = false }) { Text("确认删除", color = Danger) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("取消") } }
    )
}

@Composable
private fun ModelsScreen() {
    val settings = StudyEngine.settings
    var models by remember { mutableStateOf(settings.models()) }
    var editing by remember { mutableStateOf<AiModel?>(null) }
    var creating by remember { mutableStateOf(false) }
    var vision by remember { mutableStateOf(settings.preferVision) }
    var cache by remember { mutableStateOf(settings.includeCache) }
    var showDelete by remember { mutableStateOf<AiModel?>(null) }
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.padding(horizontal = 3.dp, vertical = 4.dp)) {
            SectionEyebrow("MODEL DECK")
            Text("模型中心", style = MaterialTheme.typography.headlineMedium, color = Ink)
            Text("密钥使用 Android Keystore 加密保存在本机。", color = SoftText, style = MaterialTheme.typography.bodySmall)
        }
        models.forEach { m ->
            val selected = settings.selected == m.id
            val configured = settings.getKey(m.id).isNotBlank()
            val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val reduce = reducedMotion()
            val scale by androidx.compose.animation.core.animateFloatAsState(
                if (pressed) .983f else 1f,
                if (reduce) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = .78f, stiffness = 720f),
                label = "model press"
            )
            GlassCard(
                Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
                    .clickable(interactionSource = source, indication = null) {
                        StudyEngine.select(m.id); models = models.toList()
                    },
                accent = selected
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LumiIconTile({ Icon(if (m.acceptsImages) Icons.Rounded.Visibility else Icons.Rounded.SmartToy, null, tint = Lavender) })
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(m.title, color = Ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            if (selected) LumiBadge("ACTIVE", accent = true)
                        }
                        Text(m.modelId, color = SoftText, style = MaterialTheme.typography.bodySmall)
                        Text(if (configured) "API Key 已保存" else "需要配置 API Key",
                            color = if (configured) Success else Warning, style = MaterialTheme.typography.labelSmall)
                    }
                    RadioButton(selected, onClick = { StudyEngine.select(m.id); models = models.toList() })
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { editing = m }, modifier = Modifier.weight(1f)) { Text("编辑与密钥") }
                    if (m.id != "agnes" && m.id != "deepseek") {
                        TextButton(onClick = { showDelete = m }) { Text("删除", color = Danger) }
                    }
                }
            }
        }
        OutlinedButton(onClick = { creating = true }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(18.dp)) {
            Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(8.dp)); Text("添加 OpenAI 兼容模型")
        }
        GlassCard(Modifier.fillMaxWidth()) {
            SectionEyebrow("BEHAVIOR")
            Spacer(Modifier.height(10.dp))
            SettingToggle("旧版框选附带原图", "手动框选后可同时发送裁剪图；视觉直传开关在悬浮工具台。", vision) {
                vision = it; settings.preferVision = it
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Hairline)
            SettingToggle("使用本地题目缓存", "同题同模型优先读取之前答案，减少请求。", cache) {
                cache = it; settings.includeCache = it
            }
        }
        Text("网络失败不会自动切换其他付费模型，避免意外消费。",
            color = SoftText, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(26.dp))
    }
    if (creating || editing != null) ModelEditor(
        editing,
        onClose = { editing = null; creating = false },
        onSave = { model, key ->
            models = if (editing == null) models + model else models.map { if (it.id == model.id) model else it }
            StudyEngine.revokeFrame()
            settings.saveModels(models)
            if (key != null) settings.setKey(model.id, key)
            if (!models.any { it.id == settings.selected }) StudyEngine.select(model.id)
            editing = null; creating = false
            Toast.makeText(ctx, "模型配置已保存", Toast.LENGTH_SHORT).show()
        }
    )
    showDelete?.let { model ->
        AlertDialog(
            onDismissRequest = { showDelete = null },
            title = { Text("删除 ${model.title}？") },
            text = { Text("该模型和本机保存的密钥会一起删除。") },
            confirmButton = { TextButton(onClick = {
                models = models.filterNot { it.id == model.id }; settings.saveModels(models)
                settings.setKey(model.id, "")
                if (settings.selected == model.id && models.isNotEmpty()) StudyEngine.select(models.first().id)
                showDelete = null
            }) { Text("删除", color = Danger) } },
            dismissButton = { TextButton(onClick = { showDelete = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun SettingToggle(title: String, detail: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontWeight = FontWeight.SemiBold)
            Text(detail, color = SoftText, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun ModelEditor(existing: AiModel?, onClose: () -> Unit, onSave: (AiModel, String?) -> Unit) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var url by remember(existing) { mutableStateOf(existing?.baseUrl ?: "https://") }
    var modelId by remember(existing) { mutableStateOf(existing?.modelId ?: "") }
    var key by remember(existing) { mutableStateOf("") }
    var vision by remember(existing) { mutableStateOf(existing?.vision ?: false) }
    var maxTokens by remember(existing) { mutableStateOf((existing?.maxTokens ?: 1100).toString()) }
    var removeKey by remember(existing) { mutableStateOf(false) }
    val valid = title.isNotBlank() && modelId.isNotBlank() && ApiUrl.endpoint(url) != null &&
        (maxTokens.toIntOrNull() ?: 0) in 128..8192
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (existing == null) "添加自定义模型" else "编辑 ${existing.title}") },
        text = {
            Column(
                Modifier.heightIn(max = 510.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text("OpenAI Chat Completions compatible", color = SoftText, style = MaterialTheme.typography.labelSmall)
                OutlinedTextField(title, { title = it }, label = { Text("显示名称") }, singleLine = true, shape = RoundedCornerShape(17.dp))
                OutlinedTextField(url, { url = it }, label = { Text("API Base URL · HTTPS") }, singleLine = true, shape = RoundedCornerShape(17.dp))
                OutlinedTextField(modelId, { modelId = it }, label = { Text("模型 ID") }, singleLine = true, shape = RoundedCornerShape(17.dp))
                OutlinedTextField(
                    key, { key = it; removeKey = false }, label = { Text("API Key（不填保留旧值）") },
                    visualTransformation = PasswordVisualTransformation(), singleLine = true, shape = RoundedCornerShape(17.dp)
                )
                if (existing != null) TextButton(onClick = { removeKey = true; key = "" }) {
                    Text(if (removeKey) "保存时会清除密钥" else "清除已保存密钥", color = if (removeKey) Danger else SoftText)
                }
                OutlinedTextField(
                    maxTokens, { maxTokens = it }, label = { Text("最大输出 Token") },
                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    singleLine = true, shape = RoundedCornerShape(17.dp)
                )
                SettingToggle("支持内联 Base64 图片", "只有提供商与模型均支持时才开启。", vision) { vision = it }
                if (ApiUrl.endpoint(url) == null) Text("API 地址必须是合法 HTTPS 地址", color = Danger)
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onSave(
                    AiModel(existing?.id ?: UUID.randomUUID().toString(), title.trim(), url.trim(), modelId.trim(), vision, maxTokens.toInt()),
                    if (removeKey) "" else key.takeIf { it.isNotBlank() }
                )
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("取消") } }
    )
}
