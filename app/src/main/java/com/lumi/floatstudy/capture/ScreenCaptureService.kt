package com.lumi.floatstudy.capture

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.*
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.util.DisplayMetrics
import android.view.WindowManager
import com.lumi.floatstudy.R
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/** Single-use MediaProjection per session (Android 14+). Never persist consent tokens. */
class ScreenCaptureService : Service() {
    companion object {
        const val ACTION_START = "com.lumi.capture.START"
        const val ACTION_READY = "com.lumi.capture.READY"
        const val ACTION_ERROR = "com.lumi.capture.ERROR"
        const val EXTRA_RESULT = "result"
        const val EXTRA_DATA = "data"
        const val EXTRA_PATH = "path"
    }
    private val handler = Handler(Looper.getMainLooper())
    private val finished = AtomicBoolean(false)
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private val timeout = Runnable { fail("截图超时；请在系统窗口中允许捕获整个屏幕后重试") }

    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_START) { stopSelf(); return START_NOT_STICKY }
        try {
            val channel = "lumi_capture"
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel(channel,"Lumi 临时截图",NotificationManager.IMPORTANCE_LOW))
            val notification = Notification.Builder(this, channel)
                .setContentTitle("正在获取题目截图").setContentText("完成后立即停止屏幕捕获")
                .setSmallIcon(R.drawable.ic_lumi_notify).setOngoing(true).build()
            if (Build.VERSION.SDK_INT >= 29)
                startForeground(234, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            else startForeground(234, notification)
            val resultCode = intent.getIntExtra(EXTRA_RESULT, Activity.RESULT_CANCELED)
            @Suppress("DEPRECATION")
            val token: Intent? = if (Build.VERSION.SDK_INT >= 33)
                intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
            else intent.getParcelableExtra(EXTRA_DATA)
            if (resultCode != Activity.RESULT_OK || token == null) { fail("没有截图授权"); return START_NOT_STICKY }
            val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = mgr.getMediaProjection(resultCode, token)
            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { if (!finished.get()) fail("屏幕捕获被系统中断") }
            }, handler)
            val dm = resources.displayMetrics
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            val bounds = if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds else null
            val w = (bounds?.width() ?: dm.widthPixels).coerceAtLeast(1)
            val h = (bounds?.height() ?: dm.heightPixels).coerceAtLeast(1)
            reader = ImageReader.newInstance(w,h, PixelFormat.RGBA_8888, 2)
            reader?.setOnImageAvailableListener({ ir ->
                val image = runCatching { ir.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                if (finished.get()) { image.close(); return@setOnImageAvailableListener }
                val path = try {
                    image.use {
                        val plane = image.planes[0]
                        val rowPadding = plane.rowStride - plane.pixelStride * image.width
                        val rowWidth = image.width + rowPadding / plane.pixelStride
                        val padded = Bitmap.createBitmap(rowWidth,image.height,Bitmap.Config.ARGB_8888)
                        plane.buffer.rewind(); padded.copyPixelsFromBuffer(plane.buffer)
                        val bitmap = Bitmap.createBitmap(padded, 0,0,image.width,image.height)
                        if (padded !== bitmap) padded.recycle()
                        try { CaptureStorage.save(this,bitmap) } finally { bitmap.recycle() }
                    }
                } catch (e: Exception) {
                    fail("截屏处理失败：${e.localizedMessage}")
                    return@setOnImageAvailableListener
                }
                if (finished.compareAndSet(false, true)) {
                    sendBroadcast(Intent(ACTION_READY).setPackage(packageName).putExtra(EXTRA_PATH,path))
                    cleanup()
                }
            }, handler)
            display = projection?.createVirtualDisplay("LumiOneShot",w,h,dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader?.surface,null,handler)
            handler.postDelayed(timeout, 8000)
        } catch (e: Exception) { fail("截图服务出错：${e.localizedMessage}") }
        return START_NOT_STICKY
    }
    private fun fail(message: String) {
        if (finished.compareAndSet(false, true)) {
            sendBroadcast(Intent(ACTION_ERROR).setPackage(packageName).putExtra("message", message))
            cleanup()
        }
    }
    private fun cleanup() {
        handler.removeCallbacks(timeout)
        reader?.setOnImageAvailableListener(null, null)
        display?.release(); display = null
        reader?.close(); reader = null
        projection?.stop(); projection = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        display?.release(); reader?.close(); projection?.stop()
        super.onDestroy()
    }
}
