package com.lumi.floatstudy.overlay

import android.animation.ValueAnimator
import android.app.Service
import android.content.*
import android.graphics.PixelFormat
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.*
import android.provider.Settings
import android.view.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.lumi.floatstudy.capture.CapturePermissionActivity
import com.lumi.floatstudy.capture.CaptureStorage
import com.lumi.floatstudy.capture.LumiScreenshotAccessibilityService
import com.lumi.floatstudy.capture.CaptureRouting
import com.lumi.floatstudy.capture.CapturePreferences
import com.lumi.floatstudy.capture.CaptureRoute
import android.widget.Toast
import com.lumi.floatstudy.core.StudyEngine
import com.lumi.floatstudy.ui.FloatingOrb
import com.lumi.floatstudy.ui.LumiTheme
import com.lumi.floatstudy.ui.Lavender
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumi.floatstudy.ui.MainActivity
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

class OverlayService : Service(), LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    companion object {
        const val ACTION_START = "lumi.overlay.START"
        const val ACTION_HIDE = "lumi.overlay.HIDE"
        const val ACTION_RESTORE = "lumi.overlay.RESTORE"
        const val ACTION_SHOW_RESULT = "lumi.overlay.RESULT"
        const val ACTION_STOP = "lumi.overlay.STOP"
        const val ACTION_SHOW_CROP = "lumi.overlay.CROP"
        const val EXTRA_CROP_PATH = "cropFile"
    }
    private val life = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = life
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
    override val viewModelStore = ViewModelStore()
    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var bubble: View? = null
    private var panel: ComposeView? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var peek: ComposeView? = null
    private var peekMode by mutableStateOf(PanelMode.NONE)
    private var peekDraft by mutableStateOf("")
    private var resumeFromPeekSignal by mutableIntStateOf(0)
    // Invalidates stale handoff callbacks if the user taps repeatedly mid-motion.
    private var handoffSerial = 0
    private var hidePanelTask: Runnable? = null
    private var cropView: ComposeView? = null
    private var cropBitmap: Bitmap? = null
    private var dockMotion: ValueAnimator? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var deleteZone: ComposeView? = null
    private var deleteArmed by mutableStateOf(false)
    private var deleteGestureActive = false
    private var panelMode by mutableStateOf(PanelMode.NONE)
    private var orbPressed by mutableStateOf(false)
    private var orbRippleSerial by mutableIntStateOf(0)
    // One user tap initiates at most one screenshot session, even if service callbacks arrive late.
    private var captureSerial = 0
    private var permit: com.lumi.floatstudy.capture.VisionPermit? = null
    private fun snapshotConsent() {
        permit = com.lumi.floatstudy.capture.VisionPermit(CapturePreferences.allowed(this),
            android.os.SystemClock.elapsedRealtime())
    }
    private fun trace(event: String) {
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0)
            android.util.Log.i("LumiCapture", event)
    }
    private var captureInFlight = false
    private var projectionPending = false
    private val bubbleSize get() = dp(54)
    private fun dp(i: Int) = (i * resources.displayMetrics.density).roundToInt()
    private fun attachOwners(v: View) {
        v.setViewTreeLifecycleOwner(this)
        v.setViewTreeSavedStateRegistryOwner(this)
        v.setViewTreeViewModelStoreOwner(this)
    }
    override fun onCreate() {
        super.onCreate()
        saved.performAttach(); saved.performRestore(null)
        life.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        life.handleLifecycleEvent(Lifecycle.Event.ON_START)
        life.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }
    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        when(intent?.action) {
            ACTION_HIDE -> hideAll()
            ACTION_RESTORE -> {
                permit = null
                projectionPending = false
                captureInFlight = false
                ensureBubble(); hidePanel()
            }
            ACTION_SHOW_RESULT -> { ensureBubble(); showPanel(PanelMode.RESULT) }
            ACTION_SHOW_CROP -> {
                if (!projectionPending) {
                    intent.getStringExtra(EXTRA_CROP_PATH)?.let { CaptureStorage.discard(this, it) }
                    return START_NOT_STICKY
                }
                projectionPending = false
                captureInFlight = false
                val path = intent.getStringExtra(EXTRA_CROP_PATH)
                if (path.isNullOrBlank()) { ensureBubble() }
                else {
                    val serial = captureSerial
                    handler.postDelayed({
                        if (serial == captureSerial) handleCapturedScreen(path)
                        else CaptureStorage.discard(this, path)
                    }, 220)
                }
            }
            ACTION_STOP -> { ++captureSerial; permit = null; StudyEngine.revokeFrame(); hideAll(); stopSelf() }
            else -> ensureBubble()
        }
        return START_STICKY
    }
    private fun ensureBubble() {
        if (bubble != null) return
        val size = bubbleSize
        val pref = getSharedPreferences("bubble_position", MODE_PRIVATE)
        val display = resources.displayMetrics
        val lp = WindowManager.LayoutParams(size,size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = pref.getInt("x", display.widthPixels - size - dp(12))
                .coerceIn(0,(display.widthPixels-size).coerceAtLeast(0))
            y = pref.getInt("y", (display.heightPixels*0.4f).toInt())
                .coerceIn(dp(42),(display.heightPixels-size-dp(40)).coerceAtLeast(dp(42)))
        }
        bubbleParams=lp
        // ComposeView is a ViewGroup: its Compose child can consume the stream
        // before a View.OnTouchListener attached to the group receives ACTION_DOWN.
        // Intercept on the orb's own 54dp surface only, keeping one owner through UP.
        val view = object : android.widget.FrameLayout(this) {
            override fun onInterceptTouchEvent(event: MotionEvent): Boolean = true
        }
        attachOwners(view) // WindowRecomposer resolves lifecycle owners from the window root.
        view.addView(ComposeView(this).apply {
            attachOwners(this)
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            setContent { FloatingOrb(orbPressed, orbRippleSerial) }
        })
        installOrbGestures(view)
        try { wm.addView(view,lp); bubble=view }
        catch (_: Exception) { bubble=null }
    }
    private fun installOrbGestures(view: View) {
        val prefs = getSharedPreferences("bubble_position", MODE_PRIVATE)
        var startX=0f;var startY=0f;var lastX=0f;var lastY=0f
        var moving=false;var held=false; var lastTap=0L
        var singleTask: Runnable?=null;var holdTask: Runnable?=null
        val threshold=dp(9)
        view.setOnTouchListener { _, event ->
            val lp=bubbleParams ?: return@setOnTouchListener false
            when(event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    trace("orb.down")
                    dockMotion?.cancel()
                    startX=event.rawX;startY=event.rawY;lastX=startX;lastY=startY
                    moving=false; held=false
                    deleteGestureActive = false
                    deleteArmed = false
                    hideDeleteZone()
                    orbPressed = true
                    // Arm the drag-to-dismiss gesture BEFORE opening the tool panel.
                    // Previously opening the menu during ACTION_DOWN stole the active gesture
                    // and the red drop target could never be reached reliably.
                    holdTask=Runnable {
                        if (!moving && bubble === view) {
                            orbPressed = false
                            held = true
                            orbRippleSerial++
                            singleTask?.let(handler::removeCallbacks)
                            // Do NOT show any delete affordance just for a long press.
                            // It appears only while the finger is physically inside the bottom target.
                            deleteGestureActive = true
                            // The long press itself has a subtle tactile acknowledgement.
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        }
                    }
                    handler.postDelayed(holdTask!!,470)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(event.rawX-startX)>threshold || abs(event.rawY-startY)>threshold) {
                        orbPressed = false
                        moving=true;holdTask?.let(handler::removeCallbacks)
                        singleTask?.let(handler::removeCallbacks)
                    }
                    if (moving) {
                        if (held) {
                            // The target has been visible since the hold threshold. Only
                            // arm the destructive release if the finger actually moved.
                            val active = OrbDismissGesture.inDropZone(
                                event.rawY, resources.displayMetrics.heightPixels,
                                resources.displayMetrics.density)
                            // Lazy-create the non-touchable red target only on entering
                            // the bottom region; hide it immediately on exit.
                            if (active && deleteGestureActive) {
                                ensureDeleteZone()
                                val canShow = deleteZone != null
                                if (canShow) {
                                    deleteZone?.visibility = View.VISIBLE
                                    if (!deleteArmed) pulseDeleteHaptic()
                                }
                                deleteArmed = canShow
                            } else {
                                hideDeleteZone()
                                deleteArmed = false
                            }
                        }
                        val metrics=resources.displayMetrics
                        lp.x=(lp.x+(event.rawX-lastX).roundToInt()).coerceIn(0,(metrics.widthPixels-bubbleSize).coerceAtLeast(0))
                        lp.y=(lp.y+(event.rawY-lastY).roundToInt()).coerceIn(dp(35),(metrics.heightPixels-bubbleSize-dp(50)).coerceAtLeast(dp(35)))
                        wm.updateViewLayout(view,lp)
                    }
                    lastX=event.rawX;lastY=event.rawY
                    true
                }
                MotionEvent.ACTION_UP -> {
                    trace("orb.up moving=$moving held=$held")
                    orbPressed = false
                    holdTask?.let(handler::removeCallbacks)
                    if (OrbDismissGesture.shouldDismiss(held, moving, deleteArmed)) {
                        hideDeleteZone()
                        deleteArmed = false
                        deleteGestureActive = false
                        hideAll()
                        Toast.makeText(this, "悬浮球已关闭，可在 Lumi 中重新开启", Toast.LENGTH_SHORT).show()
                        stopSelf()
                    } else if (moving) {
                        hideDeleteZone()
                        deleteArmed = false
                        deleteGestureActive = false
                        val maxX=(resources.displayMetrics.widthPixels-bubbleSize-dp(10)).coerceAtLeast(0)
                        val target=if(lp.x < maxX/2) dp(10) else maxX
                        dockMotion = ValueAnimator.ofInt(lp.x,target).apply {
                            duration=240
                            addUpdateListener { anim ->
                                if(bubble===view) { lp.x=anim.animatedValue as Int;wm.updateViewLayout(view,lp) }
                            }
                            start()
                        }
                        prefs.edit().putInt("x",target).putInt("y",lp.y).apply()
                    } else if (held) {
                        // Long press opens the paste editor on RELEASE (not ACTION_DOWN),
                        // keeping the drag-to-dismiss gesture uninterrupted.
                        hideDeleteZone()
                        deleteArmed = false
                        deleteGestureActive = false
                        showPanel(PanelMode.PASTE)
                    } else {
                        orbRippleSerial++
                        val now=android.os.SystemClock.uptimeMillis()
                        if(now-lastTap < 310) {
                            singleTask?.let(handler::removeCallbacks)
                            singleTask=null;lastTap=0
                            showPanel(PanelMode.RESULT)
                        } else {
                            lastTap=now
                            singleTask=Runnable { startCapture() }
                            handler.postDelayed(singleTask!!,315)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    orbPressed = false
                    deleteGestureActive = false
                    deleteArmed = false
                    hideDeleteZone()
                    holdTask?.let(handler::removeCallbacks); singleTask?.let(handler::removeCallbacks)
                    true
                }
                else -> false
            }
        }
    }
    /** Long-hold drag-to-dismiss affordance. A visual-only overlay never steals touches. */
    private fun ensureDeleteZone() {
        if (deleteZone != null) return
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, dp(126),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            windowAnimations = 0
        }
        val v = ComposeView(this).apply {
            attachOwners(this)
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            setContent {
                LumiTheme {
                    val highlight by animateColorAsState(
                        Color(0xFFE34865),
                        animationSpec = tween(180), label = "delete-zone-highlight")
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                        listOf(Color.Transparent, highlight.copy(alpha = .92f))))
                        .padding(horizontal = 32.dp, vertical = 18.dp),
                        contentAlignment = Alignment.BottomCenter) {
                        Row(Modifier.fillMaxWidth().height(55.dp)
                            .clip(RoundedCornerShape(25.dp))
                            .background(highlight.copy(alpha = .96f)),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Rounded.Close, null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp))
                            Spacer(Modifier.width(9.dp))
                            Text("松手关闭悬浮球",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        v.visibility = View.GONE
        runCatching { wm.addView(v, lp); deleteZone = v }
    }

    private fun hideDeleteZone() {
        deleteZone?.visibility = View.GONE
    }

    private fun pulseDeleteHaptic() {
        // Perform haptic feedback through the active overlay view as well as
        // Vibrator. Some OEMs restrict direct vibration from overlay services.
        bubble?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(35L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(VIBRATOR_SERVICE) as Vibrator
                v.vibrate(VibrationEffect.createOneShot(35L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    /** A single tap chooses the best available, user-authorized screenshot path.
     * No tool menu detour, persistent MediaProjection token, or automatic accessibility grant.
     * An enabled-but-not-yet-connected accessibility service gets one short bind grace period. */
    private fun startCapture() {
        if (captureInFlight || projectionPending) return
        captureInFlight = true
        snapshotConsent()
        val request = ++captureSerial
        val route = CaptureRouting.choose(
            androidApi = Build.VERSION.SDK_INT,
            enabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                LumiScreenshotAccessibilityService.isEnabled(this) else false,
            connected = LumiScreenshotAccessibilityService.isReady())
        trace("route=$route")
        when (route) {
            CaptureRoute.ACCESSIBILITY -> captureAccessibility(request)
            CaptureRoute.WAIT_FOR_SERVICE -> handler.postDelayed({
                if (request != captureSerial || !captureInFlight) return@postDelayed
                if (LumiScreenshotAccessibilityService.isReady()) captureAccessibility(request)
                else captureUnavailable(request, "无障碍已授权，但服务尚未连接。请稍等片刻再试；不必重新授权。")
            }, 1200)
            CaptureRoute.MEDIA_PROJECTION -> fallbackToSystemCapture(request)
        }
    }

    private fun captureAccessibility(request: Int, retried: Boolean = false) {
        if (request != captureSerial || !captureInFlight) return
        hidePanelTask?.let(handler::removeCallbacks); hidePanelTask = null
        handoffSerial++
        peek?.visibility = View.INVISIBLE
        peekMode = PanelMode.NONE
        panelMode = PanelMode.NONE
        panel?.visibility = View.GONE
        bubble?.visibility = View.INVISIBLE
        // The previous application must become visible to the screen compositor first.
        handler.postDelayed({
            if (request != captureSerial || !captureInFlight) return@postDelayed
            // Some OEM implementations never invoke the accessibility callback.
            // Automatically continue through the same tap's fallback after a timeout.
            val timeout = Runnable {
                captureUnavailable(request, "无障碍截图响应超时。请稍后重试，或在工具台选择系统授权截图。")
            }
            handler.postDelayed(timeout, 4000)
            trace("accessibility.request retry=$retried")
            LumiScreenshotAccessibilityService.capture(
                onSuccess = { path ->
                    trace("accessibility.frame received owned=${CaptureStorage.owned(this,path)}")
                    handler.removeCallbacks(timeout)
                    if (request == captureSerial && captureInFlight) {
                        captureInFlight = false
                        handleCapturedScreen(path)
                    } else runCatching { java.io.File(path).delete() }
                },
                onFailure = { message ->
                    trace("accessibility.failure")
                    handler.removeCallbacks(timeout)
                    if (request == captureSerial && captureInFlight) {
                        // Rate-limit errors are temporary; retry once before prompting.
                        if (!retried && message.startsWith("操作过快")) {
                            handler.postDelayed({ captureAccessibility(request, retried = true) }, 650)
                        } else captureUnavailable(request, message)
                    }
                })
        }, 230)
    }

    /** Capture once. A foreground tap, matching opt-in and fresh frame are all required.
     * Otherwise preserve the original v0.5.7 auto-OCR / manual-crop paths. */
    private fun handleCapturedScreen(path: String) {
        ensureBubble()
        bubble?.visibility = View.VISIBLE
        val selected = StudyEngine.settings.models().firstOrNull {
            it.id == StudyEngine.settings.selected
        }
        val intent = permit
        permit = null
        if (!com.lumi.floatstudy.capture.CaptureStorage.owned(this, path)) {
            Toast.makeText(this, "截图已过期，请重新截图", Toast.LENGTH_SHORT).show()
            return
        }
        val allowed = CapturePreferences.allowed(this, selected)
        val direct = intent?.consume(allowed, android.os.SystemClock.elapsedRealtime()) == true
        trace("capture.route direct=$direct consent=${allowed != null}")
        if (!direct && (allowed != null || intent?.target != null)) {
            showCrop(path) // Never silently change the selected destination after the tap.
            return
        }
        when (com.lumi.floatstudy.capture.ScreenshotDecision.choose(
            modelSupportsImages = selected?.acceptsImages == true,
            directVision = direct,
            automaticOcr = CapturePreferences.isAutomatic(this))) {
            com.lumi.floatstudy.capture.ScreenshotAction.DIRECT_IMAGE -> {
                StudyEngine.solveImage(path, requireNotNull(allowed))
                showPanel(PanelMode.RESULT)
            }
            com.lumi.floatstudy.capture.ScreenshotAction.AUTO_OCR -> {
                StudyEngine.recognizeAndSolve(path, autoScreen = true)
                showPanel(PanelMode.RESULT)
            }
            com.lumi.floatstudy.capture.ScreenshotAction.MANUAL_CROP -> showCrop(path)
        }
    }

    private fun captureUnavailable(request: Int, message: String) {
        if (request != captureSerial || !captureInFlight) return
        ++captureSerial
        captureInFlight = false
        projectionPending = false
        ensureBubble()
        bubble?.visibility = View.VISIBLE
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun fallbackToSystemCapture(request: Int) {
        if (request != captureSerial || !captureInFlight) return
        // This is the same tap's fallback. The mandatory Android system consent
        // replaces our overlay; on confirmation ACTION_SHOW_CROP opens the crop layer.
        startLegacyCapture()
    }

    private fun startLegacyCapture() {
        if (projectionPending) return
        if (!captureInFlight) snapshotConsent()
        ++captureSerial // invalidates late accessibility results
        captureInFlight = false
        projectionPending = true
        hideAll()
        try {
            startActivity(Intent(this, CapturePermissionActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or Intent.FLAG_ACTIVITY_NO_ANIMATION))
        } catch (e: Exception) {
            projectionPending = false
            ensureBubble()
            bubble?.visibility = View.VISIBLE
            Toast.makeText(this, "系统截图授权无法打开，请稍后重试", Toast.LENGTH_LONG).show()
        }
    }

    private fun showCrop(path: String) {
        val bitmap = BitmapFactory.decodeFile(path)
        java.io.File(path).delete()
        if (bitmap == null) { ensureBubble(); bubble?.visibility = View.VISIBLE; return }
        closeCrop()
        cropBitmap = bitmap
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            windowAnimations = 0
        }
        val view = ComposeView(this).apply {
            attachOwners(this)
            setContent {
                OverlayCrop(bitmap, onCancel = {
                    closeCrop(); ensureBubble(); bubble?.visibility = View.VISIBLE
                }, onCrop = { x0, y0, x1, y1 ->
                    try {
                        val cropped = Bitmap.createBitmap(bitmap, x0, y0, x1-x0, y1-y0)
                        val croppedPath = try { CaptureStorage.save(this@OverlayService, cropped) }
                            finally { if (cropped !== bitmap) cropped.recycle() }
                        closeCrop()
                        ensureBubble(); bubble?.visibility = View.VISIBLE
                        StudyEngine.recognizeAndSolve(croppedPath)
                        showPanel(PanelMode.RESULT)
                    } catch (_: Exception) {
                        closeCrop(); ensureBubble(); bubble?.visibility = View.VISIBLE; showPanel(PanelMode.RESULT)
                    }
                })
            }
        }
        try { wm.addView(view, lp); cropView = view }
        catch (_: Exception) { bitmap.recycle(); cropBitmap = null; ensureBubble(); bubble?.visibility = View.VISIBLE }
    }

    private fun closeCrop() {
        cropView?.let { runCatching { wm.removeViewImmediate(it) } }
        cropView = null
        val oldBitmap = cropBitmap
        cropBitmap = null
        // Compose disposal completes after window detachment; do not recycle in its draw callback.
        if (oldBitmap != null) handler.postDelayed({ if (!oldBitmap.isRecycled) oldBitmap.recycle() }, 350)
    }

    /** The Compose root always fills this window's CURRENT measured height.
     * During gesture/motion, allocate maximum space once. At rest, resize once
     * to return the uncovered upper area to the underlying study application. */
    private fun setWindowHeight(heightDp: Float) {
        val lp = panelParams ?: return
        val view = panel ?: return
        if (panelMode == PanelMode.NONE || view.visibility != View.VISIBLE) return
        val px = SheetViewportGeometry.viewportPx(heightDp,
            resources.displayMetrics.density, resources.displayMetrics.heightPixels)
        if (lp.height != px) {
            lp.height = px
            runCatching { wm.updateViewLayout(view, lp) }
        }
    }

    private fun ensurePeek() {
        if (peek != null) return
        val dm = resources.displayMetrics
        val lp = WindowManager.LayoutParams(dm.widthPixels,
            SheetViewportGeometry.viewportPx(SheetViewportGeometry.MIN_PREVIEW_DP + 12f,
                dm.density, dm.heightPixels),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            windowAnimations = 0
        }
        val v = ComposeView(this).apply {
            attachOwners(this)
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            setContent { OverlayPeek(peekMode, peekDraft) {
                if (peekMode != PanelMode.NONE) showPanel(peekMode)
            } }
        }
        v.visibility = View.INVISIBLE
        try { wm.addView(v, lp); peek = v }
        catch (_: Exception) { peek = null }
    }

    /** Render the miniature card ABOVE the identical last frame of the main
     * card. Hide the main WindowManager surface only after the preview has
     * had time to draw. No resizing takes place at the collapsed endpoint. */
    private fun finishSheetMotion(heightDp: Float, draft: String) {
        if (SheetHandoff.resizeAtRest(heightDp)) {
            setWindowHeight(heightDp) // Only one at-rest update for freely chosen intermediate stops.
            return
        }
        val originalMode = panelMode
        if (originalMode == PanelMode.NONE) return
        val serial = ++handoffSerial
        peekDraft = draft
        peekMode = originalMode
        ensurePeek()
        if (peek == null) {
            // If Android refuses the extra overlay, keep the original preview
            // usable rather than dropping it. The fallback may relayout once.
            setWindowHeight(heightDp)
            return
        }
        peek?.visibility = View.VISIBLE
        val peekView = peek ?: return
        // Frame barrier: let the small Surface draw before hiding the big one.
        // Timer-based delays can run before the first draw on a busy device.
        peekView.postOnAnimation {
            peekView.postOnAnimation {
                if (serial == handoffSerial && panelMode == originalMode &&
                    peekMode == originalMode && peek?.visibility == View.VISIBLE) {
                    val current = panel
                    current?.visibility = View.GONE
                    panelMode = PanelMode.NONE
                    // Touch/IME focus changes are deferred until after hiding.
                    panelParams?.let { lp ->
                        if (lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE == 0) {
                            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            current?.let { runCatching { wm.updateViewLayout(it, lp) } }
                        }
                    }
                }
            }
        }
    }

    /** No add/remove cycle on X. A pooled view is hidden after Compose exit animation. */
    private fun openMainApp() {
        hidePanel()
        try {
            startActivity(Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP))
        } catch (_: Exception) {
            Toast.makeText(this, "无法打开 Lumi，请从桌面图标启动", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showPanel(mode: PanelMode) {
        hidePanelTask?.let(handler::removeCallbacks); hidePanelTask = null
        handoffSerial++
        ensureBubble()
        if (panel == null) {
            val dm = resources.displayMetrics
            val initialHeightDp = SheetViewportGeometry.maxHeightDp(
                resources.configuration.screenHeightDp.toFloat())
            val lp = WindowManager.LayoutParams(dm.widthPixels,
                SheetViewportGeometry.viewportPx(initialHeightDp, dm.density,
                    dm.heightPixels),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = 0
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                windowAnimations = 0
            }
            panelParams = lp
            val view = ComposeView(this).apply {
                attachOwners(this)
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                setContent {
                    OverlayPanel(panelMode,
                        onClose = { hidePanel() }, onCapture = { startCapture() },
                        onLegacyCapture = { startLegacyCapture() },
                        onPaste = { showPanel(PanelMode.PASTE) },
                        onSettings = { showPanel(PanelMode.SETTINGS) },
                        onResult = { showPanel(PanelMode.RESULT) },
                        onTools = { showPanel(PanelMode.MENU) },
                        onOpenApp = { openMainApp() },
                        onSheetPrepare = { maxDp -> setWindowHeight(maxDp) },
                        onSheetRest = { stopDp, draft -> finishSheetMotion(stopDp, draft) },
                        suspendAutoExpand = peekMode != PanelMode.NONE,
                        resumeFromPreviewSignal = resumeFromPeekSignal)
                }
            }
            try {
                wm.addView(view, lp)
                panel = view
                ensurePeek()  // Pre-mount the small Surface: no first-collapse allocation stutter.
            }
            catch (_: Exception) { panel = null; panelParams = null; panelMode = PanelMode.NONE; return }
        }
        // The result sheet now hosts an editable, permanently anchored chat composer.
        val needsKeyboard = mode == PanelMode.PASTE || mode == PanelMode.SETTINGS ||
            mode == PanelMode.RESULT
        panelParams?.let { lp ->
            val desired = if (needsKeyboard) lp.flags and
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
                else lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            if (lp.flags != desired) {
                lp.flags = desired
                panel?.let { runCatching { wm.updateViewLayout(it, lp) } }
            }
        }
        // Initialize the pooled surface at the full working height BEFORE
        // making it visible. WRAP_CONTENT against a max-height Compose root
        // caused a zero/short first frame and the old bright seam.
        if (panel?.visibility != View.VISIBLE) {
            panelParams?.let { lp ->
                val fullDp = SheetViewportGeometry.maxHeightDp(
                    resources.configuration.screenHeightDp.toFloat())
                val fullPx = SheetViewportGeometry.viewportPx(fullDp,
                    resources.displayMetrics.density, resources.displayMetrics.heightPixels)
                if (lp.height != fullPx) {
                    lp.height = fullPx
                    panel?.let { runCatching { wm.updateViewLayout(it, lp) } }
                }
            }
        }
        val returningFromPeek = peekMode != PanelMode.NONE && peek?.visibility == View.VISIBLE
        panel?.visibility = View.VISIBLE
        if (needsKeyboard) { panel?.isFocusableInTouchMode = true; panel?.requestFocus() }
        panelMode = mode
        if (returningFromPeek) {
            val serial = handoffSerial
            val fullView = panel ?: return
            // First draw the previously hidden main Surface at preview height.
            // Only then swap the identical preview out and animate upwards.
            fullView.postOnAnimation {
                fullView.postOnAnimation {
                    if (serial == handoffSerial && panelMode == mode &&
                        panel?.visibility == View.VISIBLE) {
                        peek?.visibility = View.INVISIBLE
                        peekMode = PanelMode.NONE
                        resumeFromPeekSignal++
                    }
                }
            }
        }
    }

    private fun hidePanel() {
        if (panelMode == PanelMode.NONE && peekMode == PanelMode.NONE) return
        hidePanelTask?.let(handler::removeCallbacks)
        hidePanelTask = null
        handoffSerial++
        peek?.visibility = View.INVISIBLE
        peekMode = PanelMode.NONE
        // Do not animate opacity on a transparent WindowManager surface.
        // Hide the pooled window first; change focus flags only once it is GONE.
        // Closing no longer exposes partially transparent content over the host.
        panelMode = PanelMode.NONE
        val current = panel
        current?.visibility = View.GONE
        panelParams?.let { lp ->
            if (lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE == 0) {
                lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                current?.let { runCatching { wm.updateViewLayout(it, lp) } }
            }
        }
    }

    private fun hideAll() {
        dockMotion?.cancel(); dockMotion = null
        deleteZone?.let { runCatching { wm.removeViewImmediate(it) } }; deleteZone = null
        deleteArmed = false
        deleteGestureActive = false
        hidePanelTask?.let(handler::removeCallbacks); hidePanelTask = null
        handoffSerial++
        peek?.let { runCatching { wm.removeViewImmediate(it) } }; peek = null
        peekMode = PanelMode.NONE
        panelMode = PanelMode.NONE
        panel?.let { runCatching { wm.removeViewImmediate(it) } }; panel = null; panelParams = null
        bubble?.let { runCatching { wm.removeViewImmediate(it) } }; bubble = null
        closeCrop()
    }
    override fun onDestroy() {
        ++captureSerial
        captureInFlight = false
        projectionPending = false
        handler.removeCallbacksAndMessages(null)
        hideAll();life.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        life.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        life.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
        super.onDestroy()
    }
}

enum class PanelMode { NONE, MENU, PASTE, SETTINGS, RESULT }
