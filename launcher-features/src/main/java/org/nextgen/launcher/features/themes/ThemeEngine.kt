package org.nextgen.launcher.features.themes

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import androidx.core.graphics.ColorUtils
import org.nextgen.launcher.features.profiles.ContextualProfile
import org.nextgen.launcher.features.profiles.DefaultProfiles

/**
 * Turns the chosen theme into concrete colours.
 */
class ThemeEngine(private val context: Context) {

    /** Profiles other than Personal bring their own theme; Personal uses the user's choice. */
    fun resolve(modeName: String, profile: ContextualProfile, systemDark: Boolean): ThemeTokens {
        if (profile != DefaultProfiles.PERSONAL) {
            return ThemePresets.ALL_PRESETS.first { it.id == profile.themePresetId }
        }
        return when (ThemeMode.entries.firstOrNull { it.name == modeName } ?: ThemeMode.WALLPAPER) {
            ThemeMode.WALLPAPER -> wallpaperTheme(systemDark)
            ThemeMode.AUTO -> if (systemDark) ThemePresets.MIDNIGHT else ThemePresets.NORDIC_LIGHT
            ThemeMode.LIGHT -> ThemePresets.NORDIC_LIGHT
            ThemeMode.DARK -> ThemePresets.MIDNIGHT
            ThemeMode.AMOLED_BLACK -> ThemePresets.AMOLED_STEALTH
            ThemeMode.NEON -> ThemePresets.NEON_CYBER
        }
    }

    private fun wallpaperTheme(dark: Boolean): ThemeTokens {
        val base = if (dark) ThemePresets.MIDNIGHT else ThemePresets.NORDIC_LIGHT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            fun color(id: Int) = context.getColor(id)
            return if (dark) {
                tokens(
                    false, color(android.R.color.system_neutral1_900), color(android.R.color.system_neutral1_800),
                    color(android.R.color.system_neutral2_700), color(android.R.color.system_accent1_200),
                    color(android.R.color.system_accent1_800), color(android.R.color.system_accent3_200),
                    color(android.R.color.system_neutral1_50), color(android.R.color.system_neutral2_300)
                )
            } else {
                tokens(
                    true, color(android.R.color.system_neutral1_50), color(android.R.color.system_neutral1_10),
                    color(android.R.color.system_neutral2_100), color(android.R.color.system_accent1_600),
                    color(android.R.color.system_accent1_0), color(android.R.color.system_accent3_600),
                    color(android.R.color.system_neutral1_900), color(android.R.color.system_neutral2_700)
                )
            }
        }
        val seed = wallpaperSeed() ?: return base
        return fromSeed(seed, dark)
    }

    private fun wallpaperSeed(): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
        return try {
            WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
        } catch (_: Exception) {
            null // some vendors throw for live wallpapers
        }
    }

    companion object {
        /** Builds a readable palette around one wallpaper colour. */
        fun fromSeed(seed: Int, dark: Boolean): ThemeTokens {
            val hsl = FloatArray(3).also { ColorUtils.colorToHSL(seed, it) }
            val hue = hsl[0]
            val vivid = hsl[1].coerceAtMost(0.7f)
            fun tone(saturation: Float, lightness: Float, h: Float = hue) =
                ColorUtils.HSLToColor(floatArrayOf(h % 360f, saturation, lightness))
            val muted = vivid * 0.25f
            return if (dark) {
                tokens(
                    false, tone(muted, 0.08f), tone(muted, 0.12f), tone(muted, 0.19f), tone(vivid, 0.75f),
                    tone(vivid, 0.15f), tone(vivid, 0.75f, hue + 40f), tone(muted, 0.95f), tone(muted, 0.72f)
                )
            } else {
                tokens(
                    true, tone(muted, 0.96f), tone(muted, 0.99f), tone(muted, 0.90f), tone(vivid, 0.35f),
                    Color.WHITE, tone(vivid, 0.35f, hue + 40f), tone(muted, 0.10f), tone(muted, 0.35f)
                )
            }
        }

        private fun tokens(
            light: Boolean, background: Int, surface: Int, surfaceVariant: Int, primary: Int,
            onPrimary: Int, accent: Int, text: Int, textSecondary: Int
        ) = ThemeTokens(
            id = "wallpaper",
            name = "Wallpaper",
            isLight = light,
            background = background,
            surface = surface,
            surfaceVariant = surfaceVariant,
            primary = primary,
            onPrimary = onPrimary,
            accent = accent,
            textPrimary = text,
            textSecondary = textSecondary,
            dockBackground = ColorUtils.setAlphaComponent(surface, 0x70),
            cardBorder = ColorUtils.setAlphaComponent(text, 0x22)
        )
    }
}
