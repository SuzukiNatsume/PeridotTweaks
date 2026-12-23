package com.suzuki.leicacamerahook

import android.content.SharedPreferences

object Config {
    const val PREFS_NAME = "leica_camera_hook"

    const val KEY_ENABLED = "enabled"
    const val KEY_STACKED_SIGNAL = "stacked_signal_enabled"
    const val KEY_VISUAL_EFFECTS = "visual_effects_enabled"
    const val KEY_BATTERY_DETAILS = "battery_details_enabled"
    const val KEY_RECORDER_120 = "recorder_120_enabled"
    const val KEY_LEICA_WATERMARK = "leica_watermark"
    const val KEY_LEICA_THEME = "leica_theme"
    const val KEY_LEICA_SHUTTER_AND_CV = "leica_shutter_and_cv"
    const val KEY_FORCE_LEICA_TOP_ICON = "force_leica_top_icon"
    const val KEY_LEICA_CLOUD_FILTER = "leica_cloud_filter"
    const val KEY_LAB_OPTIONS = "lab_options"

    // Flagship Leica & creative modes
    const val KEY_LEGENDARY_MODE = "legendary_mode"
    const val KEY_STREET_MODE = "street_mode"
    const val KEY_POLAROID_MODE = "polaroid_mode"
    const val KEY_CLONE_MODE = "clone_mode"
    const val KEY_CUSTOM_LUT = "custom_lut"
    const val KEY_PHOTO_MANUAL_FOCUS = "photo_manual_focus"
    const val KEY_UNLOCK_VIDEO_FILTER_LIMIT = "unlock_video_filter_limit"
    const val KEY_HIDE_BROKEN_VIDEO_FILTERS = "hide_broken_video_filters"
    const val KEY_CINEMATIC_MODE = "cinematic_mode"
    const val KEY_CINEMASTER_MODE = "cinemaster_mode"
    const val KEY_PREVIEW_10BIT = "preview_10bit"

    fun isEnabled(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_ENABLED, true) ?: true

    @JvmStatic
    fun isStackedSignal(prefs: SharedPreferences?): Boolean =
        isEnabled(prefs) && (prefs?.getBoolean(KEY_STACKED_SIGNAL, true) ?: true)

    @JvmStatic
    fun isVisualEffects(prefs: SharedPreferences?): Boolean =
        isEnabled(prefs) && (prefs?.getBoolean(KEY_VISUAL_EFFECTS, true) ?: true)

    @JvmStatic
    fun isBatteryDetails(prefs: SharedPreferences?): Boolean =
        isEnabled(prefs) && (prefs?.getBoolean(KEY_BATTERY_DETAILS, true) ?: true)

    @JvmStatic
    fun isRecorder120(prefs: SharedPreferences?): Boolean =
        isEnabled(prefs) && (prefs?.getBoolean(KEY_RECORDER_120, true) ?: true)

    fun isLeicaWatermark(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_LEICA_WATERMARK, true) ?: true

    fun isLeicaTheme(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_LEICA_THEME, true) ?: true

    fun isLeicaShutterAndCv(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_LEICA_SHUTTER_AND_CV, true) ?: true

    fun isForceLeicaTopIcon(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_FORCE_LEICA_TOP_ICON, true) ?: true

    fun isLeicaCloudFilter(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_LEICA_CLOUD_FILTER, true) ?: true

    fun isLabOptions(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_LAB_OPTIONS, true) ?: true

    fun isLegendaryMode(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_LEGENDARY_MODE, false) ?: false

    fun isStreetMode(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_STREET_MODE, true) ?: true

    fun isPolaroidMode(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_POLAROID_MODE, false) ?: false

    fun isCloneMode(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_CLONE_MODE, false) ?: false

    fun isCustomLut(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_CUSTOM_LUT, true) ?: true

    fun isPhotoManualFocus(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_PHOTO_MANUAL_FOCUS, true) ?: true

    fun isUnlockVideoFilterLimit(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_UNLOCK_VIDEO_FILTER_LIMIT, true) ?: true

    fun isHideBrokenVideoFilters(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_HIDE_BROKEN_VIDEO_FILTERS, true) ?: true

    fun isCinematicMode(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_CINEMATIC_MODE, false) ?: false

    fun isCinemasterMode(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_CINEMASTER_MODE, false) ?: false

    fun isPreview10Bit(prefs: SharedPreferences?): Boolean =
        prefs?.getBoolean(KEY_PREVIEW_10BIT, false) ?: false
}
