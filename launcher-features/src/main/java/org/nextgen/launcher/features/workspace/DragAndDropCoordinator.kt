package org.nextgen.launcher.features.workspace

import kotlin.math.floor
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
     * Maps the dragged item's centre to its top-left grid cell, keeping the whole span on the page.
     */
    fun pointToCell(x: Float, y: Float, spanX: Int = 1, spanY: Int = 1): Pair<Int, Int> {
        val left = (x - marginHorizontalPx) / cellWidthPx - (spanX - 1) / 2f
        val top = (y - marginVerticalPx) / cellHeightPx - (spanY - 1) / 2f
        return Pair(
            floor(left).toInt().coerceIn(0, (columns - spanX).coerceAtLeast(0)),
            floor(top).toInt().coerceIn(0, (rows - spanY).coerceAtLeast(0))
        )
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

    companion object {
        /**
         * Resolves a drop on the dock. [slot] is the fractional slot under the pointer: dropping near the
         * middle of an icon groups the two, anywhere else inserts between neighbours while there is room.
         */
        fun resolveDockDrop(
            draggedItem: WorkspaceItem,
            slot: Float,
            dock: List<WorkspaceItem>,
            capacity: Int
        ): DragAction {
            if (draggedItem is WorkspaceItem.Widget) return DragAction.Invalid
            val others = dock.filter { it.id != draggedItem.id }
            val hovered = dock.getOrNull(floor(slot).toInt())
            val nearCentre = slot - floor(slot) in 0.25f..0.75f
            val isFull = others.size >= capacity

            if (hovered != null && hovered.id != draggedItem.id && draggedItem is WorkspaceItem.AppIcon && (nearCentre || isFull)) {
                if (hovered is WorkspaceItem.Folder) return DragAction.AddToFolder(hovered)
                if (hovered is WorkspaceItem.AppIcon) return DragAction.CreateFolder(hovered)
            }
            if (isFull) return DragAction.Invalid
            val before = dock.withIndex().count { (i, item) -> item.id != draggedItem.id && i + 0.5f < slot }
            return DragAction.Move(ItemPosition(DOCK_PAGE, before, 0))
        }
    }
}
