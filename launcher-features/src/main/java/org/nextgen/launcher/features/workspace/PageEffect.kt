package org.nextgen.launcher.features.workspace

import kotlin.math.abs

/** How pages move while swiping. */
enum class PageEffect(val title: String) {
    SLIDE("Slide"),
    FADE("Fade"),
    ZOOM("Zoom"),
    STACK("Stack"),
    CUBE("Cube");

    /** @param shift sideways move in page widths, added to normal scrolling */
    data class Pose(val alpha: Float = 1f, val scale: Float = 1f, val shift: Float = 0f, val rotation: Float = 0f)

    /** @param offset distance from the centre in pages: 0 is fully shown, -1 is one page to the left */
    fun pose(offset: Float): Pose {
        val o = offset.coerceIn(-1f, 1f)
        val distance = abs(o)
        return when (this) {
            SLIDE -> Pose()
            FADE -> Pose(alpha = 1f - distance, shift = -o)
            ZOOM -> Pose(alpha = 1f - distance * 0.6f, scale = 1f - distance * 0.25f)
            STACK -> if (o <= 0f) Pose() else Pose(alpha = 1f - o, scale = 1f - o * 0.25f, shift = -o)
            CUBE -> Pose(alpha = if (distance == 1f) 0f else 1f, rotation = o * 90f)
        }
    }

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: SLIDE
    }
}
