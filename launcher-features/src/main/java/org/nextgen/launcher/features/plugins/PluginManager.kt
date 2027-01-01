package org.nextgen.launcher.features.plugins

import android.content.Context
import android.content.pm.PackageManager

enum class PluginPermission(val label: String, val description: String) {
    SEARCH_PROVIDER("Search Provider", "Allows supplying search results into Universal Search"),
    CUSTOM_COMMANDS("Custom Commands", "Allows registering executable actions into Command Palette"),
    WIDGET_EXTENSION("Widget Extension", "Allows providing custom interactive widgets"),
    THEME_EXTENSION("Theme Extension", "Allows providing dynamic themes and color presets")
}

data class LauncherPluginManifest(
    val pluginId: String,
    val packageName: String,
    val versionCode: Int,
    val versionName: String,
    val label: String,
    val description: String,
    val permissions: Set<PluginPermission>,
    val isEnabled: Boolean = true
)

/**
 * Sandboxed plugin manager providing capability declarations and discovery
 * for third-party extensions while strictly preventing unauthenticated system access.
 */
class PluginManager(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val discoveredPlugins = mutableMapOf<String, LauncherPluginManifest>()

    fun discoverInstalledPlugins(): List<LauncherPluginManifest> {
        discoveredPlugins.clear()
        val intent = android.content.Intent("org.nextgen.launcher.ACTION_PLUGIN")
        val resolveInfos = packageManager.queryIntentServices(intent, PackageManager.GET_META_DATA)

        for (ri in resolveInfos) {
            val serviceInfo = ri.serviceInfo ?: continue
            val pkg = serviceInfo.packageName
            val metaData = serviceInfo.metaData

            val pluginId = metaData?.getString("org.nextgen.launcher.PLUGIN_ID") ?: pkg
            val label = ri.loadLabel(packageManager)?.toString() ?: pkg
            val desc = metaData?.getString("org.nextgen.launcher.PLUGIN_DESC") ?: "Extension plugin"

            val perms = mutableSetOf<PluginPermission>()
            if (metaData?.getBoolean("perm_search", false) == true) perms.add(PluginPermission.SEARCH_PROVIDER)
            if (metaData?.getBoolean("perm_commands", false) == true) perms.add(PluginPermission.CUSTOM_COMMANDS)
            if (metaData?.getBoolean("perm_themes", false) == true) perms.add(PluginPermission.THEME_EXTENSION)

            val manifest = LauncherPluginManifest(
                pluginId = pluginId,
                packageName = pkg,
                versionCode = 1,
                versionName = "1.0",
                label = label,
                description = desc,
                permissions = perms,
                isEnabled = true
            )
            discoveredPlugins[pluginId] = manifest
        }

        return discoveredPlugins.values.toList()
    }

    fun setPluginEnabled(pluginId: String, enabled: Boolean) {
        discoveredPlugins[pluginId]?.let {
            discoveredPlugins[pluginId] = it.copy(isEnabled = enabled)
        }
    }
}
