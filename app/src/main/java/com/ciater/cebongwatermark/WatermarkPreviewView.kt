package com.ciater.cebongwatermark

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class WatermarkPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var previewBitmap: Bitmap? = null
    private var config: WatermarkConfig = WatermarkConfig()
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val destRect = RectF()

    fun setImage(bitmap: Bitmap?) {
        previewBitmap = bitmap
        invalidate()
    }

    fun updateConfig(newConfig: WatermarkConfig) {
        config = newConfig
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bmp = previewBitmap ?: return
        if (width <= 0 || height <= 0) return

        val rect = WatermarkRenderer.computeTargetRect(bmp.width, bmp.height, width, height)
        val left = rect[0]
        val top = rect[1]
        val drawW = rect[2]
        val drawH = rect[3]
        destRect.set(left, top, left + drawW, top + drawH)

        canvas.drawBitmap(bmp, null, destRect, bitmapPaint)

        // Klip pola watermark tepat di area foto agar tampilan identik dengan hasil export
        canvas.save()
        canvas.clipRect(destRect)
        canvas.translate(left, top)
        WatermarkRenderer.drawPattern(canvas, drawW.toInt(), drawH.toInt(), config)
        canvas.restore()
    }
}
