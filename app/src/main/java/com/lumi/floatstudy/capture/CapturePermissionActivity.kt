package com.lumi.floatstudy.capture

import android.app.Activity
import android.content.*
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.lumi.floatstudy.overlay.OverlayService

/** Transparent Activity preserves the user's current app behind the system capture prompt. */
class CapturePermissionActivity : Activity() {
    private val captureRequest = 781
    private var receiverRegistered = false
    private val resultReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ScreenCaptureService.ACTION_READY) {
                val file = intent.getStringExtra(ScreenCaptureService.EXTRA_PATH)
                if (file.isNullOrBlank()) {
                    Toast.makeText(this@CapturePermissionActivity, "截图失败，请重试", Toast.LENGTH_LONG).show()
                    restoreOverlay(); finish()
                } else {
                    // Handoff to a WindowManager overlay, never launch a separate crop Activity.
                    startService(Intent(this@CapturePermissionActivity, OverlayService::class.java)
                        .setAction(OverlayService.ACTION_SHOW_CROP)
                        .putExtra(OverlayService.EXTRA_CROP_PATH, file))
                    finishAndRemoveTask()
                }
            } else if (intent?.action == ScreenCaptureService.ACTION_ERROR) {
                Toast.makeText(this@CapturePermissionActivity,
                    intent.getStringExtra("message") ?: "截图失败", Toast.LENGTH_LONG).show()
                restoreOverlay(); finish()
            }
        }
    }
    private fun restoreOverlay() = startService(Intent(this, OverlayService::class.java)
        .setAction(OverlayService.ACTION_RESTORE))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Avoid a second capture permission dialog after configuration restoration.
        if (savedInstanceState != null) { restoreOverlay(); finish(); return }
        val filter = IntentFilter().apply {
            addAction(ScreenCaptureService.ACTION_READY)
            addAction(ScreenCaptureService.ACTION_ERROR)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(resultReceiver, filter, RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(resultReceiver, filter)
        receiverRegistered = true
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), captureRequest)
    }
    @Deprecated("System MediaProjection permission uses the activity result bridge")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != captureRequest) return
        if (resultCode != RESULT_OK || data == null) {
            restoreOverlay(); finish(); return
        }
        val intent = Intent(this, ScreenCaptureService::class.java)
            .setAction(ScreenCaptureService.ACTION_START)
            .putExtra(ScreenCaptureService.EXTRA_RESULT, resultCode)
            .putExtra(ScreenCaptureService.EXTRA_DATA, data)
        try { ContextCompat.startForegroundService(this, intent) }
        catch (e: Exception) {
            Toast.makeText(this, "截图服务无法启动：${e.localizedMessage}", Toast.LENGTH_LONG).show()
            restoreOverlay(); finish()
        }
    }
    override fun onDestroy() {
        if (receiverRegistered) { unregisterReceiver(resultReceiver); receiverRegistered = false }
        super.onDestroy()
    }
}
