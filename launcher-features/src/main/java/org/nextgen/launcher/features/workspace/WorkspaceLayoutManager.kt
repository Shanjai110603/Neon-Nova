package org.nextgen.launcher.features.workspace

import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONException
import org.json.JSONObject
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.folders.FolderManager

/**
 * Owns the home-screen layout and every edit to it. All methods run on the main thread.
 */
class WorkspaceLayoutManager(private val folderManager: FolderManager = FolderManager()) {

    private val _state = MutableStateFlow(LayoutState())
    val state: StateFlow<LayoutState> = _state.asStateFlow()

    private val undoStack = ArrayDeque<LayoutState>()

    /** Replaces the layout without creating an undo step, e.g. when loading from disk. */
    fun restore(layout: LayoutState) {
        undoStack.clear()
        _state.value = layout
    }

    private fun edit(next: LayoutState): Boolean {
        if (next == _state.value) return false
        undoStack.addLast(_state.value)
        if (undoStack.size > MAX_UNDO) undoStack.removeFirst()
        _state.value = next
        return true
    }

    fun undo(): Boolean {
        _state.value = undoStack.removeLastOrNull() ?: return false
        return true
    }

    fun removeItem(id: String): Boolean = edit(_state.value.without(id))

    fun updateItem(item: WorkspaceItem): Boolean = edit(
        _state.value.copy(
            items = _state.value.items.map { if (it.id == item.id) item else it },
            dock = _state.value.dock.map { if (it.id == item.id) item.at(it.position) else it }
        )
    )

    /** Applies a drop resolved by [DragAndDropCoordinator]. [item] may be new or already placed. */
    fun applyDrop(item: WorkspaceItem, action: DragAction): Boolean {
        val current = _state.value
        return when (action) {
            DragAction.Invalid -> false

            is DragAction.Move -> {
                val base = current.without(item.id)
                val target = action.targetPosition
                if (target.pageIndex == DOCK_PAGE) {
                    val dock = base.dock.toMutableList()
                    dock.add(target.cellX.coerceIn(0, dock.size), item)
                    edit(base.copy(dock = dock.reindexed()))
                } else {
                    edit(base.copy(items = base.items + item.at(target), pageCount = maxOf(base.pageCount, target.pageIndex + 1)))
                }
            }

            is DragAction.CreateFolder -> {
                if (item !is WorkspaceItem.AppIcon || item.id == action.targetIcon.id) return false
                val folder = folderManager.createFolderFromIcons(action.targetIcon, item)
                edit(current.without(item.id).replace(action.targetIcon.id, folder))
            }

            is DragAction.AddToFolder -> {
                val folder = action.targetFolder
                if (item !is WorkspaceItem.AppIcon || folder.items.any { it.id == item.id }) return false
                edit(current.without(item.id).replace(folder.id, folderManager.addItemToFolder(folder, item)))
            }
        }
    }

    /** Places [item] in the first free space, starting at [preferredPage] and adding a page if needed. */
    fun addToFirstVacant(item: WorkspaceItem, preferredPage: Int, columns: Int, rows: Int): Int {
        val current = _state.value
        val position = current.firstVacant(item, preferredPage, columns, rows)
        edit(current.copy(items = current.items + item.at(position), pageCount = maxOf(current.pageCount, position.pageIndex + 1)))
        return position.pageIndex
    }

    /** True if one more icon fits without exceeding [MAX_PAGES]. */
    fun hasRoom(columns: Int, rows: Int): Boolean {
        val current = _state.value
        val icon = WorkspaceItem.Shortcut("", ItemPosition(0, 0, 0), "", "", "")
        return current.firstVacant(icon, 0, columns, rows).pageIndex < MAX_PAGES
    }

    /** Places several items as one undo step. */
    fun addAllToNewPages(items: List<WorkspaceItem>, columns: Int, rows: Int): Boolean {
        val current = _state.value
        val added = reflow(LayoutState(items), columns, rows)
        val pageCount = current.pageCount + added.pageCount
        if (items.isEmpty() || pageCount > MAX_PAGES) return false
        val shifted = added.items.map { it.at(it.position.copy(pageIndex = it.position.pageIndex + current.pageCount)) }
        return edit(current.copy(items = current.items + shifted, pageCount = pageCount))
    }

    /** Appends to the dock, or to the favourites in the list layout. */
    fun addToDock(item: WorkspaceItem, capacity: Int): Boolean {
        val current = _state.value
        return current.dock.size < capacity && edit(current.copy(dock = (current.dock + item).reindexed()))
    }

    fun addPage(): Boolean {
        val current = _state.value
        return current.pageCount < MAX_PAGES && edit(current.copy(pageCount = current.pageCount + 1))
    }

    /** Removes a page and everything on it. The last remaining page cannot be removed. */
    fun removePage(page: Int): Boolean {
        val current = _state.value
        if (current.pageCount <= 1 || page !in 0 until current.pageCount) return false
        val items = current.items.filter { it.position.pageIndex != page }.map {
            val p = it.position
            if (p.pageIndex > page) it.at(p.copy(pageIndex = p.pageIndex - 1)) else it
        }
        return edit(current.copy(items = items, pageCount = current.pageCount - 1))
    }

    /** Resizes a widget if the new area is inside the grid and free. */
    fun resize(id: String, spanX: Int, spanY: Int, columns: Int, rows: Int): Boolean {
        val item = _state.value.items.firstOrNull { it.id == id } ?: return false
        val target = item.position.copy(spanX = spanX, spanY = spanY)
        val fits = spanX >= 1 && spanY >= 1 && target.cellX + spanX <= columns && target.cellY + spanY <= rows
        if (!fits || _state.value.items.any { it.id != id && it.position.overlaps(target) }) return false
        return updateItem(item.at(target))
    }

    /** Moves items that no longer fit after the grid shrinks, so nothing becomes unreachable. */
    fun fitToGrid(columns: Int, rows: Int) {
        val current = _state.value
        fun fits(p: ItemPosition) = p.cellX + p.spanX <= columns && p.cellY + p.spanY <= rows
        val (kept, displaced) = current.items.partition { fits(it.position) }
        if (displaced.isEmpty()) return
        var next = current.copy(items = kept)
        for (item in displaced) {
            val p = item.position
            val sized = item.at(p.copy(spanX = p.spanX.coerceAtMost(columns), spanY = p.spanY.coerceAtMost(rows)))
            val position = next.firstVacant(sized, p.pageIndex, columns, rows)
            next = next.copy(items = next.items + sized.at(position), pageCount = maxOf(next.pageCount, position.pageIndex + 1))
        }
        edit(next)
    }

    /**
     * Drops icons whose app was uninstalled or hidden. Not undoable: undo must not bring them back.
     * [keepApp] receives a null activity name for shortcuts, which belong to a whole package.
     */
    fun pruneMissing(keepApp: (packageName: String, activityName: String?, userSerial: Long) -> Boolean) {
        fun clean(layout: LayoutState) = prune(layout, keepApp)
        val cleaned = clean(_state.value)
        if (cleaned == _state.value) return
        for (i in undoStack.indices) undoStack[i] = clean(undoStack[i])
        _state.value = cleaned
    }

    fun exportToJson(): String = _state.value.toJson().toString(2)

    fun importFromJson(json: String): Boolean = try {
        edit(LayoutState.fromJson(JSONObject(json)))
        true
    } catch (_: JSONException) {
        false
    }

    companion object {
        const val MAX_PAGES = 9
        private const val MAX_UNDO = 15

        /** First-run layout: everyday apps in the dock, a few more within thumb reach above it. */
        fun defaultLayout(apps: List<AppInfo>, columns: Int, rows: Int, dockColumns: Int): LayoutState {
            val personal = apps.filter { it.userSerial == AppInfo.OWNER }
            val wanted = listOf(
                listOf("dialer", "phone", "contacts"),
                listOf("messaging", "mms", "messages"),
                listOf("chrome", "browser", "firefox"),
                listOf("camera"),
                listOf("photos", "gallery")
            )
            val dock = mutableListOf<AppInfo>()
            for (names in wanted) {
                if (dock.size == dockColumns) break
                names.firstNotNullOfOrNull { name ->
                    personal.firstOrNull { it !in dock && it.packageName.substringAfter('.').contains(name) }
                }?.let(dock::add)
            }
            val rest = personal.filter { it !in dock }
            if (dock.isEmpty()) dock += rest.take(minOf(4, dockColumns))
            val home = rest.filter { it !in dock }.take(columns * 2)
            val usedRows = (home.size + columns - 1) / columns
            return LayoutState(
                items = home.mapIndexed { i, app ->
                    iconFor(app, ItemPosition(0, i % columns, rows - usedRows + i / columns))
                },
                dock = dock.map { iconFor(it) }.reindexed(),
                pageCount = 2
            )
        }

        /** Rearranges a layout for another grid, keeping its reading order. */
        fun reflow(source: LayoutState, columns: Int, rows: Int): LayoutState {
            var next = LayoutState(dock = source.dock)
            val ordered = source.items.sortedWith(compareBy({ it.position.pageIndex }, { it.position.cellY }, { it.position.cellX }))
            for (item in ordered) {
                val p = item.position
                val sized = item.at(p.copy(spanX = p.spanX.coerceAtMost(columns), spanY = p.spanY.coerceAtMost(rows)))
                val position = next.firstVacant(sized, 0, columns, rows)
                next = next.copy(items = next.items + sized.at(position), pageCount = maxOf(next.pageCount, position.pageIndex + 1))
            }
            return next
        }

        /** See [pruneMissing]. */
        fun prune(
            layout: LayoutState,
            keepApp: (packageName: String, activityName: String?, userSerial: Long) -> Boolean
        ): LayoutState {
            fun keep(item: WorkspaceItem): WorkspaceItem? = when (item) {
                is WorkspaceItem.AppIcon -> item.takeIf { keepApp(it.packageName, it.activityName, it.userSerial) }
                is WorkspaceItem.Shortcut -> item.takeIf { keepApp(it.packageName, null, it.userSerial) }
                is WorkspaceItem.Widget -> item
                is WorkspaceItem.Folder -> {
                    val children = item.items.filter { keepApp(it.packageName, it.activityName, it.userSerial) }
                    if (children.size == item.items.size) item else item.copy(items = children).collapsed()
                }
            }
            return layout.copy(items = layout.items.mapNotNull(::keep), dock = layout.dock.mapNotNull(::keep).reindexed())
        }

        /** First favourites for the list home: the dock, then the apps used for the grid. */
        fun favouritesFrom(source: LayoutState, count: Int = 6): LayoutState = LayoutState(
            dock = (source.dock + source.items).filter { it !is WorkspaceItem.Widget }.take(count).reindexed()
        )

        fun iconFor(app: AppInfo, position: ItemPosition = ItemPosition(0, 0, 0)) = WorkspaceItem.AppIcon(
            id = UUID.randomUUID().toString(),
            position = position,
            packageName = app.packageName,
            activityName = app.activityName,
            label = app.label,
            isWorkProfile = app.isWorkProfile,
            userSerial = app.userSerial
        )
    }
}

private fun LayoutState.firstVacant(item: WorkspaceItem, preferredPage: Int, columns: Int, rows: Int): ItemPosition {
    val spanX = item.position.spanX.coerceIn(1, columns)
    val spanY = item.position.spanY.coerceIn(1, rows)
    val start = preferredPage.coerceIn(0, pageCount - 1)
    for (page in (start until pageCount) + (0 until start)) {
        val matrix = CellOccupancyMatrix(columns, rows)
        items.filter { it.position.pageIndex == page }.forEach { matrix.markCells(it.position) }
        matrix.findFirstVacantCell(spanX, spanY)?.let { (x, y) -> return ItemPosition(page, x, y, spanX, spanY) }
    }
    return ItemPosition(pageCount, 0, 0, spanX, spanY)
}

/** Removes an item wherever it is, turning a folder left with one app back into an icon. */
private fun LayoutState.without(id: String): LayoutState {
    fun List<WorkspaceItem>.strip() = filter { it.id != id }.mapNotNull { item ->
        if (item is WorkspaceItem.Folder && item.items.any { it.id == id }) {
            item.copy(items = item.items.filter { it.id != id }).collapsed()
        } else {
            item
        }
    }
    return copy(items = items.strip(), dock = dock.strip().reindexed())
}

private fun LayoutState.replace(id: String, replacement: WorkspaceItem): LayoutState {
    fun List<WorkspaceItem>.swap() = map { if (it.id == id) replacement.at(it.position) else it }
    return copy(items = items.swap(), dock = dock.swap())
}

private fun WorkspaceItem.Folder.collapsed(): WorkspaceItem? = when (items.size) {
    0 -> null
    1 -> items.single().at(position)
    else -> this
}
