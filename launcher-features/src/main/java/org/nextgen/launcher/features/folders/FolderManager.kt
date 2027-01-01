package org.nextgen.launcher.features.folders

import org.nextgen.launcher.core.model.AppCategory
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem

/**
 * Folder management and smart auto-organization engine.
 */
class FolderManager {

    /**
     * Synthesizes smart folders by grouping applications by their AppCategory.
     */
    fun generateSmartFolderSuggestions(apps: List<AppInfo>): List<WorkspaceItem.Folder> {
        val grouped = apps.groupBy { it.category }
        val folders = mutableListOf<WorkspaceItem.Folder>()

        var index = 0
        for ((category, categoryApps) in grouped) {
            if (category == AppCategory.UNCATEGORIZED || category == AppCategory.HIDDEN || categoryApps.size < 3) {
                continue
            }

            val iconItems = categoryApps.map { app ->
                WorkspaceItem.AppIcon(
                    id = "folder_item_${app.id}",
                    position = ItemPosition(0, 0, 0),
                    packageName = app.packageName,
                    activityName = app.activityName,
                    label = app.displayLabel,
                    isWorkProfile = app.isWorkProfile
                )
            }

            folders.add(
                WorkspaceItem.Folder(
                    id = "smart_folder_${category.name.lowercase()}",
                    position = ItemPosition(0, index % 4, index / 4),
                    title = category.displayName,
                    items = iconItems,
                    isLocked = false
                )
            )
            index++
        }
        return folders
    }

    /**
     * Merges two AppIcon items into a single new Folder item.
     */
    fun createFolderFromIcons(
        icon1: WorkspaceItem.AppIcon,
        icon2: WorkspaceItem.AppIcon,
        title: String = "Folder"
    ): WorkspaceItem.Folder {
        return WorkspaceItem.Folder(
            id = "folder_${System.currentTimeMillis()}",
            position = icon1.position,
            title = title,
            items = listOf(icon1, icon2),
            isLocked = false
        )
    }

    /**
     * Appends an icon to an existing folder.
     */
    fun addItemToFolder(folder: WorkspaceItem.Folder, item: WorkspaceItem.AppIcon): WorkspaceItem.Folder {
        val updated = folder.items.toMutableList()
        if (!updated.any { it.packageName == item.packageName }) {
            updated.add(item)
        }
        return folder.copy(items = updated)
    }

    /**
     * Removes an icon from a folder.
     */
    fun removeItemFromFolder(folder: WorkspaceItem.Folder, packageName: String): WorkspaceItem.Folder {
        val updated = folder.items.filter { it.packageName != packageName }
        return folder.copy(items = updated)
    }
}
