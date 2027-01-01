package org.nextgen.launcher.core.model

/**
 * Workspace grid layout configuration.
 */
data class GridConfig(
    val columns: Int = 5,
    val rows: Int = 6,
    val dockColumns: Int = 5,
    val iconSizeDp: Int = 56,
    val showLabels: Boolean = true,
    val textSizeSp: Float = 12f,
    val pageMarginHorizontalDp: Int = 12,
    val pageMarginVerticalDp: Int = 16,
    val dockHeightDp: Int = 88,
    val isLayoutLocked: Boolean = false
)
