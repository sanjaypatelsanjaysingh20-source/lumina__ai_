package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.core.math.MathUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "ImageUtils"
private const val MAX_DIMENSION = 1280
private const val JPEG_QUALITY = 84

object ImageUtils {
    suspend fun loadAndSaveFromUri(context: Context, uri: Uri): Pair<String, Bitmap>? =
        withContext(Dispatchers.IO) {
            try {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
                val rawWidth = boundsOpts.outWidth
                val rawHeight = boundsOpts.outHeight
                if (rawWidth <= 0 || rawHeight <= 0) return@withContext null

                var sampleSize = 1
                while ((rawWidth / sampleSize) > MAX_DIMENSION * 2 ||
                    (rawHeight / sampleSize) > MAX_DIMENSION * 2
                ) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext null

                val scaled = scaleDownIfNeeded(decoded, MAX_DIMENSION)
                if (scaled !== decoded) {
                    decoded.recycle()
                }

                val imagesDir = File(context.filesDir, "attachments").apply { mkdirs() }
                val outFile = File(imagesDir, "img_${UUID.randomUUID()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                }
                outFile.absolutePath to scaled
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode or save image from uri", e)
                null
            }
        }

    suspend fun loadBitmapFromPath(path: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val file = File(path)
            if (!file.exists()) return@withContext null
            BitmapFactory.decodeFile(path)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load bitmap from path: $path", e)
            null
        }
    }

    fun deleteAttachmentQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            File(path).delete()
        } catch (_: Exception) {
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxEdge) return bitmap
        val ratio = MathUtils.clamp(maxEdge.toFloat() / largest.toFloat(), 0.05f, 1f)
        val matrix = Matrix().apply { postScale(ratio, ratio) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
