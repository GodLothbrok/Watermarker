package com.ciater.cebongwatermark

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

object WatermarkRenderer {

    /**
     * Menggambar pola watermark berulang bergaya staggered/brick
     * sehingga seluruh sudut gambar tetap tertutup meski diputar ±45°.
     */
    fun drawPattern(
        canvas: Canvas,
        width: Int,
        height: Int,
        config: WatermarkConfig
    ) {
        val text = config.text.trim()
        if (text.isEmpty() || width <= 0 || height <= 0) return

        val rowCount = config.rows.coerceIn(1, 20)
        val rowSpacing = height.toFloat() / rowCount.toFloat()

        val baseTextSize = (rowSpacing * 0.34f).coerceAtLeast(10f)
        val textSize = baseTextSize * (config.fontScalePercent.coerceIn(40, 200) / 100f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(
                config.alphaInt,
                Color.red(config.colorRgb),
                Color.green(config.colorRgb),
                Color.blue(config.colorRgb)
            )
            this.textSize = textSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val textWidth = paint.measureText(text).coerceAtLeast(1f)
        val horizontalGap = max(textSize * 1.4f, width * 0.06f)
        val colSpacing = textWidth + horizontalGap

        val diagonal = hypot(width.toDouble(), height.toDouble()).toFloat()
        val halfDiag = diagonal / 2f

        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.rotate(config.angleDeg)

        val startY = -halfDiag - rowSpacing
        val endY = halfDiag + rowSpacing
        val startX = -halfDiag - colSpacing
        val endX = halfDiag + colSpacing

        val verticalOffset = (paint.descent() + paint.ascent()) / 2f
        val rowSteps = ceil(((endY - startY) / rowSpacing).toDouble()).toInt()
        val colSteps = ceil(((endX - startX) / colSpacing).toDouble()).toInt()

        for (r in 0..rowSteps) {
            val y = startY + r * rowSpacing - verticalOffset
            val stagger = if (r % 2 == 1) colSpacing / 2f else 0f
            for (c in 0..colSteps) {
                val x = startX + c * colSpacing + stagger
                canvas.drawText(text, x, y, paint)
            }
        }

        canvas.restore()
    }

    /**
     * Menghasilkan bitmap baru dengan ukuran sesuai pilihan resolusi export
     * dan menggambar pola watermark di atasnya.
     */
    fun renderToBitmap(
        source: Bitmap,
        config: WatermarkConfig,
        resolution: ExportResolution
    ): Bitmap {
        val scaled = scaleIfNeeded(source, resolution.maxSidePx)
        val output = scaled.copy(Bitmap.Config.ARGB_8888, true)
        if (scaled !== source) {
            scaled.recycle()
        }
        val canvas = Canvas(output)
        drawPattern(canvas, output.width, output.height, config)
        return output
    }

    fun scaleIfNeeded(source: Bitmap, maxSidePx: Int): Bitmap {
        if (maxSidePx <= 0) return source
        val w = source.width
        val h = source.height
        val longest = max(w, h)
        if (longest <= maxSidePx) return source

        val ratio = maxSidePx.toFloat() / longest.toFloat()
        val targetW = max(1, (w * ratio).toInt())
        val targetH = max(1, (h * ratio).toInt())
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    fun computeTargetRect(
        bitmapW: Int,
        bitmapH: Int,
        viewW: Int,
        viewH: Int
    ): FloatArray {
        val scale = min(viewW.toFloat() / bitmapW, viewH.toFloat() / bitmapH)
        val drawW = bitmapW * scale
        val drawH = bitmapH * scale
        val left = (viewW - drawW) / 2f
        val top = (viewH - drawH) / 2f
        return floatArrayOf(left, top, drawW, drawH)
    }
}
