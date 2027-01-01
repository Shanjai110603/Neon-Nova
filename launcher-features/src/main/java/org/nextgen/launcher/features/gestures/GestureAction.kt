package org.nextgen.launcher.features.gestures

/**
 * Standard launcher gesture actions.
 */
enum class GestureAction(val displayName: String, val requiresPrivilege: Boolean = false) {
    NONE("None"),
    OPEN_APP_DRAWER("Open App Drawer"),
    OPEN_SEARCH("Open Universal Search"),
    OPEN_COMMAND_PALETTE("Open Command Palette"),
    OPEN_NOTIFICATIONS("Expand Notifications"),
    OPEN_QUICK_SETTINGS("Expand Quick Settings"),
    LOCK_DEVICE("Lock Screen", requiresPrivilege = true),
    ACTIVATE_NEXT_PROFILE("Switch to Next Profile"),
    TOGGLE_FLASHLIGHT("Toggle Flashlight"),
    OPEN_SETTINGS("Open Launcher Settings"),
    OPEN_RECENT_APPS("Show Recent Apps")
}

enum class GestureType(val displayName: String) {
    SWIPE_UP("Swipe Up"),
    SWIPE_DOWN("Swipe Down"),
    SWIPE_LEFT("Swipe Left"),
    SWIPE_RIGHT("Swipe Right"),
    TWO_FINGER_SWIPE_UP("Two-Finger Swipe Up"),
    TWO_FINGER_SWIPE_DOWN("Two-Finger Swipe Down"),
    DOUBLE_TAP("Double Tap"),
    TRIPLE_TAP("Triple Tap"),
    PINCH_IN("Pinch In"),
    PINCH_OUT("Pinch Out"),
    LONG_PRESS("Long Press")
}
