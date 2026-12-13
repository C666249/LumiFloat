package com.lumi.floatstudy.capture

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.ComponentName
import android.provider.Settings
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor

/** Opt-in, user-initiated screen capture only: no event inspection or autonomous monitoring. */
class LumiScreenshotAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile private var connected: LumiScreenshotAccessibilityService? = null

        fun isEnabled(context: Context): Boolean {
            // Secure.ENABLED_ACCESSIBILITY_SERVICES persists across normal app launches.
            // Checking only the live service instance can incorrectly report a revoked grant
            // while Android is reconnecting it after a process restart.
            val wanted = ComponentName(context, LumiScreenshotAccessibilityService::class.java)
            val enabledNames = Settings.Secure.getString(context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            if (enabledNames.split(':').any {
                    ComponentName.unflattenFromString(it)?.let { component ->
                        component.packageName == wanted.packageName &&
                            component.className == wanted.className
                    } == true
                }) return true
            // Some OEMs return an empty Secure string while the accessibility manager
            // can still report the enabled service. Treat both as system permission evidence.
            val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
            return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { item ->
                    val service = item.resolveInfo?.serviceInfo
                    service?.packageName == context.packageName &&
                        (service.name == wanted.className ||
                            service.name?.endsWith(".LumiScreenshotAccessibilityService") == true)
                }
        }

        fun isReady(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && connected != null

        /** Callback is invoked on the app main thread. No screenshot is retained outside app cache. */
        fun capture(onSuccess: (String) -> Unit, onFailure: (String) -> Unit) {
            val service = connected
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || service == null) {
                onFailure("无障碍截图尚未就绪，请在 Lumi 首页开启服务")
                return
            }
            try {
                // Keep HardwareBuffer copy/JPEG compression off the WindowManager + Compose thread.
                // All UI decisions still return to Main and revalidate the live service.
                service.takeScreenshot(Display.DEFAULT_DISPLAY, Dispatchers.IO.asExecutor(),
                    object : AccessibilityService.TakeScreenshotCallback {
                        override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                            val buffer = screenshot.hardwareBuffer
                            try {
                                val hardware = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                                    ?: throw IllegalStateException("屏幕图像不可用")
                                // Make a software copy before releasing HardwareBuffer.
                                val bitmap = hardware.copy(Bitmap.Config.ARGB_8888, false)
                                    ?: throw IllegalStateException("屏幕图像复制失败")
                                hardware.recycle()
                                val saved = try { CaptureStorage.save(service, bitmap) }
                                    finally { bitmap.recycle() }
                                service.mainExecutor.execute {
                                    if (connected === service) onSuccess(saved)
                                    else {
                                        CaptureStorage.discard(service, saved)
                                        onFailure("截图权限或服务已变化，请重新截图")
                                    }
                                }
                            } catch (e: Exception) {
                                if (service.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0)
                                    android.util.Log.w("LumiCapture", "bitmap.failure: ${e.javaClass.simpleName}")
                                service.mainExecutor.execute { onFailure("截图失败：无法读取画面") }
                            } finally { buffer.close() }
                        }
                        override fun onFailure(errorCode: Int) {
                            if (service.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0)
                                android.util.Log.w("LumiCapture", "screenshot.failure code=$errorCode")
                            service.mainExecutor.execute { onFailure(when (errorCode) {
                                AccessibilityService.ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT -> "操作过快，请稍后重新截图"
                                AccessibilityService.ERROR_TAKE_SCREENSHOT_NO_ACCESSIBILITY_ACCESS -> "无障碍服务已失去权限，请重新开启"
                                else -> "无障碍截图失败（错误码 $errorCode），可在工具台使用系统授权截图"
                            }) }
                        }
                    })
            } catch (e: Exception) { onFailure("截图无法启动：${e.localizedMessage ?: "未知错误"}") }
        }
    }
    override fun onServiceConnected() { super.onServiceConnected(); connected = this }
    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (connected === this) connected = null
        return super.onUnbind(intent)
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* Do not inspect other app content. */ }
    override fun onInterrupt() {}
    override fun onDestroy() { if (connected === this) connected = null; super.onDestroy() }
}
