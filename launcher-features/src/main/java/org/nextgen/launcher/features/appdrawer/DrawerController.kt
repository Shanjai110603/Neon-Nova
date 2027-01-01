package org.nextgen.launcher.features.appdrawer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.nextgen.launcher.core.data.AppRepository
import org.nextgen.launcher.core.model.AppCategory
import org.nextgen.launcher.core.model.AppInfo

enum class DrawerViewMode {
    GRID,
    LIST
}

enum class AppSortOrder {
    ALPHABETICAL,
    MOST_USED,
    RECENTLY_INSTALLED
}

/**
 * Controller managing app drawer presentation state, category filtering,
 * fast-scroll indexing, and sorting modes.
 */
class DrawerController(
    private val appRepository: AppRepository
) {
    private val _viewMode = MutableStateFlow(DrawerViewMode.GRID)
    val viewMode: StateFlow<DrawerViewMode> = _viewMode.asStateFlow()

    private val _sortOrder = MutableStateFlow(AppSortOrder.ALPHABETICAL)
    val sortOrder: StateFlow<AppSortOrder> = _sortOrder.asStateFlow()

    private val _selectedCategory = MutableStateFlow(AppCategory.ALL)
    val selectedCategory: StateFlow<AppCategory> = _selectedCategory.asStateFlow()

    fun setViewMode(mode: DrawerViewMode) {
        _viewMode.value = mode
    }

    fun setSortOrder(order: AppSortOrder) {
        _sortOrder.value = order
    }

    fun setSelectedCategory(category: AppCategory) {
        _selectedCategory.value = category
    }

    /**
     * Filters and sorts apps based on active category and sort order.
     */
    fun getVisibleApps(): List<AppInfo> {
        val allApps = appRepository.appsFlow.value
        val category = _selectedCategory.value

        val filtered = if (category == AppCategory.ALL) {
            allApps
        } else {
            allApps.filter { it.category == category }
        }

        return when (_sortOrder.value) {
            AppSortOrder.ALPHABETICAL -> filtered.sortedBy { it.displayLabel.lowercase() }
            AppSortOrder.MOST_USED -> filtered.sortedByDescending { it.launchCount }
            AppSortOrder.RECENTLY_INSTALLED -> filtered.sortedByDescending { it.firstInstallTime }
        }
    }

    /**
     * Builds alphabetical section map (e.g. 'A' -> position 0, 'B' -> position 12)
     * for high-speed touch scrub fast-scrolling.
     */
    fun getAlphabeticalIndexMap(): Map<Char, Int> {
        val apps = getVisibleApps()
        val indexMap = linkedMapOf<Char, Int>()

        for ((index, app) in apps.withIndex()) {
            val firstChar = app.displayLabel.firstOrNull()?.uppercaseChar() ?: '#'
            val key = if (firstChar in 'A'..'Z') firstChar else '#'
            if (!indexMap.containsKey(key)) {
                indexMap[key] = index
            }
        }
        return indexMap
    }
}
