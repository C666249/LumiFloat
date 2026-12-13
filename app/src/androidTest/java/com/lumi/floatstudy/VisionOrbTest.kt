package com.lumi.floatstudy

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.content.Intent
import android.content.ComponentName
import android.os.ParcelFileDescriptor
import android.graphics.*
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.*
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lumi.floatstudy.capture.*
import com.lumi.floatstudy.core.*
import com.lumi.floatstudy.overlay.OverlayService
import com.lumi.floatstudy.ui.MainActivity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.*
import org.junit.*
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * Fresh QA emulator only. The floating window, touch, screenshot service, JPEG, OkHttp request,
 * parser, app state, history and rendering are real; the HTTPS *response* is deliberately local.
 * Never install this test into a user's session or pass a real account key to instrumentation.
 */
@RunWith(AndroidJUnit4::class)
class VisionOrbTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val ctx = ins.targetContext
    private val auto by lazy { ins.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES) }
    private fun waitFor(label: String, pred: () -> Boolean) {
        val until = SystemClock.elapsedRealtime() + 15000
        while (!pred()) {
            check(SystemClock.elapsedRealtime() < until) {
                screenshot("failure")
                val dump = qaShell("dumpsys accessibility")
                File(ctx.filesDir, "qa-accessibility.txt").writeText(dump)
                android.util.Log.w("LumiVisionQA", "Windows: ${nodes().map { it.first }.take(16)}")
                "Timeout: $label; stage=${StudyEngine.ui.value.stage} ${StudyEngine.ui.value.error}"
            }
            SystemClock.sleep(90)
        }
    }
    private fun qaShell(command: String): String {
        return ParcelFileDescriptor.AutoCloseInputStream(auto.executeShellCommand(command))
            .bufferedReader().use { it.readText() }.trim()
    }
    private fun nodes(): List<Pair<String,Rect>> {
        val labels = mutableListOf<Pair<String,Rect>>()
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || n.packageName != ctx.packageName) return
            val box = Rect()
            n.getBoundsInScreen(box)
            val str = (n.text ?: n.contentDescription)?.toString().orEmpty()
            if (str.isNotEmpty() && !box.isEmpty) labels.add(str to box)
            for (i in 0 until n.childCount) walk(n.getChild(i))
        }
        auto.windows.forEach { walk(it.root) }
        return labels
    }
    private fun tap(r: Rect) {
        val t = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val e = MotionEvent.obtain(t, SystemClock.uptimeMillis(), action,
                r.exactCenterX(), r.exactCenterY(), 0)
            e.source = InputDevice.SOURCE_TOUCHSCREEN
            check(auto.injectInputEvent(e, true))
            e.recycle()
            SystemClock.sleep(70)
        }
    }
    private fun screenshot(name: String) {
        val bitmap = requireNotNull(auto.takeScreenshot())
        File(ctx.filesDir, "qa-$name.png").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        bitmap.recycle()
    }

    @Test fun tapRealOverlayUsesOneFreshFrameNoOcrAndDisplaysAnswerFirst() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("isolated_emulator") == "1")
        check(Build.HARDWARE.contains("ranchu") || Build.FINGERPRINT.contains("emulator") ||
            Build.MODEL.contains("sdk_gphone") || Build.MODEL.contains("sdk_phone"))
        check(Settings.canDrawOverlays(ctx))
        check(StudyEngine.history.all().isEmpty() && StudyEngine.settings.getKey("agnes").isBlank())
        val activity = ins.startActivitySync(Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        auto.serviceInfo = auto.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        // am instrument force-stops the target package. Enabling the service *before*
        // that stop can leave Android 16 marking the old process as crashed/unbound.
        // Only the clean, explicitly opted-in CI image may change these settings.
        val component = ComponentName(ctx, LumiScreenshotAccessibilityService::class.java).flattenToString()
        val previous = qaShell("settings get secure enabled_accessibility_services")
        check(previous in listOf("null", "", component,
            ComponentName(ctx, LumiScreenshotAccessibilityService::class.java).flattenToShortString())) {
            "Not a fresh QA AVD"
        }
        qaShell("settings delete secure enabled_accessibility_services")
        qaShell("settings put secure accessibility_enabled 0")
        SystemClock.sleep(600)
        qaShell("settings put secure enabled_accessibility_services $component")
        qaShell("settings put secure accessibility_enabled 1")
        val configured = qaShell("settings get secure enabled_accessibility_services")
        android.util.Log.i("LumiVisionQA", "Configured service: $configured")
        check(configured == component)
        waitFor("accessibility service") { LumiScreenshotAccessibilityService.isReady() }
        check(CapturePreferences.allowed(ctx) == null)
        val calls = AtomicInteger()
        val inspections = CopyOnWriteArrayList<String>()
        val stages = CopyOnWriteArrayList<WorkStage>()
        val observer = CoroutineScope(Dispatchers.Main.immediate).launch {
            StudyEngine.ui.collect { stages.add(it.stage) }
        }
        val fake = OkHttpClient.Builder().addInterceptor { chain ->
            android.util.Log.i("LumiVisionQA", "Reached fixture transport")
            val req = chain.request()
            val index = calls.incrementAndGet()
            val buffer = Buffer()
            requireNotNull(req.body).writeTo(buffer)
            val body = JSONObject(buffer.readUtf8())
            check(body.getString("model") == "agnes-3.0-flash")
            check(!body.getBoolean("stream") && req.body!!.isOneShot())
            check(req.url.host == "apihub.agnes-ai.com" && req.url.encodedPath == "/v1/chat/completions")
            val messages = body.getJSONArray("messages")
            check(messages.length() == 2)
            val parts = messages.getJSONObject(1).getJSONArray("content")
            check(parts.length() == 2 && parts.getJSONObject(1).getString("type") == "image_url")
            val data = parts.getJSONObject(1).getJSONObject("image_url").getString("url")
            check(data.startsWith("data:image/jpeg;base64,"))
            val bytes = android.util.Base64.decode(data.substringAfter(','), android.util.Base64.DEFAULT)
            val image = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
            val pixel = image.getPixel(image.width/3, image.height/3)
            val firstFrame = Color.green(pixel) > Color.red(pixel)
            check(image.width > 400 && image.height > 800 && firstFrame == (index == 1))
            image.recycle()
            inspections.add(if (firstFrame) "mint" else "peach")
            val q = if (firstFrame) "2 + 3 = ?" else "8 - 1 = ?"
            val a = if (firstFrame) "5" else "7"
            val reason = if (firstFrame) "2 + 3 = 5" else "8 - 1 = 7"
            val result = JSONObject().put("status","ok").put("answer",a).put("question",q).put("analysis",reason)
            val choice = JSONObject().put("finish_reason","stop").put("message",
                JSONObject().put("role","assistant").put("content",result.toString()))
            SystemClock.sleep(430)
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("fixture")
                .body(JSONObject().put("choices",JSONArray().put(choice)).toString()
                    .toResponseBody("application/json".toMediaType())).build()
        }.build()
        val field = StudyEngine::class.java.getDeclaredField("client").apply { isAccessible = true }
        val old = field.get(StudyEngine)
        fun service(command: String) {
            ctx.startService(Intent(ctx, OverlayService::class.java).setAction(command))
        }
        try {
            ins.runOnMainSync {
                field.set(StudyEngine, AnswerClient(fake))
                StudyEngine.settings.setKey("agnes","synthetic-only")
                CapturePreferences.setAutomatic(ctx, true) // Direct must take priority, never OCR.
                CapturePreferences.setDirectVision(ctx, requireNotNull(VisionTarget.from(CapturePreferences.selected())))
            }
            repeat(2) { i ->
                val q = if (i == 0) "2 + 3 = ?" else "8 - 1 = ?"
                val a = if (i == 0) "5" else "7"
                val analysis = if (i == 0) "2 + 3 = 5" else "8 - 1 = 7"
                ins.runOnMainSync {
                    activity.setContentView(TextView(activity).apply {
                        text = "Practice  •  Page 9\n\n$q\n\nNext     Menu"
                        gravity = Gravity.CENTER
                        textSize = 26f
                        setTextColor(Color.BLACK)
                        setBackgroundColor(if (i == 0) Color.rgb(176,244,214) else Color.rgb(255,195,166))
                    })
                    service(if (i == 0) OverlayService.ACTION_START else OverlayService.ACTION_RESTORE)
                }
                waitFor("real orb") { nodes().any { it.first.startsWith("Lumi 悬浮球") } }
                SystemClock.sleep(650)
                screenshot("input$i")
                check(calls.get() == i)
                val orb = nodes().first { it.first.startsWith("Lumi 悬浮球") }.second
                android.util.Log.i("LumiVisionQA","Injected tap at ${orb.centerX()},${orb.centerY()} for bounds=$orb")
                tap(orb)
                waitFor("result $i") {
                    StudyEngine.ui.value.answer?.answer == a || StudyEngine.ui.value.stage == WorkStage.FAILED
                }
                val state = StudyEngine.ui.value
                check(state.stage == WorkStage.DONE && state.directImage) { "Vision did not finish: ${state.error}" }
                check(state.answer?.answer == a && state.answer?.question == q && state.answer?.analysis == analysis)
                check(state.screenshotPath == null && !state.fromCache)
                check(StudyEngine.history.all().first().question == q && StudyEngine.history.all().size == i + 1)
                check(File(ctx.cacheDir,"capture").listFiles()?.none { it.name.startsWith("clip_") } != false)
                waitFor("rendered answer, recognized question and explanation") {
                    val labels = nodes()
                    val ansY = labels.firstOrNull { it.first == a }?.second?.top
                    val qY = labels.singleOrNull { it.first == q }?.second?.top
                    val analysisY = labels.firstOrNull { it.first == analysis }?.second?.top
                    ansY != null && qY != null && analysisY != null && ansY < qY && qY < analysisY
                }
                screenshot("result$i")
                // Verify the mounted sheet remains present across animation ticks.
                repeat(5) { tick ->
                    SystemClock.sleep(80)
                    check(nodes().any { it.first == a }) { "Answer disappeared on sample $tick" }
                }
                check(calls.get() == i + 1)
            }
            check(inspections == listOf("mint","peach"))
            check(WorkStage.RECOGNIZING !in stages && WorkStage.THINKING in stages)
            ins.runOnMainSync {
                StudyEngine.rerun() // A successful frame is already gone.
                CapturePreferences.setDirectVision(ctx, null)
            }
            SystemClock.sleep(450)
            check(calls.get() == 2 && CapturePreferences.allowed(ctx) == null)
            android.util.Log.i("LumiVisionQA","Taps=2 frames=2 calls=2 OCR=0 history=2 verified fixture order, local transport only")
        } finally {
            observer.cancel()
            ins.runOnMainSync {
                field.set(StudyEngine, old)
                StudyEngine.settings.setKey("agnes","")
                service(OverlayService.ACTION_STOP)
                activity.finish()
            }
        }
    }
}
