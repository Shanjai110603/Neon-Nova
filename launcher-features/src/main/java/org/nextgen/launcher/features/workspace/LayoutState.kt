package org.nextgen.launcher.features.workspace

import org.json.JSONArray
import org.json.JSONObject
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem

/** Page index used by items that live in the dock; their cellX is the dock slot. */
const val DOCK_PAGE = -1

/** Immutable snapshot of the home screen. */
data class LayoutState(
    val items: List<WorkspaceItem> = emptyList(),
    val dock: List<WorkspaceItem> = emptyList(),
    val pageCount: Int = 1
) {
    fun find(id: String): WorkspaceItem? = (items + dock).firstOrNull { it.id == id }

    fun toJson(): JSONObject = JSONObject()
        .put("pageCount", pageCount)
        .put("items", JSONArray(items.map(::encode)))
        .put("dock", JSONArray(dock.map(::encode)))

    companion object {
        fun fromJson(json: JSONObject): LayoutState {
            val items = json.getJSONArray("items").objects().mapNotNull(::decode)
            val dock = json.optJSONArray("dock")?.objects().orEmpty().mapNotNull(::decode)
            val lastPage = items.maxOfOrNull { it.position.pageIndex } ?: 0
            return LayoutState(items, dock.reindexed(), maxOf(json.optInt("pageCount", 1), lastPage + 1, 1))
        }

        private fun encode(item: WorkspaceItem): JSONObject {
            val p = item.position
            val json = JSONObject()
                .put("id", item.id)
                .put("page", p.pageIndex).put("cellX", p.cellX).put("cellY", p.cellY)
                .put("spanX", p.spanX).put("spanY", p.spanY)
            return when (item) {
                is WorkspaceItem.AppIcon -> json.put("type", "APP_ICON")
                    .put("packageName", item.packageName)
                    .put("activityName", item.activityName)
                    .put("label", item.label)
                    .putOpt("customLabel", item.customLabel)
                    .put("isWorkProfile", item.isWorkProfile)
                    .put("userSerial", item.userSerial)
                    .putOpt("swipeUp", item.swipeUp)
                is WorkspaceItem.Folder -> json.put("type", "FOLDER")
                    .put("title", item.title)
                    .put("opensFirstApp", item.opensFirstApp)
                    .put("children", JSONArray(item.items.map(::encode)))
                is WorkspaceItem.Widget -> json.put("type", "WIDGET")
                    .put("appWidgetId", item.appWidgetId)
                    .put("providerPackage", item.providerPackage)
                    .put("providerClass", item.providerClass)
                    .put("minWidth", item.minWidth)
                    .put("minHeight", item.minHeight)
                is WorkspaceItem.Shortcut -> json.put("type", "SHORTCUT")
                    .put("packageName", item.packageName)
                    .put("shortcutId", item.shortcutId)
                    .put("label", item.label)
                    .put("intentUri", item.intentUri)
                    .put("userSerial", item.userSerial)
            }
        }

        private fun decode(json: JSONObject): WorkspaceItem? {
            val id = json.getString("id")
            val position = ItemPosition(
                pageIndex = json.getInt("page"),
                cellX = json.getInt("cellX").coerceAtLeast(0),
                cellY = json.getInt("cellY").coerceAtLeast(0),
                spanX = json.optInt("spanX", 1).coerceAtLeast(1),
                spanY = json.optInt("spanY", 1).coerceAtLeast(1)
            )
            return when (json.getString("type")) {
                "APP_ICON" -> WorkspaceItem.AppIcon(
                    id = id,
                    position = position,
                    packageName = json.getString("packageName"),
                    activityName = json.getString("activityName"),
                    label = json.getString("label"),
                    customLabel = if (json.has("customLabel")) json.getString("customLabel") else null,
                    isWorkProfile = json.optBoolean("isWorkProfile", false),
                    userSerial = json.optLong("userSerial", AppInfo.OWNER),
                    swipeUp = if (json.has("swipeUp")) json.getString("swipeUp") else null
                )
                "FOLDER" -> WorkspaceItem.Folder(
                    id = id,
                    position = position,
                    title = json.getString("title"),
                    items = json.getJSONArray("children").objects()
                        .mapNotNull { decode(it) as? WorkspaceItem.AppIcon },
                    opensFirstApp = json.optBoolean("opensFirstApp", false)
                )
                "WIDGET" -> WorkspaceItem.Widget(
                    id = id,
                    position = position,
                    appWidgetId = json.getInt("appWidgetId"),
                    providerPackage = json.getString("providerPackage"),
                    providerClass = json.getString("providerClass"),
                    minWidth = json.optInt("minWidth"),
                    minHeight = json.optInt("minHeight")
                )
                "SHORTCUT" -> WorkspaceItem.Shortcut(
                    id = id,
                    position = position,
                    packageName = json.getString("packageName"),
                    shortcutId = json.getString("shortcutId"),
                    label = json.getString("label"),
                    intentUri = json.optString("intentUri"),
                    userSerial = json.optLong("userSerial", AppInfo.OWNER)
                )
                else -> null
            }
        }

        private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map(::getJSONObject)
    }
}

internal fun List<WorkspaceItem>.reindexed(): List<WorkspaceItem> =
    mapIndexed { index, item -> item.at(ItemPosition(DOCK_PAGE, index, 0)) }
