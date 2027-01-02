package org.nextgen.launcher.features.appdrawer

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.nextgen.launcher.core.model.AppCategory
import org.nextgen.launcher.core.model.AppInfo

/** A drawer tab made by the user. */
data class CustomTab(val id: String, val title: String, val appIds: Set<String>)

/** Saves custom tabs as text in the settings. */
object CustomTabs {
    fun encode(tabs: List<CustomTab>): String = JSONArray(tabs.map {
        JSONObject().put("id", it.id).put("title", it.title).put("apps", JSONArray(it.appIds.toList()))
    }).toString()

    /** Unreadable text counts as no tabs. */
    fun decode(text: String): List<CustomTab> = try {
        val array = JSONArray(text)
        List(array.length()) { i ->
            val json = array.getJSONObject(i)
            val apps = json.getJSONArray("apps")
            CustomTab(json.getString("id"), json.getString("title"), List(apps.length()) { apps.getString(it) }.toSet())
        }
    } catch (_: JSONException) {
        emptyList()
    }
}

sealed class DrawerTab {
    abstract val title: String
    abstract fun contains(app: AppInfo): Boolean

    data class Category(val category: AppCategory) : DrawerTab() {
        override val title: String get() = category.displayName
        override fun contains(app: AppInfo) = category == AppCategory.ALL || app.category == category
    }

    data class Custom(val tab: CustomTab) : DrawerTab() {
        override val title: String get() = tab.title
        override fun contains(app: AppInfo) = app.id in tab.appIds
    }

    companion object {
        val ALL = Category(AppCategory.ALL)
    }
}
