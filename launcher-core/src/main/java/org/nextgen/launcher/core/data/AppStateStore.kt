package org.nextgen.launcher.core.data

import android.content.Context
import org.json.JSONObject

/** Per-app user state (hidden, renamed, launch counts), keyed by [org.nextgen.launcher.core.model.AppInfo.id]. */
class AppStateStore(context: Context) {
    private val prefs = context.getSharedPreferences("app_state", Context.MODE_PRIVATE)
    private val lock = Any()

    private val hidden = prefs.getStringSet("hidden", emptySet()).orEmpty().toMutableSet()
    private val labels = readMap("labels") { json, key -> json.getString(key) }
    private val launches = readMap("launches") { json, key -> json.getInt(key) }

    fun isHidden(id: String) = synchronized(lock) { id in hidden }
    fun label(id: String): String? = synchronized(lock) { labels[id] }
    fun launchCount(id: String): Int = synchronized(lock) { launches[id] ?: 0 }

    fun setHidden(id: String, value: Boolean) = synchronized(lock) {
        if (value) hidden.add(id) else hidden.remove(id)
        prefs.edit().putStringSet("hidden", hidden.toSet()).apply()
    }

    fun setLabel(id: String, label: String?) = synchronized(lock) {
        if (label.isNullOrBlank()) labels.remove(id) else labels[id] = label.trim()
        prefs.edit().putString("labels", JSONObject(labels.toMap()).toString()).apply()
    }

    fun recordLaunch(id: String) = synchronized(lock) {
        launches[id] = (launches[id] ?: 0) + 1
        prefs.edit().putString("launches", JSONObject(launches.toMap()).toString()).apply()
    }

    private fun <T> readMap(key: String, read: (JSONObject, String) -> T): MutableMap<String, T> {
        val map = mutableMapOf<String, T>()
        try {
            val json = JSONObject(prefs.getString(key, null) ?: return map)
            for (name in json.keys()) map[name] = read(json, name)
        } catch (_: org.json.JSONException) {
            // Unreadable state is treated as empty rather than blocking startup.
        }
        return map
    }
}
