package org.nextgen.launcher.core.data

import java.util.concurrent.ConcurrentHashMap
import android.graphics.drawable.Drawable
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.nextgen.launcher.core.model.AppCategory
import org.nextgen.launcher.core.model.AppInfo

/**
 * Contract for application discovery, query, lifecycle monitoring, and launching.
 */
interface AppRepository {
    /** Launchable, non-hidden apps sorted by label. */
    val appsFlow: StateFlow<List<AppInfo>>
    val hiddenAppsFlow: StateFlow<List<AppInfo>>

    /** False until the first catalog load has finished. */
    val isLoaded: StateFlow<Boolean>

    suspend fun refreshApps()
    fun launchApp(context: Context, app: AppInfo): Boolean
    fun openAppInfo(context: Context, app: AppInfo)
    fun requestUninstall(context: Context, app: AppInfo): Boolean
    fun setAppHidden(app: AppInfo, hidden: Boolean)
    fun setCustomLabel(app: AppInfo, customLabel: String?)

    /** [key] as understood by the icon engine; null for the app's own icon. */
    fun setCustomIcon(app: AppInfo, key: String?)

    /** True unless the package is known to be gone; paused or locked profiles count as installed. */
    fun isInstalled(packageName: String, userSerial: Long): Boolean

    /** Long-press shortcuts. Empty unless this app is the default launcher. */
    fun getShortcuts(app: AppInfo): List<ShortcutInfo>
    fun launchShortcut(packageName: String, shortcutId: String, userSerial: Long): Boolean

    /** Picture of a pinned shortcut, or null when it is no longer available. */
    fun getShortcutIcon(packageName: String, shortcutId: String, userSerial: Long): Drawable?

    /** Hidden apps, custom labels and launch counts, for backups. */
    fun exportState(): JSONObject
    suspend fun importState(json: JSONObject)

    fun getFrequentlyUsedApps(limit: Int = 8): List<AppInfo> =
        appsFlow.value.filter { it.launchCount > 0 }.sortedByDescending { it.launchCount }.take(limit)
}

class DefaultAppRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val store: AppStateStore = AppStateStore(context)
) : AppRepository {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val refreshLock = Mutex()
    private val ownerSerial = userManager.getSerialNumberForUser(Process.myUserHandle())

    private val _appsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
    override val appsFlow: StateFlow<List<AppInfo>> = _appsFlow.asStateFlow()

    private val _hiddenAppsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
    override val hiddenAppsFlow: StateFlow<List<AppInfo>> = _hiddenAppsFlow.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    override val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refreshAsync()
        override fun onPackageAdded(packageName: String, user: UserHandle) = refreshAsync()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refreshAsync()
        override fun onPackagesAvailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = refreshAsync()
        override fun onPackagesUnavailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = refreshAsync()
        override fun onPackagesSuspended(names: Array<out String>, user: UserHandle) = refreshAsync()
        override fun onPackagesUnsuspended(names: Array<out String>, user: UserHandle) = refreshAsync()
    }

    init {
        launcherApps.registerCallback(packageCallback, Handler(Looper.getMainLooper()))
        refreshAsync()
    }

    private fun refreshAsync() {
        scope.launch { refreshApps() }
    }

    override suspend fun refreshApps() = withContext(ioDispatcher) {
        refreshLock.withLock {
            val loaded = mutableListOf<AppInfo>()
            for (user in launcherApps.profiles) {
                try {
                    loaded += loadProfile(user)
                } catch (e: Exception) {
                    // A locked or misbehaving profile must not hide the other profiles' apps.
                    Log.w(TAG, "Could not load apps for $user", e)
                }
            }
            publish(loaded)
            _isLoaded.value = true
        }
    }

    private fun loadProfile(user: UserHandle): List<AppInfo> {
        val serial = userManager.getSerialNumberForUser(user)
        return launcherApps.getActivityList(null, user)
            .filter { it.applicationInfo.packageName != context.packageName }
            .map { activity ->
                val info = activity.applicationInfo
                val id = AppInfo.idOf(info.packageName, activity.name, serial)
                AppInfo(
                    id = id,
                    packageName = info.packageName,
                    activityName = activity.name,
                    label = activity.label?.toString() ?: info.packageName,
                    customLabel = store.label(id),
                    customIconKey = store.icon(id),
                    icon = try { activity.getIcon(0) } catch (_: Exception) { null },
                    isSystemApp = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                    isWorkProfile = serial != ownerSerial,
                    isHidden = store.isHidden(id),
                    category = AppCategory.fromApplicationInfo(info),
                    firstInstallTime = activity.firstInstallTime,
                    launchCount = store.launchCount(id),
                    userHandle = user,
                    userSerial = if (serial == ownerSerial) AppInfo.OWNER else serial
                )
            }
    }

    private fun publish(apps: List<AppInfo>) {
        val (hidden, visible) = apps.sortedBy { it.displayLabel.lowercase() }.partition { it.isHidden }
        _appsFlow.value = visible
        _hiddenAppsFlow.value = hidden
    }

    /** Applies a state change immediately, without re-reading every icon from the package manager. */
    private fun updateApp(id: String, change: (AppInfo) -> AppInfo) {
        scope.launch {
            refreshLock.withLock {
                publish((_appsFlow.value + _hiddenAppsFlow.value).map { if (it.id == id) change(it) else it })
            }
        }
    }

    override fun launchApp(context: Context, app: AppInfo): Boolean = try {
        launcherApps.startMainActivity(app.componentName, app.userHandle ?: Process.myUserHandle(), null, null)
        store.recordLaunch(app.id)
        updateApp(app.id) { it.copy(launchCount = store.launchCount(app.id)) }
        true
    } catch (e: Exception) {
        Log.w(TAG, "Could not launch ${app.packageName}", e)
        false
    }

    override fun openAppInfo(context: Context, app: AppInfo) {
        try {
            launcherApps.startAppDetailsActivity(app.componentName, app.userHandle ?: Process.myUserHandle(), null, null)
        } catch (_: Exception) {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    override fun requestUninstall(context: Context, app: AppInfo): Boolean = try {
        context.startActivity(
            Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
                .putExtra(Intent.EXTRA_USER, app.userHandle ?: Process.myUserHandle())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (e: Exception) {
        Log.w(TAG, "Could not open the uninstaller for ${app.packageName}", e)
        false
    }

    override fun setAppHidden(app: AppInfo, hidden: Boolean) {
        store.setHidden(app.id, hidden)
        updateApp(app.id) { it.copy(isHidden = hidden) }
    }

    override fun setCustomLabel(app: AppInfo, customLabel: String?) {
        store.setLabel(app.id, customLabel)
        updateApp(app.id) { it.copy(customLabel = store.label(app.id)) }
    }

    override fun setCustomIcon(app: AppInfo, key: String?) {
        store.setIcon(app.id, key)
        updateApp(app.id) { it.copy(customIconKey = key) }
    }

    override fun isInstalled(packageName: String, userSerial: Long): Boolean {
        val user = userFor(userSerial) ?: return false
        // A paused or locked profile cannot be asked, so its apps are assumed to still be there.
        if (userSerial != AppInfo.OWNER && (userManager.isQuietModeEnabled(user) || !userManager.isUserUnlocked(user))) return true
        return try {
            // The flag also matches apps on unmounted storage, which must keep their icons.
            val info = launcherApps.getApplicationInfo(packageName, PackageManager.MATCH_UNINSTALLED_PACKAGES, user)
            info != null && (info.flags and ApplicationInfo.FLAG_INSTALLED) != 0
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            true
        }
    }

    override fun getShortcuts(app: AppInfo): List<ShortcutInfo> = try {
        if (!launcherApps.hasShortcutHostPermission()) {
            emptyList()
        } else {
            val query = LauncherApps.ShortcutQuery()
                .setPackage(app.packageName)
                .setActivity(app.componentName)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                )
            launcherApps.getShortcuts(query, app.userHandle ?: Process.myUserHandle())
                .orEmpty().filter { it.isEnabled }.sortedBy { it.rank }.take(4)
        }
    } catch (_: Exception) {
        emptyList()
    }

    override fun launchShortcut(packageName: String, shortcutId: String, userSerial: Long): Boolean = try {
        launcherApps.startShortcut(packageName, shortcutId, null, null, userFor(userSerial) ?: Process.myUserHandle())
        true
    } catch (_: Exception) {
        false
    }

    private val shortcutIcons = ConcurrentHashMap<String, Drawable>()

    override fun getShortcutIcon(packageName: String, shortcutId: String, userSerial: Long): Drawable? {
        val key = "$packageName/$shortcutId#$userSerial"
        shortcutIcons[key]?.let { return it }
        val user = userFor(userSerial) ?: return null
        return try {
            val query = LauncherApps.ShortcutQuery().setPackage(packageName).setShortcutIds(listOf(shortcutId))
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            launcherApps.getShortcuts(query, user)?.firstOrNull()
                ?.let { launcherApps.getShortcutIconDrawable(it, 0) }
                ?.also { shortcutIcons[key] = it }
        } catch (_: SecurityException) {
            null // not the default launcher
        } catch (_: IllegalStateException) {
            null // profile is locked
        }
    }

    override fun exportState(): JSONObject = store.export()

    override suspend fun importState(json: JSONObject) {
        withContext(ioDispatcher) { store.import(json) }
        refreshApps()
    }

    private fun userFor(serial: Long): UserHandle? =
        if (serial == AppInfo.OWNER) Process.myUserHandle() else userManager.getUserForSerialNumber(serial)

    private companion object {
        const val TAG = "AppRepository"
    }
}
