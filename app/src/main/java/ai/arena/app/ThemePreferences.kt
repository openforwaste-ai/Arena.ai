package ai.arena.app

import android.content.Context
import android.graphics.Color
import java.util.Locale

/** Persistent theme choices shared by the WebView and Settings screens. */
internal object ThemePreferences {
    const val FILE_NAME = "arena_theme"
    const val KEY_MODE = "theme_mode"
    const val KEY_CUSTOM_COLOR = "custom_color"

    const val MODE_CURRENT = "current"
    const val MODE_SYSTEM = "system"
    const val MODE_LIGHT = "light"
    const val MODE_DARK = "dark"
    const val MODE_CUSTOM = "custom"

    private const val LEGACY_COLOR_KEY = "background_color"

    val MODES = listOf(
        MODE_CURRENT,
        MODE_SYSTEM,
        MODE_LIGHT,
        MODE_DARK,
        MODE_CUSTOM,
    )

    fun mode(context: Context): String {
        return try {
            val value: String? = preferences(context).getString(KEY_MODE, MODE_CURRENT)
            if (value != null && value in MODES) value else MODE_CURRENT
        } catch (_: Exception) {
            MODE_CURRENT
        }
    }

    fun customColor(context: Context): Int {
        val color = try {
            val preferences = preferences(context)
            if (preferences.contains(KEY_CUSTOM_COLOR)) {
                preferences.getInt(KEY_CUSTOM_COLOR, Color.WHITE)
            } else {
                // Read the previous picker's value without activating it automatically.
                preferences.getInt(LEGACY_COLOR_KEY, Color.WHITE)
            }
        } catch (_: Exception) {
            Color.WHITE
        }
        return Color.rgb(Color.red(color), Color.green(color), Color.blue(color))
    }

    fun save(context: Context, mode: String, color: Int) {
        val safeMode = if (mode in MODES) mode else MODE_CURRENT
        val safeColor = Color.rgb(Color.red(color), Color.green(color), Color.blue(color))
        preferences(context)
            .edit()
            .putString(KEY_MODE, safeMode)
            .putInt(KEY_CUSTOM_COLOR, safeColor)
            .apply()
    }

    fun formatHex(color: Int): String =
        String.format(Locale.ROOT, "#%06X", color and 0xFFFFFF)

    fun parseHex(value: String): Int? {
        val hex = value.trim().removePrefix("#")
        if (hex.length != 6 || hex.any {
                it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F'
            }
        ) {
            return null
        }
        return try {
            val rgb = hex.toInt(16)
            Color.rgb((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
        } catch (_: NumberFormatException) {
            null
        }
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
}
