package com.ciater.cebongwatermark

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object ExportHelper {

    fun decodeSampledBitmap(context: Context, uri: Uri, maxSidePx: Int): Bitmap? {
        // Android 9+ (API 28+): gunakan ImageDecoder agar mendukung HEIC/HEIF/WebP
        // dan orientasi EXIF secara otomatis dalam satu kali baca URI.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    if (maxSidePx > 0) {
                        val w = info.size.width
                        val h = info.size.height
                        val longest = max(w, h)
                        if (longest > maxSidePx) {
                            val ratio = maxSidePx.toFloat() / longest.toFloat()
                            decoder.setTargetSize(
                                max(1, (w * ratio).roundToInt()),
                                max(1, (h * ratio).roundToInt())
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // Fallback ke BitmapFactory lewat file cache sementara
            }
        }

        // Salin URI ke file cache sementara agar tidak gagal saat stream dibaca lebih dari sekali
        val tempFile = File(context.cacheDir, "pm_temp_${System.currentTimeMillis()}.tmp")
        try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
                true
            } ?: false

            if (!copied || !tempFile.exists() || tempFile.length() == 0L) {
                return null
            }

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, boundsOpts)

            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return null

            var sampleSize = 1
            if (maxSidePx > 0) {
                val longest = max(origW, origH)
                while (longest / (sampleSize * 2) >= maxSidePx) {
                    sampleSize *= 2
                }
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOpts) ?: return null
            val rotated = applyExifOrientation(tempFile.absolutePath, decoded)
            if (rotated !== decoded) {
                decoded.recycle()
            }
            return rotated
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    private fun applyExifOrientation(filePath: String, bitmap: Bitmap): Bitmap {
        val orientation = try {
            ExifInterface(filePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }

        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun saveToGallery(
        context: Context,
        bitmap: Bitmap,
        format: ExportFormat
    ): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "CebongWatermark_${timestamp}.${format.extension}"

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/CebongWatermark")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Tidak dapat membuat file di MediaStore")

        try {
            resolver.openOutputStream(uri)?.use { out ->
                val compressFormat = when (format) {
                    ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
                    ExportFormat.PNG -> Bitmap.CompressFormat.PNG
                }
                val quality = if (format == ExportFormat.JPEG) 95 else 100
                if (!bitmap.compress(compressFormat, quality, out)) {
                    throw IOException("Gagal mengompresi gambar")
                }
            } ?: throw IOException("Output stream tidak tersedia")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            return fileName
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }
}
