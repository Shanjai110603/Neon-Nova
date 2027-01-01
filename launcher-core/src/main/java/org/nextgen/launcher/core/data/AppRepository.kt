package org.nextgen.launcher.core.data

import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nextgen.launcher.core.model.AppCategory
import org.nextgen.launcher.core.model.AppInfo

/**
 * Contract for application discovery, query, lifecycle monitoring, and launching.
 */
interface AppRepository {
    val appsFlow: StateFlow<List<AppInfo>>
    val hiddenAppsFlow: StateFlow<List<AppInfo>>

    suspend fun refreshApps()
    fun launchApp(context: Context, app: AppInfo): Boolean
    fun openAppInfo(context: Context, packageName: String)
    fun requestUninstall(context: Context, packageName: String)
    fun setAppHidden(packageName: String, hidden: Boolean)
    fun setCustomLabel(packageName: String, customLabel: String?)
    fun getFrequentlyUsedApps(limit: Int = 8): List<AppInfo>
    fun getRecentlyInstalledApps(limit: Int = 8): List<AppInfo>
}

class DefaultAppRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AppRepository {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val packageManager: PackageManager = context.packageManager
    private val launcherApps: LauncherApps? = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps

    private val _appsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
    override val appsFlow: StateFlow<List<AppInfo>> = _appsFlow.asStateFlow()

    private val _hiddenAppsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
    override val hiddenAppsFlow: StateFlow<List<AppInfo>> = _hiddenAppsFlow.asStateFlow()

    private val hiddenPackages = mutableSetOf<String>()
    private val customLabels = mutableMapOf<String, String>()
    private val launchFrequencies = mutableMapOf<String, Int>()

    init {
        scope.launch {
            refreshApps()
        }
    }

    override suspend fun refreshApps() = withContext(ioDispatcher) {
        val loadedApps = mutableListOf<AppInfo>()
        val currentUser = Process.myUserHandle()

        try {
            if (launcherApps != null) {
                val profiles: List<UserHandle> = launcherApps.profiles ?: listOf(currentUser)
                for (user in profiles) {
                    val activityList: List<LauncherActivityInfo> = launcherApps.getActivityList(null, user)
                    val isWork = user != currentUser
                    for (activity in activityList) {
                        val pkgName = activity.applicationInfo.packageName
                        if (pkgName == context.packageName) continue // Exclude launcher itself

                        val isSystem = (activity.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                        val category = AppCategory.fromApplicationInfo(activity.applicationInfo)
                        val icon = try { activity.getIcon(0) } catch (_: Exception) { null }
                        val label = activity.label?.toString() ?: pkgName
                        val customLabel = customLabels[pkgName]
                        val isHidden = hiddenPackages.contains(pkgName)

                        val appInfo = AppInfo(
                            id = "$pkgName/${activity.name}",
                            packageName = pkgName,
                            activityName = activity.name,
                            label = label,
                            customLabel = customLabel,
                            icon = icon,
                            isSystemApp = isSystem,
                            isWorkProfile = isWork,
                            isHidden = isHidden,
                            category = if (isHidden) AppCategory.HIDDEN else category,
                            firstInstallTime = activity.firstInstallTime,
                            lastUpdateTime = 0L,
                            launchCount = launchFrequencies[pkgName] ?: 0,
                            userHandle = user
                        )
                        loadedApps.add(appInfo)
                    }
                }
            } else {
                // Fallback to PackageManager queryIntentActivities
                val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val resolveInfos = packageManager.queryIntentActivities(mainIntent, 0)
                for (ri in resolveInfos) {
                    val pkgName = ri.activityInfo.packageName
                    if (pkgName == context.packageName) continue

                    val label = ri.loadLabel(packageManager)?.toString() ?: pkgName
                    val icon = try { ri.loadIcon(packageManager) } catch (_: Exception) { null }
                    val isSystem = (ri.activityInfo.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                    val category = AppCategory.fromApplicationInfo(ri.activityInfo.applicationInfo)
                    val isHidden = hiddenPackages.contains(pkgName)

                    val appInfo = AppInfo(
                        id = "$pkgName/${ri.activityInfo.name}",
                        packageName = pkgName,
                        activityName = ri.activityInfo.name,
                        label = label,
                        customLabel = customLabels[pkgName],
                        icon = icon,
                        isSystemApp = isSystem,
                        isWorkProfile = false,
                        isHidden = isHidden,
                        category = if (isHidden) AppCategory.HIDDEN else category,
                        launchCount = launchFrequencies[pkgName] ?: 0,
                        userHandle = currentUser
                    )
                    loadedApps.add(appInfo)
                }
            }
        } catch (_: Exception) {
            // Graceful fallback for permission or environment constraints
        }

        loadedApps.sortBy { it.displayLabel.lowercase() }
        _appsFlow.value = loadedApps.filter { !it.isHidden }
        _hiddenAppsFlow.value = loadedApps.filter { it.isHidden }
    }

    override fun launchApp(context: Context, app: AppInfo): Boolean {
        return try {
            if (launcherApps != null && app.userHandle != null) {
                launcherApps.startMainActivity(
                    app.componentName,
                    app.userHandle,
                    null,
                    null
                )
            } else {
                val launchIntent = packageManager.getLaunchIntentForPackage(app.packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                }
                if (launchIntent != null) {
                    context.startActivity(launchIntent)
                } else {
                    val directIntent = Intent().apply {
                        component = app.componentName
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                    }
                    context.startActivity(directIntent)
                }
            }
            // Track launch frequency
            launchFrequencies[app.packageName] = (launchFrequencies[app.packageName] ?: 0) + 1
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun openAppInfo(context: Context, packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Graceful ignore
        }
    }

    override fun requestUninstall(context: Context, packageName: String) {
        try {
            val intent = Intent(Intent.ACTION_UNINSTALL_PACKAGE).apply {
                data = Uri.parse("package:$packageName")
                putExtra(Intent.EXTRA_RETURN_RESULT, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Graceful fallback
        }
    }

    override fun setAppHidden(packageName: String, hidden: Boolean) {
        if (hidden) {
            hiddenPackages.add(packageName)
        } else {
            hiddenPackages.remove(packageName)
        }
        scope.launch { refreshApps() }
    }

    override fun setCustomLabel(packageName: String, customLabel: String?) {
        if (customLabel.isNullOrBlank()) {
            customLabels.remove(packageName)
        } else {
            customLabels[packageName] = customLabel
        }
        scope.launch { refreshApps() }
    }

    override fun getFrequentlyUsedApps(limit: Int): List<AppInfo> {
        val currentApps = _appsFlow.value
        return currentApps
            .sortedByDescending { it.launchCount }
            .take(limit)
    }

    override fun getRecentlyInstalledApps(limit: Int): List<AppInfo> {
        val currentApps = _appsFlow.value
        return currentApps
            .sortedByDescending { it.firstInstallTime }
            .take(limit)
    }
}
