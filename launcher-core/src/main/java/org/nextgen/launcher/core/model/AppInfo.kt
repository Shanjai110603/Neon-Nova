package org.nextgen.launcher.core.model

import android.content.ComponentName
import android.graphics.drawable.Drawable
import android.os.UserHandle

/**
 * Domain model representing an installed application component.
 */
data class AppInfo(
    val id: String,
    val packageName: String,
    val activityName: String,
    val label: String,
    val customLabel: String? = null,
    val icon: Drawable? = null,
    val customIconKey: String? = null,
    val isSystemApp: Boolean = false,
    val isWorkProfile: Boolean = false,
    val isHidden: Boolean = false,
    val isFavorite: Boolean = false,
    val category: AppCategory = AppCategory.UNCATEGORIZED,
    val firstInstallTime: Long = 0L,
    val lastUpdateTime: Long = 0L,
    val launchCount: Int = 0,
    val lastLaunchTime: Long = 0L,
    val userHandle: UserHandle? = null,
    /** [OWNER] for the primary user, otherwise the profile's stable serial number. */
    val userSerial: Long = OWNER
) {
    val displayLabel: String
        get() = customLabel ?: label

    val componentName: ComponentName
        get() = ComponentName(packageName, activityName)

    fun matchesQuery(query: String): Boolean {
        if (query.isBlank()) return true
        val q = query.trim().lowercase()
        return displayLabel.lowercase().contains(q) ||
                packageName.lowercase().contains(q) ||
                category.displayName.lowercase().contains(q)
    }

    companion object {
        const val OWNER = 0L

        /** Unique per component and user, so personal and work copies never collide. */
        fun idOf(packageName: String, activityName: String, userSerial: Long): String =
            "$packageName/$activityName#$userSerial"
    }
}
