package org.nextgen.launcher.features.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import android.widget.ImageView
import androidx.core.content.ContextCompat
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.features.themes.IconShape

/** Two theme colours that replace an app's own. */
data class IconTint(val symbol: Int, val plate: Int)

data class IconStyle(val shape: IconShape, val tint: IconTint? = null)

/**
 * Renders app icons in the chosen shape off the main thread and caches the results.
 */
class IconEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val renderDispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    private data class Key(val appId: String, val source: Int, val style: IconStyle, val size: Int, val pack: String?, val custom: String?)

    private val packs = IconPackLoader(context)

    @Volatile
    private var pack: IconPack? = null

    private val cache = object : LruCache<Key, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: Key, value: Bitmap) = value.allocationByteCount
    }

    /** Switches icon packs. An empty or uninstalled package means no pack. */
    fun usePack(packageName: String) {
        if (packageName == pack?.packageName.orEmpty()) return
        pack = if (packageName.isEmpty()) null else packs.open(packageName)
    }

    fun installedPacks(): List<IconPackLoader.IconPackInfo> = packs.installedPacks()

    /** Shows the icon at once when cached, otherwise as soon as it is rendered. Safe for recycled views. */
    fun loadInto(view: ImageView, app: AppInfo, style: IconStyle, sizePx: Int) {
        // The source drawable changes whenever an app update reloads the catalog, which refreshes the entry.
        val activePack = pack
        val key = Key(app.id, System.identityHashCode(app.icon), style, sizePx, activePack?.packageName, app.customIconKey)
        view.clearColorFilter()
        view.tag = key
        cache.get(key)?.let {
            view.setImageBitmap(it)
            return
        }
        view.setImageDrawable(null)
        scope.launch {
            val bitmap = withContext(renderDispatcher) { render(app, style, sizePx, activePack) }
            cache.put(key, bitmap)
            if (view.tag == key) view.setImageBitmap(bitmap)
        }
    }

    private fun render(app: AppInfo, style: IconStyle, sizePx: Int, pack: IconPack?): Bitmap {
        app.customIconKey?.let(CustomIcon::decode)?.let { custom ->
            drawCustom(custom, style, sizePx)?.let { return withWorkBadge(it, app, sizePx) }
        }
        // Pack artwork already has its intended outline, so it is not cut to the chosen shape.
        pack?.iconFor(app.packageName, app.activityName)?.let { packIcon ->
            val plain = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            packIcon.drawOn(Canvas(plain), 0, sizePx)
            return withWorkBadge(plain, app, sizePx)
        }
        val drawable = app.icon ?: context.packageManager.defaultActivityIcon
        // Drawables keep mutable bounds, so one instance must not be drawn from two threads at once.
        val shaped = synchronized(drawable) {
            if (style.tint == null) drawShaped(drawable, style.shape, sizePx)
            else drawThemed(app, drawable, style.shape, style.tint, sizePx)
        }
        return withWorkBadge(shaped, app, sizePx)
    }

    /** Returns null when the picture is gone, e.g. because its pack was uninstalled. */
    private fun drawCustom(custom: CustomIcon, style: IconStyle, size: Int): Bitmap? = when (custom) {
        is CustomIcon.Pack -> openPack(custom.packageName)?.named(custom.drawable)?.let { picture ->
            Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { picture.drawOn(Canvas(it), 0, size) }
        }
        is CustomIcon.Image -> BitmapFactory.decodeFile(CustomIcon.file(context, custom).path)
            ?.let { drawShaped(BitmapDrawable(context.resources, it), style.shape, size) }
        is CustomIcon.Symbol -> AppGlyphs.named(custom.name)?.let { glyph ->
            val tint = style.tint ?: IconTint(Color.WHITE, 0xFF3A4A7A.toInt())
            drawGlyph(ContextCompat.getDrawable(context, glyph)!!, style.shape, tint, size)
        }
    }

    private val openedPacks = ConcurrentHashMap<String, IconPack>()

    fun openPack(packageName: String): IconPack? =
        openedPacks[packageName] ?: packs.open(packageName)?.also { openedPacks[packageName] = it }

    private fun drawGlyph(glyph: Drawable, shape: IconShape, tint: IconTint, size: Int): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawPath(
            ShapeUtils.createShapePath(shape, size.toFloat(), size.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint.plate }
        )
        glyph.mutate().apply { setTint(tint.symbol) }.drawOn(canvas, size / 4, size - size / 4)
        return output
    }

    private fun withWorkBadge(shaped: Bitmap, app: AppInfo, sizePx: Int): Bitmap {
        val user = app.userHandle
        if (!app.isWorkProfile || user == null) return shaped
        val badged = context.packageManager.getUserBadgedIcon(BitmapDrawable(context.resources, shaped), user)
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).also { badged.drawOn(Canvas(it), 0, sizePx) }
    }

    /** Uses the app's own themed symbol, then ours, and otherwise recolours the normal icon. */
    private fun drawThemed(app: AppInfo, drawable: Drawable, shape: IconShape, tint: IconTint, size: Int): Bitmap {
        val monochrome = if (Build.VERSION.SDK_INT >= 33) (drawable as? AdaptiveIconDrawable)?.monochrome else null
        // Shortcuts have no activity and keep their own picture.
        val glyph = if (monochrome == null && app.activityName.isNotEmpty()) AppGlyphs.forPackage(app.packageName) else null
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        if (monochrome == null && glyph == null) {
            val normal = drawShaped(drawable, shape, size)
            canvas.drawBitmap(normal, 0f, 0f, Paint().apply { colorFilter = duotone(tint) })
            normal.recycle()
            return output
        }
        val outline = ShapeUtils.createShapePath(shape, size.toFloat(), size.toFloat())
        canvas.drawPath(outline, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint.plate })
        canvas.clipPath(outline)
        val symbol = (monochrome ?: ContextCompat.getDrawable(context, glyph!!)!!).mutate()
        symbol.setTint(tint.symbol)
        if (monochrome != null) symbol.drawOn(canvas, -size / 4, size + size / 4) else symbol.drawOn(canvas, size / 4, size - size / 4)
        return output
    }

    /** Maps dark to the plate colour and bright to the symbol colour. */
    private fun duotone(tint: IconTint): ColorMatrixColorFilter {
        fun row(channel: (Int) -> Int): List<Float> {
            val from = channel(tint.plate)
            val scale = (channel(tint.symbol) - from) / 255f
            return listOf(0.299f * scale, 0.587f * scale, 0.114f * scale, 0f, from.toFloat())
        }
        return ColorMatrixColorFilter(
            (row(Color::red) + row(Color::green) + row(Color::blue) + listOf(0f, 0f, 0f, 1f, 0f)).toFloatArray()
        )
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
