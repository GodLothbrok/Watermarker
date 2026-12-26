package com.ciater.cebongwatermark

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.ciater.cebongwatermark.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private var selectedPhotoUri: Uri? = null
    private var config = WatermarkConfig()
    private var selectedResolution = ExportResolution.ORIGINAL
    private var selectedFormat = ExportFormat.JPEG

    private val requiredReadPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchPhotoPicker()
        } else {
            Toast.makeText(
                this,
                "Izin akses foto ditolak. Tetap membuka pemilih foto sistem…",
                Toast.LENGTH_SHORT
            ).show()
            launchPhotoPicker()
        }
    }

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
            loadPreview(uri)
        }
    }

    private val legacyPickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
            loadPreview(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupDropdowns()
        setupListeners()
        updateColorSwatchUI(config.colorRgb)
        binding.previewView.updateConfig(config)
    }

    private fun setupDropdowns() {
        val resolutions = ExportResolution.entries
        val resAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            resolutions.map { it.label }
        )
        binding.dropdownResolution.setAdapter(resAdapter)
        binding.dropdownResolution.setText(selectedResolution.label, false)
        binding.dropdownResolution.setOnItemClickListener { _, _, position, _ ->
            selectedResolution = resolutions[position]
        }

        val formats = ExportFormat.entries
        val fmtAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            formats.map { it.label }
        )
        binding.dropdownFormat.setAdapter(fmtAdapter)
        binding.dropdownFormat.setText(selectedFormat.label, false)
        binding.dropdownFormat.setOnItemClickListener { _, _, position, _ ->
            selectedFormat = formats[position]
        }
    }

    private fun setupListeners() {
        binding.btnPickPhoto.setOnClickListener {
            val hasPermission = ContextCompat.checkSelfPermission(
                this,
                requiredReadPermission
            ) == PackageManager.PERMISSION_GRANTED

            if (hasPermission) {
                launchPhotoPicker()
            } else {
                permissionLauncher.launch(requiredReadPermission)
            }
        }

        binding.etWatermarkText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                config = config.copy(text = s?.toString() ?: "")
                binding.previewView.updateConfig(config)
            }
        })

        binding.sliderOpacity.addOnChangeListener { _, value, _ ->
            val v = value.toInt()
            binding.tvOpacityValue.text = "$v%"
            config = config.copy(opacityPercent = v)
            binding.previewView.updateConfig(config)
        }

        binding.sliderAngle.addOnChangeListener { _, value, _ ->
            val v = value.toInt()
            binding.tvAngleValue.text = "$v°"
            config = config.copy(angleDeg = v.toFloat())
            binding.previewView.updateConfig(config)
        }

        binding.sliderRows.addOnChangeListener { _, value, _ ->
            val v = value.toInt()
            binding.tvRowsValue.text = "$v baris"
            config = config.copy(rows = v)
            binding.previewView.updateConfig(config)
        }

        binding.sliderFontScale.addOnChangeListener { _, value, _ ->
            val v = value.toInt()
            binding.tvFontScaleValue.text = "$v%"
            config = config.copy(fontScalePercent = v)
            binding.previewView.updateConfig(config)
        }

        val openColorPicker = View.OnClickListener {
            ColorPickerDialog.show(this, config.colorRgb) { chosenColor ->
                config = config.copy(colorRgb = chosenColor)
                updateColorSwatchUI(chosenColor)
                binding.previewView.updateConfig(config)
            }
        }
        binding.btnPickColor.setOnClickListener(openColorPicker)
        binding.viewColorSwatch.setOnClickListener(openColorPicker)

        binding.btnExport.setOnClickListener { exportPhoto() }
    }

    private fun launchPhotoPicker() {
        try {
            if (ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(this)) {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            } else {
                legacyPickerLauncher.launch("image/*")
            }
        } catch (_: Exception) {
            legacyPickerLauncher.launch("image/*")
        }
    }

    private fun updateColorSwatchUI(color: Int) {
        val bg = binding.viewColorSwatch.background as? GradientDrawable
        bg?.setColor(color)
        binding.tvColorHex.text = String.format("#%06X", 0xFFFFFF and color)
    }

    private fun loadPreview(uri: Uri) {
        lifecycleScope.launch {
            try {
                val previewBmp = withContext(Dispatchers.IO) {
                    ExportHelper.decodeSampledBitmap(this@MainActivity, uri, maxSidePx = 1280)
                }
                if (previewBmp != null) {
                    binding.previewView.setImage(previewBmp)
                    binding.tvPreviewHint.visibility = View.GONE
                    binding.btnPickPhoto.setText(R.string.btn_change_photo)
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        "Gagal membaca foto (format tidak didukung / file kosong)",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    "Gagal membaca foto: ${e.javaClass.simpleName}: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun exportPhoto() {
        val uri = selectedPhotoUri
        if (uri == null) {
            Toast.makeText(this, R.string.pick_photo_first, Toast.LENGTH_SHORT).show()
            return
        }
        if (config.text.trim().isEmpty()) {
            Toast.makeText(this, R.string.empty_text_warning, Toast.LENGTH_SHORT).show()
            return
        }

        binding.btnExport.isEnabled = false
        lifecycleScope.launch {
            try {
                val savedName = withContext(Dispatchers.IO) {
                    val full = ExportHelper.decodeSampledBitmap(
                        this@MainActivity,
                        uri,
                        maxSidePx = selectedResolution.maxSidePx
                    ) ?: throw IllegalStateException("Gagal memuat resolusi asli")

                    val rendered = WatermarkRenderer.renderToBitmap(full, config, selectedResolution)
                    if (rendered !== full) full.recycle()

                    val name = ExportHelper.saveToGallery(this@MainActivity, rendered, selectedFormat)
                    rendered.recycle()
                    name
                }
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.export_success, savedName),
                    Toast.LENGTH_LONG
                ).show()
            } catch (e: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.export_error, e.message ?: "unknown"),
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                binding.btnExport.isEnabled = true
            }
        }
    }
}
