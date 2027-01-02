package org.nextgen.launcher.features.icons

import android.content.Context
import java.io.File

/** A picture the user chose for one app. Saved as text with the app. */
sealed class CustomIcon {
    data class Pack(val packageName: String, val drawable: String) : CustomIcon()

    /** A file in the app's own storage. */
    data class Image(val fileName: String) : CustomIcon()

    /** One of our own symbols. */
    data class Symbol(val name: String) : CustomIcon()

    fun encode(): String = when (this) {
        is Pack -> "pack:$packageName/$drawable"
        is Image -> "image:$fileName"
        is Symbol -> "symbol:$name"
    }

    companion object {
        /** Returns null for text this version does not understand. */
        fun decode(text: String): CustomIcon? {
            val value = text.substringAfter(':')
            return when (text.substringBefore(':')) {
                "pack" -> if ('/' in value) Pack(value.substringBefore('/'), value.substringAfter('/')) else null
                // The name can come from a backup file, so it must not point outside the folder.
                "image" -> Image(value).takeIf { value.matches(Regex("[A-Za-z0-9-]+\\.png")) }
                "symbol" -> Symbol(value)
                else -> null
            }
        }

        fun folder(context: Context) = File(context.filesDir, "icons")
        fun file(context: Context, image: Image) = File(folder(context), image.fileName)
    }
}
