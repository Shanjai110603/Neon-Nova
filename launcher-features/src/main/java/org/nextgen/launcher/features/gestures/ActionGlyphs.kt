package org.nextgen.launcher.features.gestures

import androidx.annotation.DrawableRes
import org.nextgen.launcher.features.R

/** The symbol shown when an action is placed on the home screen. */
@get:DrawableRes
val GestureAction.glyph: Int
    get() = when (this) {
        GestureAction.NONE -> R.drawable.glyph_info
        GestureAction.OPEN_APP_DRAWER -> R.drawable.glyph_grid
        GestureAction.OPEN_SEARCH -> R.drawable.glyph_search
        GestureAction.OPEN_COMMAND_PALETTE -> R.drawable.glyph_code
        GestureAction.OPEN_NOTIFICATIONS -> R.drawable.glyph_bell
        GestureAction.OPEN_QUICK_SETTINGS, GestureAction.OPEN_SETTINGS -> R.drawable.glyph_sliders
        GestureAction.LOCK_DEVICE -> R.drawable.glyph_lock
        GestureAction.ACTIVATE_NEXT_PROFILE -> R.drawable.glyph_people
        GestureAction.TOGGLE_FLASHLIGHT -> R.drawable.glyph_bolt
        GestureAction.DEFAULT_PAGE -> R.drawable.glyph_home
        GestureAction.ADD_WIDGET -> R.drawable.glyph_widgets
        GestureAction.CHANGE_WALLPAPER -> R.drawable.glyph_image
        GestureAction.TOGGLE_DARK_THEME -> R.drawable.glyph_contrast
        GestureAction.OPEN_VOLUME -> R.drawable.glyph_volume
        GestureAction.OPEN_ASSISTANT -> R.drawable.glyph_mic
        GestureAction.OPEN_HIDDEN_APPS -> R.drawable.glyph_shield
    }
