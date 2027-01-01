package org.nextgen.launcher.features.icons

import android.graphics.Path
import android.graphics.RectF
import org.nextgen.launcher.features.themes.IconShape

/**
 * Generates geometric clipping paths for custom adaptive icon shapes.
 */
object ShapeUtils {

    fun createShapePath(shape: IconShape, width: Float, height: Float): Path {
        val path = Path()
        val rect = RectF(0f, 0f, width, height)

        when (shape) {
            IconShape.CIRCLE -> {
                path.addOval(rect, Path.Direction.CW)
            }
            IconShape.ROUNDED_SQUARE -> {
                val radius = width * 0.22f
                path.addRoundRect(rect, radius, radius, Path.Direction.CW)
            }
            IconShape.SQUIRCLE -> {
                // Approximate superellipse / squircle
                val r = width / 2f
                val c = width * 0.12f
                path.moveTo(r, 0f)
                path.cubicTo(width - c, 0f, width, c, width, r)
                path.cubicTo(width, height - c, width - c, height, r, height)
                path.cubicTo(c, height, 0f, height - c, 0f, r)
                path.cubicTo(0f, c, c, 0f, r, 0f)
                path.close()
            }
            IconShape.TEARDROP -> {
                val r = width * 0.28f
                val radii = floatArrayOf(
                    r, r, // Top-left
                    r, r, // Top-right
                    width * 0.48f, height * 0.48f, // Bottom-right teardrop point
                    r, r  // Bottom-left
                )
                path.addRoundRect(rect, radii, Path.Direction.CW)
            }
            IconShape.HEXAGON -> {
                val cx = width / 2f
                val cy = height / 2f
                val side = width / 2f
                val h = (Math.sqrt(3.0) / 2.0 * side).toFloat()

                path.moveTo(cx, cy - side)
                path.lineTo(cx + h, cy - side / 2f)
                path.lineTo(cx + h, cy + side / 2f)
                path.lineTo(cx, cy + side)
                path.lineTo(cx - h, cy + side / 2f)
                path.lineTo(cx - h, cy - side / 2f)
                path.close()
            }
        }
        return path
    }
}
