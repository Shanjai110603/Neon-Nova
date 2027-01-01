package org.nextgen.launcher.features.accessibility

import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager as AndroidAccessibilityManager

/**
 * Accessibility engine ensuring TalkBack screen-reader fidelity,
 * large touch targets (min 48dp), high-contrast modes, and reduced motion.
 */
class AccessibilityManager(private val context: Context) {

    private val androidAccessibility: AndroidAccessibilityManager? =
        context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AndroidAccessibilityManager

    val isTalkBackEnabled: Boolean
        get() = androidAccessibility?.isTouchExplorationEnabled ?: false

    val isHighTextContrastEnabled: Boolean
        get() = try {
            val field = androidAccessibility?.javaClass?.getMethod("isHighTextContrastEnabled")
            (field?.invoke(androidAccessibility) as? Boolean) ?: false
        } catch (_: Exception) {
            false
        }

    /**
     * Checks if OS reduced motion or transition animation scale is 0.
     */
    fun isReducedMotionPreferred(): Boolean {
        return try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.TRANSITION_ANIMATION_SCALE,
                1.0f
            )
            scale == 0f
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Builds descriptive TalkBack content description for workspace icons and items.
     */
    fun buildContentDescription(label: String, type: String, row: Int, col: Int): String {
        return "$label, $type. Positioned at row $row, column $col. Double tap to open, double tap and hold to move."
    }
}
