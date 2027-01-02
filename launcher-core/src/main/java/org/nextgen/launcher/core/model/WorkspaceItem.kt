package org.nextgen.launcher.core.model

/**
 * Grid coordinates and span for workspace and dock items.
 */
data class ItemPosition(
    val pageIndex: Int,
    val cellX: Int,
    val cellY: Int,
    val spanX: Int = 1,
    val spanY: Int = 1
) {
    fun overlaps(other: ItemPosition): Boolean {
        if (pageIndex != other.pageIndex) return false
        val thisRight = cellX + spanX
        val thisBottom = cellY + spanY
        val otherRight = other.cellX + other.spanX
        val otherBottom = other.cellY + other.spanY

        return cellX < otherRight && thisRight > other.cellX &&
                cellY < otherBottom && thisBottom > other.cellY
    }
}

/**
 * Sealed hierarchy of items residing on workspace pages and dock.
 */
sealed class WorkspaceItem {
    abstract val id: String
    abstract val position: ItemPosition

    fun at(position: ItemPosition): WorkspaceItem = when (this) {
        is AppIcon -> copy(position = position)
        is Folder -> copy(position = position)
        is Widget -> copy(position = position)
        is Shortcut -> copy(position = position)
    }

    data class AppIcon(
        override val id: String,
        override val position: ItemPosition,
        val packageName: String,
        val activityName: String,
        val label: String,
        val customLabel: String? = null,
        val isWorkProfile: Boolean = false,
        val userSerial: Long = AppInfo.OWNER,
        /** What swiping up on this icon does; see SwipeAction. Null for the normal home gesture. */
        val swipeUp: String? = null
    ) : WorkspaceItem() {
        /** Finds the app this icon points to, tolerating a launcher activity renamed by an update. */
        fun resolve(apps: List<AppInfo>): AppInfo? {
            val candidates = apps.filter { it.packageName == packageName && it.userSerial == userSerial }
            return candidates.firstOrNull { it.activityName == activityName } ?: candidates.singleOrNull()
        }
    }

    data class Folder(
        override val id: String,
        override val position: ItemPosition,
        val title: String,
        val items: List<AppIcon> = emptyList(),
        val isLocked: Boolean = false,
        val customColor: Int? = null,
        /** Tapping starts the first app, and swiping up opens the folder. */
        val opensFirstApp: Boolean = false
    ) : WorkspaceItem()

    data class Widget(
        override val id: String,
        override val position: ItemPosition,
        val appWidgetId: Int,
        val providerPackage: String,
        val providerClass: String,
        val minWidth: Int = 0,
        val minHeight: Int = 0
    ) : WorkspaceItem()

    data class Shortcut(
        override val id: String,
        override val position: ItemPosition,
        val packageName: String,
        val shortcutId: String,
        val label: String,
        val intentUri: String = "",
        val userSerial: Long = AppInfo.OWNER
    ) : WorkspaceItem()
}
