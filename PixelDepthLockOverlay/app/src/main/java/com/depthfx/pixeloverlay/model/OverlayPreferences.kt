package com.depthfx.pixeloverlay.model

import android.content.Context
import android.content.SharedPreferences

class OverlayPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("DepthFX_Prefs", Context.MODE_PRIVATE)

    var clockFontWeight: Int
        get() = prefs.getInt("clock_weight", 700)
        set(value) = prefs.edit().putInt("clock_weight", value).apply()

    var textStretchFactor: Float
        get() = prefs.getFloat("clock_stretch", 1.7f)
        set(value) = prefs.edit().putFloat("clock_stretch", value).apply()

    var clockScale: Float
        get() = prefs.getFloat("clock_scale", 1.0f)
        set(value) = prefs.edit().putFloat("clock_scale", value).apply()

    var clockColorHex: String
        get() = prefs.getString("clock_color", "#E5E9F0") ?: "#E5E9F0"
        set(value) = prefs.edit().putString("clock_color", value).apply()

    var customImageUri: String?
        get() = prefs.getString("custom_img_uri", null)
        set(value) = prefs.edit().putString("custom_img_uri", value).apply()

    var isServiceActive: Boolean
        get() = prefs.getBoolean("service_active", false)
        set(value) = prefs.edit().putBoolean("service_active", value).apply()
}
