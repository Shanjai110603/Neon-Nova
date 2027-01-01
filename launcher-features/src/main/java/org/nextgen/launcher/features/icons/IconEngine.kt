package org.nextgen.launcher.features.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import android.widget.ImageView
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.features.themes.IconShape

/**
 * Renders app icons in the chosen shape off the main thread and caches the results.
 */
class IconEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val renderDispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    private data class Key(val appId: String, val source: Int, val shape: IconShape, val size: Int)

    private val cache = object : LruCache<Key, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: Key, value: Bitmap) = value.allocationByteCount
    }

    /** Shows the icon at once when cached, otherwise as soon as it is rendered. Safe for recycled views. */
    fun loadInto(view: ImageView, app: AppInfo, shape: IconShape, sizePx: Int) {
        // The source drawable changes whenever an app update reloads the catalog, which refreshes the entry.
        val key = Key(app.id, System.identityHashCode(app.icon), shape, sizePx)
        view.clearColorFilter()
        view.tag = key
        cache.get(key)?.let {
            view.setImageBitmap(it)
            return
        }
        view.setImageDrawable(null)
        scope.launch {
            val bitmap = withContext(renderDispatcher) { render(app, shape, sizePx) }
            cache.put(key, bitmap)
            if (view.tag == key) view.setImageBitmap(bitmap)
        }
    }

    fun render(app: AppInfo, shape: IconShape, sizePx: Int): Bitmap {
        val drawable = app.icon ?: context.packageManager.defaultActivityIcon
        // Drawables keep mutable bounds, so one instance must not be drawn from two threads at once.
        val shaped = synchronized(drawable) { drawShaped(drawable, shape, sizePx) }
        val user = app.userHandle
        if (!app.isWorkProfile || user == null) return shaped
        val badged = context.packageManager.getUserBadgedIcon(BitmapDrawable(context.resources, shaped), user)
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).also { badged.drawOn(Canvas(it), 0, sizePx) }
    }

    private fun drawShaped(drawable: Drawable, shape: IconShape, size: Int): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawPath(ShapeUtils.createShapePath(shape, size.toFloat(), size.toFloat()), paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)

        val content = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val contentCanvas = Canvas(content)
        if (drawable is AdaptiveIconDrawable) {
            // Layers are 108dp for a 72dp visible area. Drawing them directly replaces the system mask with ours.
            val bleed = size / 4
            drawable.background?.drawOn(contentCanvas, -bleed, size + bleed)
            drawable.foreground?.drawOn(contentCanvas, -bleed, size + bleed)
        } else {
            drawable.drawOn(contentCanvas, 0, size)
        }
        canvas.drawBitmap(content, 0f, 0f, paint)
        content.recycle()
        return output
    }

    private fun Drawable.drawOn(canvas: Canvas, start: Int, end: Int) {
        setBounds(start, start, end, end)
        draw(canvas)
    }
}
