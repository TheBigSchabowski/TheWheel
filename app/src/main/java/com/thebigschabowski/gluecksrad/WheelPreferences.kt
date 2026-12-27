package com.thebigschabowski.gluecksrad

import android.content.Context

object WheelPreferences {
    private const val PREFS_NAME = "gluecksrad_prefs"
    private const val KEY_LABEL_PREFIX = "segment_label_"
    private const val KEY_THEME_ID = "selected_theme_id"
    private const val KEY_SOUND_ENABLED = "sound_enabled"
    private const val KEY_SHOW_CAPTION = "show_result_caption"

    fun loadLabels(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaults = WheelSegment.defaultLabels()
        return List(WheelSegment.COUNT) { idx ->
            val saved = prefs.getString("$KEY_LABEL_PREFIX$idx", null)
            if (saved.isNullOrBlank()) defaults[idx] else saved
        }
    }

    fun saveLabels(context: Context, labels: List<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for (idx in 0 until WheelSegment.COUNT) {
            val value = labels.getOrNull(idx)?.trim().orEmpty()
            if (value.isNotEmpty()) {
                editor.putString("$KEY_LABEL_PREFIX$idx", value)
            } else {
                editor.remove("$KEY_LABEL_PREFIX$idx")
            }
        }
        editor.apply()
    }

    fun loadTheme(context: Context): WheelTheme {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WheelTheme.fromId(prefs.getString(KEY_THEME_ID, null))
    }

    fun saveTheme(context: Context, theme: WheelTheme) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_THEME_ID, theme.id).apply()
    }

    fun loadSoundEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SOUND_ENABLED, true)
    }

    fun saveSoundEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
    }

    fun loadShowCaption(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SHOW_CAPTION, false)
    }

    fun saveShowCaption(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SHOW_CAPTION, enabled).apply()
    }
}

/**
 * Splits a multi-line editable label into a primary title and an optional
 * parenthesized subtitle (e.g. "BLINDFOLDED\n(2 MIN)" -> "BLINDFOLDED" to "(2 MIN)").
 */
fun splitLabelForResult(rawLabel: String): Pair<String, String?> {
    val lines = rawLabel
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (lines.isEmpty()) return "" to null
    val last = lines.last()
    return if (lines.size >= 2 && last.startsWith("(") && last.endsWith(")")) {
        lines.dropLast(1).joinToString(" ") to last
    } else {
        lines.joinToString("\n") to null
    }
}
