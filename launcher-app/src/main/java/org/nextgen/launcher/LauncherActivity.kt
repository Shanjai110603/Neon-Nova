package org.nextgen.launcher

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.gestures.GestureAction
import org.nextgen.launcher.features.gestures.GestureDispatcher
import org.nextgen.launcher.features.gestures.GestureRecognizer
import org.nextgen.launcher.features.gestures.GestureType
import org.nextgen.launcher.ui.AppDrawerView
import org.nextgen.launcher.ui.CommandPaletteView
import org.nextgen.launcher.ui.DockView
import org.nextgen.launcher.ui.SearchOverlayView
import org.nextgen.launcher.ui.SettingsSheetView
import org.nextgen.launcher.ui.WorkspaceView

/**
 * Primary Launcher Activity acting as the system interface layer.
 * Implements high-performance view hierarchy, touch gesture dispatching,
 * responsive desktop/tablet modes, and complete hardware keyboard controls.
 */
class LauncherActivity : AppCompatActivity(), GestureDispatcher.GestureCallbacks {

    private val app by lazy { application as LauncherApplication }

    private lateinit var rootContainer: FrameLayout
    private lateinit var workspaceView: WorkspaceView
    private lateinit var dockView: DockView
    private lateinit var searchOverlay: SearchOverlayView
    private lateinit var commandPalette: CommandPaletteView
    private lateinit var appDrawer: AppDrawerView
    private lateinit var settingsSheet: SettingsSheetView

    private lateinit var gestureRecognizer: GestureRecognizer
    private lateinit var gestureDispatcher: GestureDispatcher

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Set edge-to-edge transparent system bars
        window.setFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
        }

        gestureDispatcher = GestureDispatcher(this, app.platformBridge, this)
        gestureRecognizer = GestureRecognizer(this) { gestureType ->
            handleGesture(gestureType)
        }

        setupViewHierarchy()
        observeState()
    }

    private fun setupViewHierarchy() {
        rootContainer = object : FrameLayout(this) {
            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                // If an overlay is active, let it consume touches
                if (isAnyOverlayOpen()) {
                    return super.dispatchTouchEvent(ev)
                }
                gestureRecognizer.onTouchEvent(ev)
                return super.dispatchTouchEvent(ev)
            }
        }
        rootContainer.setBackgroundColor(Color.TRANSPARENT)

        // 1. Workspace View
        workspaceView = WorkspaceView(this).apply {
            setupPages(3, columns = 5, rows = 6)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        rootContainer.addView(workspaceView)

        // 2. Dock View
        val dockHeightPx = (88 * resources.displayMetrics.density).toInt()
        val dockMarginPx = (16 * resources.displayMetrics.density).toInt()
        val dockBottomMarginPx = (24 * resources.displayMetrics.density).toInt()

        dockView = DockView(this).apply {
            val lp = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dockHeightPx
            ).apply {
                gravity = Gravity.BOTTOM
                setMargins(dockMarginPx, 0, dockMarginPx, dockBottomMarginPx)
            }
            layoutParams = lp
        }
        rootContainer.addView(dockView)

        // 3. Search Overlay View
        searchOverlay = SearchOverlayView(this).apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            onCloseRequested = { closeAllOverlays() }
            onResultClicked = { result ->
                result.onClick(this@LauncherActivity)
                closeAllOverlays()
            }
            searchEditText.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val query = s?.toString().orEmpty()
                    lifecycleScope.launch {
                        app.searchEngine.query(query)
                    }
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        rootContainer.addView(searchOverlay)

        // 4. Command Palette View
        commandPalette = CommandPaletteView(this).apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setup(app.commandRegistry, app.commandParser)
            onCloseRequested = { closeAllOverlays() }
        }
        rootContainer.addView(commandPalette)

        // 5. App Drawer View
        appDrawer = AppDrawerView(this).apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setup(app.drawerController, app.iconEngine)
            onAppClick = { appInfo ->
                app.appRepository.launchApp(this@LauncherActivity, appInfo)
                closeAllOverlays()
            }
            onAppLongClick = { appInfo, anchorView ->
                showAppContextMenu(appInfo, anchorView)
            }
        }
        rootContainer.addView(appDrawer)

        // 6. Settings Sheet View
        settingsSheet = SettingsSheetView(this).apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            settingsRepository = app.settingsRepository
            onCloseRequested = { closeAllOverlays() }
        }
        rootContainer.addView(settingsSheet)

        setContentView(rootContainer)
    }

    private fun observeState() {
        // Observe installed applications
        lifecycleScope.launch {
            app.appRepository.appsFlow.collectLatest { apps ->
                refreshWorkspaceAndDock(apps)
                appDrawer.refreshAppsList()
            }
        }

        // Observe search results
        lifecycleScope.launch {
            app.searchEngine.searchResults.collectLatest { results ->
                searchOverlay.submitResults(results)
            }
        }

        // Observe workspace items
        lifecycleScope.launch {
            app.workspaceLayoutManager.workspaceItems.collectLatest {
                refreshWorkspaceAndDock(app.appRepository.appsFlow.value)
            }
        }

        // Observe dock items
        lifecycleScope.launch {
            app.workspaceLayoutManager.dockItems.collectLatest {
                refreshWorkspaceAndDock(app.appRepository.appsFlow.value)
            }
        }
    }

    private fun refreshWorkspaceAndDock(apps: List<AppInfo>) {
        val workspaceItems = app.workspaceLayoutManager.workspaceItems.value
        val dockItems = app.workspaceLayoutManager.dockItems.value.filterIsInstance<WorkspaceItem.AppIcon>()

        workspaceView.bindPageItems(
            allItems = workspaceItems,
            allApps = apps,
            iconEngine = app.iconEngine,
            widgetManager = app.widgetManager,
            onAppClick = { appInfo -> app.appRepository.launchApp(this, appInfo) },
            onAppLongClick = { appInfo, anchorView -> showAppContextMenu(appInfo, anchorView) },
            onFolderClick = { folder -> openFolder(folder) }
        )

        dockView.setDockApps(
            dockItems = dockItems,
            allApps = apps,
            iconEngine = app.iconEngine,
            onAppClick = { appInfo -> app.appRepository.launchApp(this, appInfo) },
            onDrawerClick = { onOpenAppDrawer() }
        )
    }

    private fun showAppContextMenu(appInfo: AppInfo, anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add("App Info")
        popup.menu.add("Hide App")
        popup.menu.add("Uninstall")

        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.title) {
                "App Info" -> app.appRepository.openAppInfo(this, appInfo.packageName)
                "Hide App" -> {
                    app.appRepository.setAppHidden(appInfo.packageName, true)
                    Toast.makeText(this, "${appInfo.displayLabel} hidden", Toast.LENGTH_SHORT).show()
                }
                "Uninstall" -> app.appRepository.requestUninstall(this, appInfo.packageName)
            }
            true
        }
        popup.show()
    }

    private fun openFolder(folder: WorkspaceItem.Folder) {
        val apps = app.appRepository.appsFlow.value
        val folderApps = folder.items.mapNotNull { item ->
            apps.firstOrNull { it.packageName == item.packageName }
        }

        val titles = folderApps.map { it.displayLabel }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(folder.title)
            .setItems(titles) { _, which ->
                app.appRepository.launchApp(this, folderApps[which])
            }
            .setPositiveButton("Close", null)
            .show()
    }

    private fun handleGesture(type: GestureType) {
        when (type) {
            GestureType.SWIPE_UP -> gestureDispatcher.dispatchAction(GestureAction.OPEN_APP_DRAWER)
            GestureType.SWIPE_DOWN -> gestureDispatcher.dispatchAction(GestureAction.OPEN_SEARCH)
            GestureType.DOUBLE_TAP -> gestureDispatcher.dispatchAction(GestureAction.OPEN_COMMAND_PALETTE)
            GestureType.TRIPLE_TAP -> gestureDispatcher.dispatchAction(GestureAction.LOCK_DEVICE)
            GestureType.TWO_FINGER_SWIPE_DOWN -> gestureDispatcher.dispatchAction(GestureAction.OPEN_NOTIFICATIONS)
            GestureType.PINCH_IN -> onOpenSettings()
            else -> Unit
        }
    }

    // GestureDispatcher.GestureCallbacks
    override fun onOpenAppDrawer() {
        closeAllOverlays()
        appDrawer.visibility = View.VISIBLE
    }

    override fun onOpenSearch() {
        closeAllOverlays()
        searchOverlay.visibility = View.VISIBLE
        searchOverlay.searchEditText.requestFocus()
    }

    override fun onOpenCommandPalette() {
        closeAllOverlays()
        commandPalette.visibility = View.VISIBLE
        commandPalette.commandEditText.requestFocus()
    }

    override fun onOpenSettings() {
        closeAllOverlays()
        settingsSheet.visibility = View.VISIBLE
    }

    override fun onSwitchProfile() {
        app.profileManager.cycleNextProfile()
        val current = app.profileManager.activeProfile.value
        Toast.makeText(this, "Profile: ${current.iconEmoji} ${current.name}", Toast.LENGTH_SHORT).show()
    }

    private fun isAnyOverlayOpen(): Boolean {
        return searchOverlay.visibility == View.VISIBLE ||
                commandPalette.visibility == View.VISIBLE ||
                appDrawer.visibility == View.VISIBLE ||
                settingsSheet.visibility == View.VISIBLE
    }

    private fun closeAllOverlays(): Boolean {
        var closedAny = false
        if (searchOverlay.visibility == View.VISIBLE) {
            searchOverlay.visibility = View.GONE
            closedAny = true
        }
        if (commandPalette.visibility == View.VISIBLE) {
            commandPalette.visibility = View.GONE
            closedAny = true
        }
        if (appDrawer.visibility == View.VISIBLE) {
            appDrawer.visibility = View.GONE
            closedAny = true
        }
        if (settingsSheet.visibility == View.VISIBLE) {
            settingsSheet.visibility = View.GONE
            closedAny = true
        }
        return closedAny
    }

    override fun onBackPressed() {
        if (closeAllOverlays()) {
            return
        }
        if (workspaceView.currentPage != 0) {
            workspaceView.snapToPage(0)
            return
        }
        // Do not call super.onBackPressed() on home screen
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        // Home key pressed -> return to home page
        closeAllOverlays()
        workspaceView.snapToPage(0)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null) {
            val handled = app.desktopModeManager.handleKeyEvent(
                event = event,
                onOpenSearch = { onOpenSearch() },
                onOpenCommandPalette = { onOpenCommandPalette() },
                onCloseOverlay = { closeAllOverlays() }
            )
            if (handled) return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onStart() {
        super.onStart()
        app.widgetManager.startListening()
    }

    override fun onStop() {
        super.onStop()
        app.widgetManager.stopListening()
    }
}
