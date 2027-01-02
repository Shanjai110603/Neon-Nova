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

    /** Every symbol by name, for choosing one by hand. */
    val all: Map<String, Int> = linkedMapOf(
        "archive" to R.drawable.glyph_archive,
        "bell" to R.drawable.glyph_bell,
        "bolt" to R.drawable.glyph_bolt,
        "book" to R.drawable.glyph_book,
        "briefcase" to R.drawable.glyph_briefcase,
        "calculator" to R.drawable.glyph_calculator,
        "calendar" to R.drawable.glyph_calendar,
        "camera" to R.drawable.glyph_camera,
        "car" to R.drawable.glyph_car,
        "clock" to R.drawable.glyph_clock,
        "code" to R.drawable.glyph_code,
        "contrast" to R.drawable.glyph_contrast,
        "folder" to R.drawable.glyph_folder,
        "gamepad" to R.drawable.glyph_gamepad,
        "globe" to R.drawable.glyph_globe,
        "grid" to R.drawable.glyph_grid,
        "home" to R.drawable.glyph_home,
        "image" to R.drawable.glyph_image,
        "info" to R.drawable.glyph_info,
        "lock" to R.drawable.glyph_lock,
        "mail" to R.drawable.glyph_mail,
        "message" to R.drawable.glyph_message,
        "mic" to R.drawable.glyph_mic,
        "moon" to R.drawable.glyph_moon,
        "music" to R.drawable.glyph_music,
        "people" to R.drawable.glyph_people,
        "person" to R.drawable.glyph_person,
        "phone" to R.drawable.glyph_phone,
        "pin" to R.drawable.glyph_pin,
        "plane" to R.drawable.glyph_plane,
        "screen" to R.drawable.glyph_screen,
        "search" to R.drawable.glyph_search,
        "shapes" to R.drawable.glyph_shapes,
        "shield" to R.drawable.glyph_shield,
        "sliders" to R.drawable.glyph_sliders,
        "store" to R.drawable.glyph_store,
        "touch" to R.drawable.glyph_touch,
        "volume" to R.drawable.glyph_volume,
        "widgets" to R.drawable.glyph_widgets
    )

    @DrawableRes
    fun named(name: String): Int? = all[name]

    @DrawableRes
    fun forPackage(packageName: String): Int? {
        val name = packageName.lowercase()
        if (makers.none(name::startsWith) || ".youtube" in name) return null
        return name.split('.').firstNotNullOfOrNull(glyphs::get)
    }
}
