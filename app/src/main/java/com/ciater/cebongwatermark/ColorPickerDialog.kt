package com.ciater.cebongwatermark

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import com.ciater.cebongwatermark.databinding.DialogColorPickerBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

object ColorPickerDialog {

    private val QUICK_SWATCHES = listOf(
        Color.parseColor("#FFFFFF"), // Putih
        Color.parseColor("#000000"), // Hitam
        Color.parseColor("#B8D4E8"), // Pantone Serenity
        Color.parseColor("#F2C6B4"), // Pantone Peach Fuzz
        Color.parseColor("#F7CAC9"), // Pantone Rose Quartz
        Color.parseColor("#C7E8CA"), // Pantone Mint
        Color.parseColor("#D6CDEA"), // Pantone Lavender
        Color.parseColor("#F4E5B8")  // Pantone Butter
    )

    fun show(context: Context, initialColor: Int, onColorSelected: (Int) -> Unit) {
        val binding = DialogColorPickerBinding.inflate(LayoutInflater.from(context))
        val hsv = FloatArray(3)
        Color.colorToHSV(initialColor, hsv)

        var selectedColor = initialColor
        var updatingFromCode = false

        fun renderPreview(updateHexField: Boolean) {
            selectedColor = Color.HSVToColor(hsv)
            val bg = binding.dialogColorPreview.background as? GradientDrawable
            bg?.setColor(selectedColor)
            if (updateHexField) {
                updatingFromCode = true
                binding.etHexInput.setText(String.format("#%06X", 0xFFFFFF and selectedColor))
                binding.etHexInput.setSelection(binding.etHexInput.text?.length ?: 0)
                updatingFromCode = false
            }
        }

        fun syncSliders() {
            updatingFromCode = true
            binding.sliderHue.value = hsv[0].coerceIn(0f, 360f)
            binding.sliderSaturation.value = hsv[1].coerceIn(0f, 1f)
            binding.sliderValue.value = hsv[2].coerceIn(0f, 1f)
            updatingFromCode = false
        }

        // Tambah swatch cepat
        val sizePx = (30 * context.resources.displayMetrics.density).toInt()
        val marginPx = (8 * context.resources.displayMetrics.density).toInt()
        QUICK_SWATCHES.forEach { swatchColor ->
            val v = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply {
                    marginEnd = marginPx
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(swatchColor)
                    setStroke(2, Color.parseColor("#3A3A44"))
                }
                setOnClickListener {
                    Color.colorToHSV(swatchColor, hsv)
                    syncSliders()
                    renderPreview(true)
                }
            }
            binding.swatchContainer.addView(v)
        }

        syncSliders()
        renderPreview(true)

        binding.sliderHue.addOnChangeListener { _, value, fromUser ->
            if (fromUser && !updatingFromCode) {
                hsv[0] = value
                renderPreview(true)
            }
        }
        binding.sliderSaturation.addOnChangeListener { _, value, fromUser ->
            if (fromUser && !updatingFromCode) {
                hsv[1] = value
                renderPreview(true)
            }
        }
        binding.sliderValue.addOnChangeListener { _, value, fromUser ->
            if (fromUser && !updatingFromCode) {
                hsv[2] = value
                renderPreview(true)
            }
        }

        binding.etHexInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (updatingFromCode) return
                val raw = s?.toString()?.trim() ?: return
                val normalized = if (raw.startsWith("#")) raw else "#$raw"
                if (normalized.length == 7) {
                    try {
                        val parsed = Color.parseColor(normalized)
                        Color.colorToHSV(parsed, hsv)
                        syncSliders()
                        renderPreview(false)
                    } catch (_: IllegalArgumentException) {
                        // Abaikan input hex yang belum valid
                    }
                }
            }
        })

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.dialog_color_title)
            .setView(binding.root)
            .setPositiveButton(R.string.action_apply) { _, _ ->
                onColorSelected(selectedColor)
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }
}
