package com.depthfx.pixeloverlay.ml

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.nio.FloatBuffer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object MLKitSubjectSegmenter {

    private const val TAG = "MLKitSegmenter"

    private val options = SubjectSegmenterOptions.Builder()
        .enableForegroundConfidenceMask()
        .enableForegroundBitmap()
        .build()

    private val segmenter = SubjectSegmentation.getClient(options)

    suspend fun extractForeground(inputBitmap: Bitmap): Bitmap = suspendCancellableCoroutine { continuation ->
        val inputImage = InputImage.fromBitmap(inputBitmap, 0)
        Log.d(TAG, "Starting on-device subject segmentation processing...")

        segmenter.process(inputImage)
            .addOnSuccessListener { result ->
                val foregroundBitmap = result.foregroundBitmap
                val confidenceMask = result.foregroundConfidenceMask

                if (confidenceMask != null) {
                    val refinedBitmap = generateHighFidelityMatte(inputBitmap, confidenceMask)
                    continuation.resume(refinedBitmap)
                } else if (foregroundBitmap != null) {
                    continuation.resume(foregroundBitmap)
                } else {
                    continuation.resumeWithException(IllegalStateException("ML Kit returned null segmentation result."))
                }
            }
            .addOnFailureListener { exception ->
                Log.e(TAG, "Segmentation failed: \${exception.message}", exception)
                continuation.resumeWithException(exception)
            }
    }

    private fun generateHighFidelityMatte(original: Bitmap, maskBuffer: FloatBuffer): Bitmap {
        val width = original.width
        val height = original.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height)
        original.getPixels(pixels, 0, width, 0, 0, width, height)

        maskBuffer.rewind()
        for (i in 0 until width * height) {
            val confidence = maskBuffer.get()
            // Clean alpha cutout to preserve punchy 3D depth effect
            val alpha = if (confidence < 0.15f) 0 else ((confidence * 255.0f).toInt().coerceIn(0, 255))
            
            val origPixel = pixels[i]
            pixels[i] = Color.argb(alpha, Color.red(origPixel), Color.green(origPixel), Color.blue(origPixel))
        }
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        return output
    }
}
