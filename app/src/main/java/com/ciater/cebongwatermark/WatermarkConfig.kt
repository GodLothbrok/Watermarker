package com.ciater.cebongwatermark

import android.graphics.Color

enum class ExportResolution(val label: String, val maxSidePx: Int) {
    ORIGINAL("Asli (100%)", 0),
    UHD_4K("4K (3840px)", 3840),
    FULL_HD("Full HD (1920px)", 1920),
    HD("HD (1280px)", 1280),
    COMPACT("Ringkas (1080px)", 1080)
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    JPEG("JPEG 95%", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png")
}

data class WatermarkConfig(
    val text: String = "DOKUMEN PRIBADI • 2026",
    val opacityPercent: Int = 35,
    val angleDeg: Float = -30f,
    val colorRgb: Int = Color.WHITE,
    val rows: Int = 6,
    val fontScalePercent: Int = 100
) {
    val alphaInt: Int
        get() = ((opacityPercent.coerceIn(1, 100) / 100f) * 255f).toInt().coerceIn(1, 255)
}
