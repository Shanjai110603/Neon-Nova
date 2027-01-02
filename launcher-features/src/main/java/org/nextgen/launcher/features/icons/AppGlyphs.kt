package org.nextgen.launcher.features.icons

import androidx.annotation.DrawableRes
import org.nextgen.launcher.features.R

/** Our own symbols for the phone's built-in apps, used by themed icons when an app brings no themed artwork. */
object AppGlyphs {
    /** Only built-in apps: two music apps from different makers must not look the same. */
    private val makers = listOf(
        "com.android.", "com.google.android.", "com.sec.android.", "com.samsung.android.", "com.miui.", "com.xiaomi.",
        "com.oneplus.", "com.oppo.", "com.coloros.", "com.vivo.", "com.motorola.", "com.huawei.", "org.lineageos."
    )

    private val glyphs: Map<String, Int> = mapOf(
        R.drawable.glyph_phone to listOf("dialer", "phone"),
        R.drawable.glyph_message to listOf("messaging", "mms", "messages"),
        R.drawable.glyph_globe to listOf("chrome", "browser", "sbrowser"),
        R.drawable.glyph_camera to listOf("camera", "camera2", "googlecamera"),
        R.drawable.glyph_image to listOf("photos", "gallery", "gallery3d"),
        R.drawable.glyph_calendar to listOf("calendar"),
        R.drawable.glyph_clock to listOf("deskclock", "clock", "clockpackage"),
        R.drawable.glyph_calculator to listOf("calculator", "calculator2", "popupcalculator"),
        R.drawable.glyph_person to listOf("contacts"),
        R.drawable.glyph_sliders to listOf("settings"),
        R.drawable.glyph_mail to listOf("email", "gm"),
        R.drawable.glyph_pin to listOf("maps"),
        R.drawable.glyph_music to listOf("music"),
        R.drawable.glyph_folder to listOf("files", "documentsui", "filemanager", "myfiles", "fileexplorer"),
        R.drawable.glyph_store to listOf("vending")
    ).flatMap { (glyph, names) -> names.map { it to glyph } }.toMap()

    @DrawableRes
    fun forPackage(packageName: String): Int? {
        val name = packageName.lowercase()
        if (makers.none(name::startsWith) || ".youtube" in name) return null
        return name.split('.').firstNotNullOfOrNull(glyphs::get)
    }
}
