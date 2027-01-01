package org.nextgen.launcher.features.themes

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.nextgen.launcher.core.data.PreferencesManager

/**
 * Advanced theme engine providing Monet dynamic wallpaper extraction,
 * AMOLED black optimization, and custom color token generation.
 */
class ThemeEngine(
    private val context: Context,
    private val preferencesManager: PreferencesManager
) {
    private val _currentTheme = MutableStateFlow(ThemePresets.AMOLED_STEALTH)
    val currentTheme: StateFlow<ThemeTokens> = _currentTheme.asStateFlow()

    private val wallpaperManager: WallpaperManager? =
        context.getSystemService(Context.WALLPAPER_SERVICE) as? WallpaperManager

    fun applyPreset(preset: ThemeTokens) {
        _currentTheme.value = preset
    }

    fun applyCustomAccent(accentColor: Int, isAmoled: Boolean) {
        val base = if (isAmoled) ThemePresets.AMOLED_STEALTH else ThemePresets.MINIMAL_MONOCHROME
        val primary = computePrimaryFromAccent(accentColor)

        _currentTheme.value = base.copy(
            id = "custom_accent_${Integer.toHexString(accentColor)}",
            name = "Custom Accent",
            primary = primary,
            accent = accentColor,
            isAmoled = isAmoled
        )
    }

    /**
     * Extracts dominant colors from current system wallpaper to synthesize
     * dynamic Monet tokens.
     */
    fun extractWallpaperColors(): ThemeTokens? {
        return try {
            val drawable = wallpaperManager?.drawable as? BitmapDrawable ?: return null
            val bitmap = drawable.bitmap ?: return null

            // Downsample for instant color analysis
            val sampled = Bitmap.createScaledBitmap(bitmap, 64, 64, false)
            val dominantColor = calculateDominantColor(sampled)

            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(dominantColor, hsl)

            // Primary: High saturation, balanced lightness
            hsl[1] = 0.75f
            hsl[2] = 0.55f
            val primary = ColorUtils.HSLToColor(hsl)

            // Accent: Shift hue by 30 degrees for harmonious analog color
            hsl[0] = (hsl[0] + 30f) % 360f
            hsl[1] = 0.85f
            hsl[2] = 0.65f
            val accent = ColorUtils.HSLToColor(hsl)

            ThemeTokens(
                id = "dynamic_monet",
                name = "Dynamic Wallpaper",
                mode = ThemeMode.DARK,
                background = Color.parseColor("#0F1115"),
                surface = Color.parseColor("#171A20"),
                surfaceVariant = Color.parseColor("#222630"),
                primary = primary,
                onPrimary = Color.WHITE,
                accent = accent,
                textPrimary = Color.parseColor("#F1F3F7"),
                textSecondary = Color.parseColor("#98A0B0"),
                dockBackground = Color.parseColor("#80171A20"),
                cardBorder = Color.parseColor("#2C3240"),
                isAmoled = false
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun calculateDominantColor(bitmap: Bitmap): Int {
        var redSum = 0L
        var greenSum = 0L
        var blueSum = 0L
        val pixelCount = bitmap.width * bitmap.height

        for (x in 0 until bitmap.width) {
            for (y in 0 until bitmap.height) {
                val color = bitmap.getPixel(x, y)
                redSum += Color.red(color)
                greenSum += Color.green(color)
                blueSum += Color.blue(color)
            }
        }

        return Color.rgb(
            (redSum / pixelCount).toInt(),
            (greenSum / pixelCount).toInt(),
            (blueSum / pixelCount).toInt()
        )
    }

    private fun computePrimaryFromAccent(accent: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(accent, hsl)
        hsl[2] = (hsl[2] * 0.85f).coerceIn(0.3f, 0.7f)
        return ColorUtils.HSLToColor(hsl)
    }
}
