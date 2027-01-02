package org.nextgen.launcher.features.appdrawer

import org.nextgen.launcher.core.model.AppCategory
import org.nextgen.launcher.core.model.AppInfo

enum class DrawerViewMode(val title: String) {
    GRID("Grid"),
    LIST("List")
}

enum class DrawerSort(val title: String) {
    NAME("Name"),
    MOST_USED("Most used"),
    NEWEST("Newest first");

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: NAME
    }
}

/**
 * Drawer filtering and alphabetical indexing.
 */
object DrawerController {

    /** "All" followed by every category that currently has apps. */
    fun categoriesIn(apps: List<AppInfo>): List<AppCategory> =
        listOf(AppCategory.ALL) + AppCategory.entries.filter { c -> c != AppCategory.ALL && apps.any { it.category == c } }

    /** All apps first, then the user's own tabs, then the automatic ones. */
    fun tabsFor(apps: List<AppInfo>, custom: List<CustomTab>, showCategories: Boolean): List<DrawerTab> {
        val categories = if (showCategories) categoriesIn(apps).drop(1) else emptyList()
        return listOf(DrawerTab.ALL) + custom.map(DrawerTab::Custom) + categories.map(DrawerTab::Category)
    }

    fun filter(apps: List<AppInfo>, tab: DrawerTab, query: String): List<AppInfo> = apps.filter {
        tab.contains(it) &&
            (query.isBlank() || it.displayLabel.contains(query.trim(), ignoreCase = true))
    }

    /** [apps] must be sorted by name, which then also decides ties. */
    fun sort(apps: List<AppInfo>, sort: DrawerSort): List<AppInfo> = when (sort) {
        DrawerSort.NAME -> apps
        DrawerSort.MOST_USED -> apps.sortedByDescending { it.launchCount }
        DrawerSort.NEWEST -> apps.sortedByDescending { it.firstInstallTime }
    }

    /** First position of each initial letter; labels that do not start with A–Z are grouped under '#'. */
    fun alphabetIndex(apps: List<AppInfo>): Map<Char, Int> {
        val index = linkedMapOf<Char, Int>()
        apps.forEachIndexed { position, app -> index.putIfAbsent(sectionOf(app), position) }
        return index
    }

    fun sectionOf(app: AppInfo): Char =
        app.displayLabel.firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'
}
