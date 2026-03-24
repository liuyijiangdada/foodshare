package com.caipin.data.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

class ImageStorage(
    private val context: Context,
) {
    fun importFromUri(uri: Uri): String {
        val bytes = readCompressAndEncode(uri)
        val relative = "photos/${UUID.randomUUID()}.jpg"
        val target = File(context.filesDir, relative)
        target.parentFile?.mkdirs()
        target.writeBytes(bytes)
        return relative
    }

    fun deleteByRelativePath(relativePath: String) {
        resolve(relativePath).delete()
    }

    fun resolve(relativePath: String): File = File(context.filesDir, relativePath)

    fun readBytes(relativePath: String): ByteArray = resolve(relativePath).readBytes()

    fun saveJpegBytes(bytes: ByteArray): String {
        val relative = "photos/${UUID.randomUUID()}.jpg"
        val target = File(context.filesDir, relative)
        target.parentFile?.mkdirs()
        target.writeBytes(bytes)
        return relative
    }

    private fun readCompressAndEncode(uri: Uri): ByteArray {
        val raw =
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: error("Cannot decode image from $uri")

        val scaled = scaleDown(raw, maxSidePx = 1280)
        raw.recycle()

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        scaled.recycle()
        return out.toByteArray()
    }

    private fun scaleDown(bitmap: Bitmap, maxSidePx: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxSidePx) return bitmap

        val scale = maxSidePx.toFloat() / longest.toFloat()
        val newW = (w * scale).roundToInt().coerceAtLeast(1)
        val newH = (h * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
