package com.depthfx.pixeloverlay

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.depthfx.pixeloverlay.model.OverlayPreferences
import com.depthfx.pixeloverlay.service.DepthOverlayService

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: OverlayPreferences
    private lateinit var tvStatusTitle: TextView
    private lateinit var tvStatusDesc: TextView
    private lateinit var btnGrantPermission: Button
    private lateinit var btnSelectImage: Button
    private lateinit var btnStartService: Button
    private lateinit var btnStopService: Button

    private val imagePickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                // Some gallery apps don't support persistable permissions
            }
            prefs.customImageUri = uri.toString()
            Toast.makeText(this, "Photo loaded! ML Kit segmentation will run on wake up.", Toast.LENGTH_SHORT).show()
            updateUIStatus()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = OverlayPreferences(this)
        initViews()
        initSliders()
        setupListeners()
    }

    override fun onResume() {
        super.onResume()
        updateUIStatus()
    }

    private fun initViews() {
        tvStatusTitle = findViewById(R.id.tvStatusTitle)
        tvStatusDesc = findViewById(R.id.tvStatusDesc)
        btnGrantPermission = findViewById(R.id.btnGrantPermission)
        btnSelectImage = findViewById(R.id.btnSelectImage)
        btnStartService = findViewById(R.id.btnStartService)
        btnStopService = findViewById(R.id.btnStopService)
    }

    private fun initSliders() {
        val seekWeight = findViewById<SeekBar>(R.id.seekFontWeight)
        val tvWeightVal = findViewById<TextView>(R.id.tvWeightVal)
        seekWeight.progress = prefs.clockFontWeight - 100
        tvWeightVal.text = "\${prefs.clockFontWeight}"

        seekWeight.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val weight = (progress + 100).coerceIn(100, 900)
                prefs.clockFontWeight = weight
                tvWeightVal.text = "$weight"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        val seekStretch = findViewById<SeekBar>(R.id.seekStretch)
        val tvStretchVal = findViewById<TextView>(R.id.tvStretchVal)
        val currentStretch = prefs.textStretchFactor
        seekStretch.progress = ((currentStretch - 1.0f) * 10f).toInt().coerceIn(0, 15)
        tvStretchVal.text = String.format("%.1fx", currentStretch)

        seekStretch.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val stretch = 1.0f + (progress / 10f)
                prefs.textStretchFactor = stretch
                tvStretchVal.text = String.format("%.1fx", stretch)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        val seekSize = findViewById<SeekBar>(R.id.seekSize)
        val tvSizeVal = findViewById<TextView>(R.id.tvSizeVal)
        val currentScale = prefs.clockScale
        seekSize.progress = ((currentScale - 0.6f) * 100f).toInt().coerceIn(0, 90)
        tvSizeVal.text = "${(currentScale * 100).toInt()}%"

        seekSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val scale = 0.6f + (progress / 100f)
                prefs.clockScale = scale
                tvSizeVal.text = "${(scale * 100).toInt()}%"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    private fun setupListeners() {
        btnGrantPermission.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Toast.makeText(this, "Screen Overlay Permission Already Granted!", Toast.LENGTH_SHORT).show()
            }
        }

        btnSelectImage.setOnClickListener {
            imagePickerLauncher.launch("image/*")
        }

        btnStartService.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Please grant Screen Overlay permission first!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (prefs.customImageUri == null) {
                Toast.makeText(this, "Please select a custom photo first!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val serviceIntent = Intent(this, DepthOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            Toast.makeText(this, "Depth Lock Overlay Activated!", Toast.LENGTH_SHORT).show()
            updateUIStatus()
        }

        btnStopService.setOnClickListener {
            val serviceIntent = Intent(this, DepthOverlayService::class.java)
            stopService(serviceIntent)
            prefs.isServiceActive = false
            Toast.makeText(this, "Service Stopped", Toast.LENGTH_SHORT).show()
            updateUIStatus()
        }
    }

    private fun updateUIStatus() {
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasImage = prefs.customImageUri != null
        val isRunning = prefs.isServiceActive

        when {
            isRunning -> {
                tvStatusTitle.text = "Status: 🟢 Lock Screen Depth Active!"
                tvStatusDesc.text = "Turn off your Pixel 7a screen and wake it up to see the real iOS flat-top font & ML Kit cutout depth effect."
                btnStartService.isEnabled = false
                btnStopService.isEnabled = true
            }
            !hasOverlay -> {
                tvStatusTitle.text = "Status: 🟡 Permission Required"
                tvStatusDesc.text = "Click 'Grant Screen Overlay Permission' below to allow drawing on your Lock Screen."
                btnStartService.isEnabled = false
                btnStopService.isEnabled = false
            }
            !hasImage -> {
                tvStatusTitle.text = "Status: 🟡 Photo Required"
                tvStatusDesc.text = "Overlay permission granted! Now click 'Upload Custom Photo' to select your wallpaper."
                btnStartService.isEnabled = false
                btnStopService.isEnabled = false
            }
            else -> {
                tvStatusTitle.text = "Status: 🔵 Ready to Activate"
                tvStatusDesc.text = "All checks passed! Adjust font thickness/stretch above and click 'Activate Lock Screen Depth Effect'."
                btnStartService.isEnabled = true
                btnStopService.isEnabled = false
            }
        }
    }
}
