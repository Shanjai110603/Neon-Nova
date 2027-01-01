package org.nextgen.launcher.features.gestures

/** Actions a gesture can be assigned to. */
enum class GestureAction(val displayName: String) {
    NONE("Nothing"),
    OPEN_APP_DRAWER("Open app drawer"),
    OPEN_SEARCH("Open search"),
    OPEN_COMMAND_PALETTE("Open command palette"),
    OPEN_NOTIFICATIONS("Show notifications"),
    OPEN_QUICK_SETTINGS("Show quick settings"),
    LOCK_DEVICE("Lock screen"),
    ACTIVATE_NEXT_PROFILE("Next profile"),
    TOGGLE_FLASHLIGHT("Toggle flashlight"),
    OPEN_SETTINGS("Open launcher settings")
}

/** Assignable home-screen gestures. Horizontal swipes always change page. */
enum class GestureType(val displayName: String, val defaultAction: GestureAction) {
    SWIPE_UP("Swipe up", GestureAction.OPEN_APP_DRAWER),
    SWIPE_DOWN("Swipe down", GestureAction.OPEN_SEARCH),
    TWO_FINGER_SWIPE_UP("Two-finger swipe up", GestureAction.NONE),
    TWO_FINGER_SWIPE_DOWN("Two-finger swipe down", GestureAction.OPEN_NOTIFICATIONS),
    DOUBLE_TAP("Double tap", GestureAction.OPEN_COMMAND_PALETTE),
    TRIPLE_TAP("Triple tap", GestureAction.NONE),
    PINCH_IN("Pinch in", GestureAction.OPEN_SETTINGS),
    PINCH_OUT("Pinch out", GestureAction.NONE);

    fun actionIn(assignments: Map<String, String>): GestureAction =
        assignments[name]?.let { saved -> GestureAction.entries.firstOrNull { it.name == saved } } ?: defaultAction
}
