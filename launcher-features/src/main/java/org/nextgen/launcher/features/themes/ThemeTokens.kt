package org.nextgen.launcher.features.themes

import android.graphics.Color
import org.json.JSONObject

enum class ThemeMode(val title: String) {
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED_BLACK("AMOLED Pure Black"),
    AUTO("System Default")
}

enum class IconShape(val title: String) {
    CIRCLE("Circle"),
    ROUNDED_SQUARE("Rounded Square"),
    SQUIRCLE("Squircle"),
    TEARDROP("Teardrop"),
    HEXAGON("Hexagon")
}

data class ThemeTokens(
    val id: String,
    val name: String,
    val mode: ThemeMode,
    val background: Int,
    val surface: Int,
    val surfaceVariant: Int,
    val primary: Int,
    val onPrimary: Int,
    val accent: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val dockBackground: Int,
    val cardBorder: Int,
    val isAmoled: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("mode", mode.name)
        put("background", String.format("#%08X", background))
        put("surface", String.format("#%08X", surface))
        put("surfaceVariant", String.format("#%08X", surfaceVariant))
        put("primary", String.format("#%08X", primary))
        put("accent", String.format("#%08X", accent))
        put("isAmoled", isAmoled)
    }

    companion object {
        fun fromJson(json: JSONObject): ThemeTokens {
            val mode = try { ThemeMode.valueOf(json.optString("mode", "DARK")) } catch (_: Exception) { ThemeMode.DARK }
            val bg = Color.parseColor(json.optString("background", "#121316"))
            val surface = Color.parseColor(json.optString("surface", "#1A1C20"))
            val surfaceVariant = Color.parseColor(json.optString("surfaceVariant", "#26282E"))
            val primary = Color.parseColor(json.optString("primary", "#4D88FF"))
            val accent = Color.parseColor(json.optString("accent", "#00E5FF"))
            val isAmoled = json.optBoolean("isAmoled", false)

            return ThemeTokens(
                id = json.optString("id", "custom"),
                name = json.optString("name", "Custom Theme"),
                mode = mode,
                background = bg,
                surface = surface,
                surfaceVariant = surfaceVariant,
                primary = primary,
                onPrimary = Color.WHITE,
                accent = accent,
                textPrimary = Color.parseColor("#F0F2F5"),
                textSecondary = Color.parseColor("#9DA3AE"),
                dockBackground = if (isAmoled) Color.parseColor("#80000000") else Color.parseColor("#661A1C20"),
                cardBorder = Color.parseColor("#2A2E37"),
                isAmoled = isAmoled
            )
        }
    }
}

/**
 * Built-in Theme Presets.
 */
object ThemePresets {
    val AMOLED_STEALTH = ThemeTokens(
        id = "amoled_stealth",
        name = "AMOLED Stealth",
        mode = ThemeMode.AMOLED_BLACK,
        background = Color.BLACK,
        surface = Color.parseColor("#0B0C0E"),
        surfaceVariant = Color.parseColor("#14161A"),
        primary = Color.parseColor("#4D88FF"),
        onPrimary = Color.WHITE,
        accent = Color.parseColor("#00E5FF"),
        textPrimary = Color.parseColor("#F5F7FA"),
        textSecondary = Color.parseColor("#8C93A0"),
        dockBackground = Color.parseColor("#99000000"),
        cardBorder = Color.parseColor("#1C1F26"),
        isAmoled = true
    )

    val NEON_CYBER = ThemeTokens(
        id = "neon_cyber",
        name = "Cyberpunk Neon",
        mode = ThemeMode.DARK,
        background = Color.parseColor("#0A0915"),
        surface = Color.parseColor("#131024"),
        surfaceVariant = Color.parseColor("#1F1B38"),
        primary = Color.parseColor("#FF007F"),
        onPrimary = Color.WHITE,
        accent = Color.parseColor("#00F0FF"),
        textPrimary = Color.parseColor("#F8F9FA"),
        textSecondary = Color.parseColor("#A6A2C2"),
        dockBackground = Color.parseColor("#66131024"),
        cardBorder = Color.parseColor("#342D5A"),
        isAmoled = false
    )

    val NORDIC_LIGHT = ThemeTokens(
        id = "nordic_light",
        name = "Nordic Light",
        mode = ThemeMode.LIGHT,
        background = Color.parseColor("#F4F6F9"),
        surface = Color.WHITE,
        surfaceVariant = Color.parseColor("#E9ECF2"),
        primary = Color.parseColor("#2563EB"),
        onPrimary = Color.WHITE,
        accent = Color.parseColor("#0EA5E9"),
        textPrimary = Color.parseColor("#1E293B"),
        textSecondary = Color.parseColor("#64748B"),
        dockBackground = Color.parseColor("#80FFFFFF"),
        cardBorder = Color.parseColor("#CBD5E1"),
        isAmoled = false
    )

    val MINIMAL_MONOCHROME = ThemeTokens(
        id = "minimal_monochrome",
        name = "Pure Monochrome",
        mode = ThemeMode.DARK,
        background = Color.parseColor("#121212"),
        surface = Color.parseColor("#1E1E1E"),
        surfaceVariant = Color.parseColor("#2A2A2A"),
        primary = Color.parseColor("#E0E0E0"),
        onPrimary = Color.BLACK,
        accent = Color.WHITE,
        textPrimary = Color.parseColor("#FAFAFA"),
        textSecondary = Color.parseColor("#9E9E9E"),
        dockBackground = Color.parseColor("#661E1E1E"),
        cardBorder = Color.parseColor("#333333"),
        isAmoled = false
    )

    val ALL_PRESETS = listOf(AMOLED_STEALTH, NEON_CYBER, NORDIC_LIGHT, MINIMAL_MONOCHROME)
}
