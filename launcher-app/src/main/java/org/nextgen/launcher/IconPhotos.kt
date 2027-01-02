package org.nextgen.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.IOException
import java.util.UUID
import org.nextgen.launcher.features.icons.CustomIcon

/** Turns a picked photo into a small square copy for use as an icon. */
object IconPhotos {
    private const val SIZE = 288

    /** Returns null when the picture cannot be read. Call off the main thread. */
    fun save(context: Context, uri: Uri): CustomIcon.Image? = try {
        decode(context, uri)?.let { photo ->
            val image = CustomIcon.Image("${UUID.randomUUID()}.png")
            CustomIcon.folder(context).mkdirs()
            val square = ThumbnailUtils.extractThumbnail(photo, SIZE, SIZE)
            val file: File = CustomIcon.file(context, image)
            if (file.outputStream().use { square.compress(Bitmap.CompressFormat.PNG, 100, it) }) image else null
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    private fun decode(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(sample(info.size.width, info.size.height))
            }
        }
        fun open() = context.contentResolver.openInputStream(uri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply { inSampleSize = sample(bounds.outWidth, bounds.outHeight) }
        return open()?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    /** Large photos are read at reduced size to save memory. */
    private fun sample(width: Int, height: Int) = (minOf(width, height) / SIZE).coerceAtLeast(1)
}
