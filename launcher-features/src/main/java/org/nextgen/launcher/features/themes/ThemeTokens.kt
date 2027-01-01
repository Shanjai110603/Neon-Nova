package org.nextgen.launcher.features.themes

import android.graphics.Color

/** Theme choices offered in settings. */
enum class ThemeMode(val title: String) {
    WALLPAPER("Wallpaper colours"),
    AUTO("Match system"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED_BLACK("Pure black"),
    NEON("Neon")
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
    val isLight: Boolean,
    val background: Int,
    val surface: Int,
    val surfaceVariant: Int,
    val primary: Int,
    val onPrimary: Int,
    val accent: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val dockBackground: Int,
    val cardBorder: Int
)

/**
 * Built-in Theme Presets.
 */
object ThemePresets {
    val AMOLED_STEALTH = ThemeTokens(
        id = "amoled_stealth",
        name = "AMOLED Stealth",
        isLight = false,
        background = Color.BLACK,
        surface = Color.parseColor("#0B0C0E"),
        surfaceVariant = Color.parseColor("#14161A"),
        primary = Color.parseColor("#4D88FF"),
        onPrimary = Color.WHITE,
        accent = Color.parseColor("#00E5FF"),
        textPrimary = Color.parseColor("#F5F7FA"),
        textSecondary = Color.parseColor("#8C93A0"),
        dockBackground = Color.parseColor("#99000000"),
        cardBorder = Color.parseColor("#1C1F26")
    )

    val NEON_CYBER = ThemeTokens(
        id = "neon_cyber",
        name = "Cyberpunk Neon",
        isLight = false,
        background = Color.parseColor("#0A0915"),
        surface = Color.parseColor("#131024"),
        surfaceVariant = Color.parseColor("#1F1B38"),
        primary = Color.parseColor("#FF007F"),
        onPrimary = Color.WHITE,
        accent = Color.parseColor("#00F0FF"),
        textPrimary = Color.parseColor("#F8F9FA"),
        textSecondary = Color.parseColor("#A6A2C2"),
        dockBackground = Color.parseColor("#66131024"),
        cardBorder = Color.parseColor("#342D5A")
    )

    val NORDIC_LIGHT = ThemeTokens(
        id = "nordic_light",
        name = "Nordic Light",
        isLight = true,
        background = Color.parseColor("#F4F6F9"),
        surface = Color.WHITE,
        surfaceVariant = Color.parseColor("#E9ECF2"),
        primary = Color.parseColor("#2563EB"),
        onPrimary = Color.WHITE,
        accent = Color.parseColor("#0EA5E9"),
        textPrimary = Color.parseColor("#1E293B"),
        textSecondary = Color.parseColor("#64748B"),
        dockBackground = Color.parseColor("#80FFFFFF"),
        cardBorder = Color.parseColor("#CBD5E1")
    )

    val MINIMAL_MONOCHROME = ThemeTokens(
        id = "minimal_monochrome",
        name = "Pure Monochrome",
        isLight = false,
        background = Color.parseColor("#121212"),
        surface = Color.parseColor("#1E1E1E"),
        surfaceVariant = Color.parseColor("#2A2A2A"),
        primary = Color.parseColor("#E0E0E0"),
        onPrimary = Color.BLACK,
        accent = Color.WHITE,
        textPrimary = Color.parseColor("#FAFAFA"),
        textSecondary = Color.parseColor("#9E9E9E"),
        dockBackground = Color.parseColor("#661E1E1E"),
        cardBorder = Color.parseColor("#333333")
    )

    val MIDNIGHT = ThemeTokens(
        id = "midnight",
        name = "Midnight",
        isLight = false,
        background = Color.parseColor("#101218"),
        surface = Color.parseColor("#191C24"),
        surfaceVariant = Color.parseColor("#262A35"),
        primary = Color.parseColor("#7DA6FF"),
        onPrimary = Color.parseColor("#0B1B3A"),
        accent = Color.parseColor("#5CE1E6"),
        textPrimary = Color.parseColor("#F1F3F7"),
        textSecondary = Color.parseColor("#A3AAB8"),
        dockBackground = Color.parseColor("#66191C24"),
        cardBorder = Color.parseColor("#2C3240")
    )

    val HIGH_CONTRAST = ThemeTokens(
        id = "high_contrast",
        name = "High Contrast",
        isLight = false,
        background = Color.BLACK,
        surface = Color.BLACK,
        surfaceVariant = Color.parseColor("#1F1F1F"),
        primary = Color.parseColor("#FFD60A"),
        onPrimary = Color.BLACK,
        accent = Color.parseColor("#FFD60A"),
        textPrimary = Color.WHITE,
        textSecondary = Color.parseColor("#E0E0E0"),
        dockBackground = Color.parseColor("#CC000000"),
        cardBorder = Color.WHITE
    )

    val ALL_PRESETS = listOf(AMOLED_STEALTH, NEON_CYBER, NORDIC_LIGHT, MINIMAL_MONOCHROME, MIDNIGHT, HIGH_CONTRAST)
}
