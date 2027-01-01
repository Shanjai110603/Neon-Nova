package org.nextgen.launcher.features.workspace

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem

/**
 * Manages home-screen pages, dock items, undo/redo history, and JSON serialization.
 */
class WorkspaceLayoutManager {

    private val _workspaceItems = MutableStateFlow<List<WorkspaceItem>>(emptyList())
    val workspaceItems: StateFlow<List<WorkspaceItem>> = _workspaceItems.asStateFlow()

    private val _dockItems = MutableStateFlow<List<WorkspaceItem>>(emptyList())
    val dockItems: StateFlow<List<WorkspaceItem>> = _dockItems.asStateFlow()

    private val undoStack = mutableListOf<List<WorkspaceItem>>()
    private val redoStack = mutableListOf<List<WorkspaceItem>>()

    fun setItems(items: List<WorkspaceItem>) {
        saveSnapshot()
        _workspaceItems.value = items
    }

    fun setDockItems(items: List<WorkspaceItem>) {
        _dockItems.value = items
    }

    fun addItem(item: WorkspaceItem) {
        saveSnapshot()
        _workspaceItems.value = _workspaceItems.value + item
    }

    fun removeItem(itemId: String) {
        saveSnapshot()
        _workspaceItems.value = _workspaceItems.value.filter { it.id != itemId }
    }

    fun updateItem(updatedItem: WorkspaceItem) {
        saveSnapshot()
        _workspaceItems.value = _workspaceItems.value.map {
            if (it.id == updatedItem.id) updatedItem else it
        }
    }

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        redoStack.add(_workspaceItems.value)
        _workspaceItems.value = undoStack.removeAt(undoStack.lastIndex)
        return true
    }

    fun redo(): Boolean {
        if (redoStack.isEmpty()) return false
        undoStack.add(_workspaceItems.value)
        _workspaceItems.value = redoStack.removeAt(redoStack.lastIndex)
        return true
    }

    private fun saveSnapshot() {
        undoStack.add(_workspaceItems.value)
        if (undoStack.size > 15) undoStack.removeAt(0)
        redoStack.clear()
    }

    /**
     * Serializes complete workspace layout into JSON string.
     */
    fun exportToJson(): String {
        val root = JSONObject()
        val itemsArray = JSONArray()

        for (item in _workspaceItems.value) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("page", item.position.pageIndex)
            obj.put("cellX", item.position.cellX)
            obj.put("cellY", item.position.cellY)
            obj.put("spanX", item.position.spanX)
            obj.put("spanY", item.position.spanY)

            when (item) {
                is WorkspaceItem.AppIcon -> {
                    obj.put("type", "APP_ICON")
                    obj.put("packageName", item.packageName)
                    obj.put("activityName", item.activityName)
                    obj.put("label", item.label)
                }
                is WorkspaceItem.Folder -> {
                    obj.put("type", "FOLDER")
                    obj.put("title", item.title)
                    val folderItems = JSONArray()
                    for (child in item.items) {
                        val childObj = JSONObject().apply {
                            put("packageName", child.packageName)
                            put("activityName", child.activityName)
                            put("label", child.label)
                        }
                        folderItems.put(childObj)
                    }
                    obj.put("children", folderItems)
                }
                is WorkspaceItem.Widget -> {
                    obj.put("type", "WIDGET")
                    obj.put("appWidgetId", item.appWidgetId)
                    obj.put("providerPackage", item.providerPackage)
                    obj.put("providerClass", item.providerClass)
                }
                is WorkspaceItem.Shortcut -> {
                    obj.put("type", "SHORTCUT")
                    obj.put("shortcutId", item.shortcutId)
                    obj.put("packageName", item.packageName)
                    obj.put("label", item.label)
                    obj.put("intentUri", item.intentUri)
                }
            }
            itemsArray.put(obj)
        }
        root.put("items", itemsArray)
        return root.toString(2)
    }

    /**
     * Restores workspace layout from JSON string.
     */
    fun importFromJson(jsonString: String): Boolean {
        return try {
            val root = JSONObject(jsonString)
            val itemsArray = root.getJSONArray("items")
            val restored = mutableListOf<WorkspaceItem>()

            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.getJSONObject(i)
                val id = obj.getString("id")
                val pos = ItemPosition(
                    pageIndex = obj.getInt("page"),
                    cellX = obj.getInt("cellX"),
                    cellY = obj.getInt("cellY"),
                    spanX = obj.optInt("spanX", 1),
                    spanY = obj.optInt("spanY", 1)
                )

                when (obj.getString("type")) {
                    "APP_ICON" -> {
                        restored.add(
                            WorkspaceItem.AppIcon(
                                id = id,
                                position = pos,
                                packageName = obj.getString("packageName"),
                                activityName = obj.getString("activityName"),
                                label = obj.getString("label")
                            )
                        )
                    }
                    "FOLDER" -> {
                        val childrenArray = obj.getJSONArray("children")
                        val children = mutableListOf<WorkspaceItem.AppIcon>()
                        for (c in 0 until childrenArray.length()) {
                            val cObj = childrenArray.getJSONObject(c)
                            children.add(
                                WorkspaceItem.AppIcon(
                                    id = "child_${id}_$c",
                                    position = ItemPosition(0, 0, 0),
                                    packageName = cObj.getString("packageName"),
                                    activityName = cObj.getString("activityName"),
                                    label = cObj.getString("label")
                                )
                            )
                        }
                        restored.add(
                            WorkspaceItem.Folder(
                                id = id,
                                position = pos,
                                title = obj.getString("title"),
                                items = children
                            )
                        )
                    }
                    "WIDGET" -> {
                        restored.add(
                            WorkspaceItem.Widget(
                                id = id,
                                position = pos,
                                appWidgetId = obj.getInt("appWidgetId"),
                                providerPackage = obj.getString("providerPackage"),
                                providerClass = obj.getString("providerClass")
                            )
                        )
                    }
                }
            }
            setItems(restored)
            true
        } catch (_: Exception) {
            false
        }
    }
}
