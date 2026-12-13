package com.lumi.floatstudy.capture

import android.content.Context
import android.graphics.Bitmap
import java.io.File

object CaptureStorage {
    fun save(context: Context, bitmap: Bitmap): String {
        val dir = File(context.cacheDir, "capture").apply { mkdirs() }
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(9)?.forEach { it.delete() }
        val path = File(dir, "clip_${System.currentTimeMillis()}.jpg")
        path.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        return path.absolutePath
    }
}
