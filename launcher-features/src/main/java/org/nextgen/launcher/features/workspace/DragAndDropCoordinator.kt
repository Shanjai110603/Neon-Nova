package org.nextgen.launcher.features.workspace

import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem

sealed class DragAction {
    data class Move(val targetPosition: ItemPosition) : DragAction()
    data class CreateFolder(val targetIcon: WorkspaceItem.AppIcon) : DragAction()
    data class AddToFolder(val targetFolder: WorkspaceItem.Folder) : DragAction()
    object Invalid : DragAction()
}

/**
 * Physics-aware drag-and-drop coordinator translating raw screen coordinates
 * into grid cell coordinates and resolving drop collisions.
 */
class DragAndDropCoordinator(
    private val columns: Int,
    private val rows: Int,
    private val cellWidthPx: Float,
    private val cellHeightPx: Float,
    private val marginHorizontalPx: Float,
    private val marginVerticalPx: Float
) {
    /**
     * Maps raw screen pixel coordinate to grid cell coordinate (cellX, cellY).
     */
    fun pointToCell(x: Float, y: Float): Pair<Int, Int> {
        val relX = x - marginHorizontalPx
        val relY = y - marginVerticalPx

        val cellX = (relX / cellWidthPx).toInt().coerceIn(0, columns - 1)
        val cellY = (relY / cellHeightPx).toInt().coerceIn(0, rows - 1)
        return Pair(cellX, cellY)
    }

    /**
     * Resolves the resulting drag action when dropping an item at a target position.
     */
    fun resolveDropAction(
        draggedItem: WorkspaceItem,
        targetPage: Int,
        targetCellX: Int,
        targetCellY: Int,
        existingItems: List<WorkspaceItem>
    ): DragAction {
        val targetPos = ItemPosition(
            targetPage,
            targetCellX,
            targetCellY,
            draggedItem.position.spanX,
            draggedItem.position.spanY
        )

        val collidingItem = existingItems.firstOrNull { it.id != draggedItem.id && it.position.overlaps(targetPos) }

        return when {
            // No collision -> clean move
            collidingItem == null -> DragAction.Move(targetPos)

            // Dropping an icon on another icon -> Folder creation
            draggedItem is WorkspaceItem.AppIcon && collidingItem is WorkspaceItem.AppIcon -> {
                DragAction.CreateFolder(collidingItem)
            }

            // Dropping an icon on an existing folder -> Add to folder
            draggedItem is WorkspaceItem.AppIcon && collidingItem is WorkspaceItem.Folder -> {
                DragAction.AddToFolder(collidingItem)
            }

            else -> DragAction.Invalid
        }
    }
}
