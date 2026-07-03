package com.depthfx.pixeloverlay.view

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.view.View
import com.depthfx.pixeloverlay.ml.MLKitSubjectSegmenter
import com.depthfx.pixeloverlay.model.OverlayPreferences
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

class DepthOverlayView(context: Context) : View(context) {

    private var backgroundBitmap: Bitmap? = null
    private var foregroundBitmap: Bitmap? = null
    private val prefs = OverlayPreferences(context)
    private val viewScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val timeFormatter = SimpleDateFormat("h:mm", Locale.getDefault())
    private val dateFormatter = SimpleDateFormat("''EEE MMM d''", Locale.getDefault())

    private val baseTypeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)

    private val dateTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            letterSpacing = 0.04f
        }
        setShadowLayer(12f, 0f, 4f, Color.parseColor("#80000000"))
    }

    private val clockTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            letterSpacing = -0.03f
        }
        setShadowLayer(18f, 0f, 8f, Color.parseColor("#99000000"))
    }

    init {
        loadWallpapersAndSegment()
    }

    private fun loadWallpapersAndSegment() {
        viewScope.launch {
            try {
                val uriStr = prefs.customImageUri
                if (uriStr != null) {
                    val uri = Uri.parse(uriStr)
                    val bitmap = withContext(Dispatchers.IO) {
                        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                    }
                    backgroundBitmap = bitmap
                    invalidate()

                    // Trigger Google ML Kit to extract true object cutout PNG
                    val fg = MLKitSubjectSegmenter.extractForeground(bitmap)
                    foregroundBitmap = fg
                    invalidate()
                }
            } catch (e: Exception) {
                Log.e("DepthOverlayView", "Failed to load image: \${e.message}")
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val screenWidth = width.toFloat()
        val screenHeight = height.toFloat()
        if (screenWidth <= 0 || screenHeight <= 0) return

        canvas.drawColor(Color.BLACK)
        val destRect = RectF(0f, 0f, screenWidth, screenHeight)

        // LAYER 1: Background Bitmap
        backgroundBitmap?.let { bg ->
            canvas.drawBitmap(bg, null, destRect, null)
        }

        // Apply dynamic customizer properties
        val clockColor = try { Color.parseColor(prefs.clockColorHex) } catch (e: Exception) { Color.WHITE }
        val weight = prefs.clockFontWeight
        val stretch = prefs.textStretchFactor
        val scale = prefs.clockScale

        dateTextPaint.color = clockColor
        dateTextPaint.alpha = 224
        dateTextPaint.textSize = 55f * scale

        clockTextPaint.color = clockColor
        clockTextPaint.alpha = 224
        clockTextPaint.textSize = 270f * scale

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clockTextPaint.typeface = Typeface.create(baseTypeface, weight, false)
        } else {
            clockTextPaint.typeface = if (weight >= 700) Typeface.create("sans-serif-condensed", Typeface.BOLD)
                                      else Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        }

        val centerX = screenWidth / 2f
        val clockY = screenHeight * 0.28f
        val dateY = clockY - (clockTextPaint.textSize * 0.45f)

        // LAYER 2: Stretched iOS Flat-Topped Clock Stack
        canvas.drawText(dateFormatter.format(Date()), centerX, dateY, dateTextPaint)

        canvas.save()
        canvas.scale(1f, stretch, centerX, clockY)
        canvas.drawText(timeFormatter.format(Date()), centerX, clockY, clockTextPaint)
        canvas.restore()

        // LAYER 3: True Object Cutout PNG (Sits sharply in front of clock digits)
        foregroundBitmap?.let { fg ->
            canvas.drawBitmap(fg, null, destRect, null)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        viewScope.cancel()
    }
}
