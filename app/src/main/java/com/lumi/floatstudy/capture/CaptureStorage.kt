package com.lumi.floatstudy.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

object CaptureStorage {
    private fun folder(context: Context) = File(context.cacheDir, "capture")
    fun cleanup(context: Context) {
        val now = System.currentTimeMillis()
        folder(context).listFiles()?.filter { it.name.startsWith("clip_") &&
            now - it.lastModified() !in 0 until RetryFrame.TTL_MS }?.forEach { it.delete() }
    }
    private fun localFile(context: Context, path: String): File? = runCatching {
        val file = File(path)
        // Android may canonicalise /data/user/0 as /data/data in File.createTempFile.
        // Check against the *canonical app directory*, not the spelling of its parent.
        val parent = folder(context).canonicalFile
        file.takeIf { it.name.startsWith("clip_") && it.name.endsWith(".jpg") && it.isFile &&
            it.parentFile?.canonicalFile == parent && it.canonicalFile == File(parent,it.name) }
    }.getOrNull()
    fun discard(context: Context, path: String) { localFile(context, path)?.delete() }
    fun owned(context: Context, path: String): Boolean {
        val file = localFile(context, path) ?: return false
        return System.currentTimeMillis() - file.lastModified() in -1000L until RetryFrame.TTL_MS
    }

    fun save(context: Context, bitmap: Bitmap): String {
        val dir = folder(context).apply { mkdirs() }
        cleanup(context)
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(9)?.forEach { it.delete() }
        val path = File.createTempFile("clip_", ".jpg", dir)
        try {
            path.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
            return path.absolutePath
        } catch (e: Exception) {
            path.delete()
            throw e
        }
    }

    /** Decode only an explicitly shared content URI; cap bytes and sampled pixels before allocation. */
    fun importImage(context: Context, uri: Uri): String {
        require(uri.scheme == "content" && uri.authority != "${context.packageName}.fileprovider")
        val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
            val buffer = ByteArray(32_768)
            val out = java.io.ByteArrayOutputStream()
            while (true) {
                val count = input.read(buffer)
                if (count <= 0) break
                require(out.size() + count <= 12 * 1024 * 1024) { "图片大于 12 MB，请先压缩" }
                out.write(buffer, 0, count)
            }
            out.toByteArray()
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true; inSampleSize = 1 }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        require(options.outWidth in 1..30_000 && options.outHeight in 1..30_000) { "无法读取图片尺寸" }
        while (options.outWidth / options.inSampleSize > 3200 ||
            options.outHeight / options.inSampleSize > 3200) options.inSampleSize *= 2
        options.inJustDecodeBounds = false
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
        return try { save(context, bitmap) } finally { bitmap.recycle() }
    }
}
