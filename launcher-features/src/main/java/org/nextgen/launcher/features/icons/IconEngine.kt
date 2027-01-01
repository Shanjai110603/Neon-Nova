package org.nextgen.launcher.features.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.features.themes.IconShape

/**
 * Production Icon Engine managing adaptive icon masking, icon pack resolution,
 * and themed monochrome icon transformations.
 */
class IconEngine(
    private val context: Context,
    private val iconPackLoader: IconPackLoader = IconPackLoader(context)
) {
    private var activePackPackage: String = ""
    private var activePackMapping: Map<String, String> = emptyMap()
    private val customIconCache = mutableMapOf<String, Drawable>()

    fun setIconPack(packPackage: String) {
        activePackPackage = packPackage
        activePackMapping = if (packPackage.isNotBlank()) {
            iconPackLoader.loadIconPackMapping(packPackage)
        } else {
            emptyMap()
        }
    }

    /**
     * Resolves the app icon taking into account:
     * 1. Per-app manual icon overrides
     * 2. Active third-party icon pack
     * 3. Adaptive icon shape clipping
     */
    fun getProcessedIcon(app: AppInfo, shape: IconShape, sizePx: Int): Drawable {
        // 1. Check custom override
        customIconCache[app.id]?.let { return it }

        // 2. Check active icon pack
        if (activePackPackage.isNotBlank()) {
            val componentKey = "${app.packageName}/${app.activityName}"
            val drawableName = activePackMapping[componentKey] ?: activePackMapping[app.packageName]
            if (drawableName != null) {
                val packDrawable = iconPackLoader.loadDrawableFromPack(activePackPackage, drawableName)
                if (packDrawable != null) return packDrawable
            }
        }

        // 3. Render base icon with custom shape masking
        val baseDrawable = app.icon ?: context.packageManager.defaultActivityIcon
        return maskIconToShape(baseDrawable, shape, sizePx)
    }

    /**
     * Generates a modern Material You themed monochrome icon with primary tint.
     */
    fun createMonochromeThemedIcon(
        drawable: Drawable,
        tintColor: Int,
        backgroundColor: Int,
        shape: IconShape,
        sizePx: Int
    ): Drawable {
        val outputBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outputBitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Draw shaped background
        val path = ShapeUtils.createShapePath(shape, sizePx.toFloat(), sizePx.toFloat())
        paint.color = backgroundColor
        paint.style = Paint.Style.FILL
        canvas.drawPath(path, paint)

        // Render grayscale filtered foreground icon
        val innerSize = (sizePx * 0.60f).toInt()
        val offset = (sizePx - innerSize) / 2
        val iconBitmap = drawableToBitmap(drawable, innerSize, innerSize)

        // Apply grayscale color matrix
        val matrix = ColorMatrix()
        matrix.setSaturation(0f)
        val filter = ColorMatrixColorFilter(matrix)
        paint.colorFilter = filter

        canvas.drawBitmap(iconBitmap, offset.toFloat(), offset.toFloat(), paint)

        // Apply primary color tint using Screen / SRC_ATOP mode
        paint.colorFilter = null
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        paint.color = tintColor
        canvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), paint)

        return BitmapDrawable(context.resources, outputBitmap)
    }

    private fun maskIconToShape(drawable: Drawable, shape: IconShape, sizePx: Int): Drawable {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            // Adaptive icons have built-in foreground & background layers
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val path = ShapeUtils.createShapePath(shape, sizePx.toFloat(), sizePx.toFloat())

            canvas.clipPath(path)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            return BitmapDrawable(context.resources, bitmap)
        }

        // Standard legacy drawable: clip to shape
        val srcBitmap = drawableToBitmap(drawable, sizePx, sizePx)
        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val path = ShapeUtils.createShapePath(shape, sizePx.toFloat(), sizePx.toFloat())
        canvas.drawPath(path, paint)

        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(srcBitmap, 0f, 0f, paint)

        return BitmapDrawable(context.resources, output)
    }

    private fun drawableToBitmap(drawable: Drawable, width: Int, height: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, width, height, true)
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
