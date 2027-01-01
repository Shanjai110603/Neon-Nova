package org.nextgen.launcher

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityOptions
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.commands.CommandActions
import org.nextgen.launcher.features.commands.CommandExecutionResult
import org.nextgen.launcher.features.commands.CommandParser
import org.nextgen.launcher.features.commands.CommandRegistry
import org.nextgen.launcher.features.commands.RiskLevel
import org.nextgen.launcher.features.gestures.GestureAction
import org.nextgen.launcher.features.gestures.GestureDispatcher
import org.nextgen.launcher.features.gestures.GestureRecognizer
import org.nextgen.launcher.features.gestures.GestureType
import org.nextgen.launcher.features.profiles.DefaultProfiles
import org.nextgen.launcher.features.search.SearchResultType
import org.nextgen.launcher.features.settings.LauncherUiState
import org.nextgen.launcher.features.settings.SettingsActions
import org.nextgen.launcher.features.widgets.WidgetManager
import org.nextgen.launcher.features.workspace.DragAction
import org.nextgen.launcher.features.workspace.LayoutState
import org.nextgen.launcher.features.workspace.WorkspaceLayoutManager
import org.nextgen.launcher.ui.AppDrawerView
import org.nextgen.launcher.ui.AppIconView
import org.nextgen.launcher.ui.CommandPaletteView
import org.nextgen.launcher.ui.DockView
import org.nextgen.launcher.ui.DragLayer
import org.nextgen.launcher.ui.FolderView
import org.nextgen.launcher.ui.HiddenAppsView
import org.nextgen.launcher.ui.HomeContent
import org.nextgen.launcher.ui.HomeItemViews
import org.nextgen.launcher.ui.MenuEntry
import org.nextgen.launcher.ui.OverlayView
import org.nextgen.launcher.ui.PageIndicatorView
import org.nextgen.launcher.ui.SearchOverlayView
import org.nextgen.launcher.ui.SettingsSheetView
import org.nextgen.launcher.ui.WidgetChoice
import org.nextgen.launcher.ui.WidgetPickerView
import org.nextgen.launcher.ui.WidgetResizeView
import org.nextgen.launcher.ui.WorkspaceView
import org.nextgen.launcher.ui.boundsIn
import org.nextgen.launcher.ui.dp
import org.nextgen.launcher.ui.iconButton
import org.nextgen.launcher.ui.ripple
import org.nextgen.launcher.ui.rounded
import org.nextgen.launcher.ui.text
import org.nextgen.launcher.ui.withAlpha

/**
 * The home screen. Wires views to state; layout rules live in [WorkspaceLayoutManager] and touch
 * handling in [DragLayer].
 */
class LauncherActivity : AppCompatActivity(), GestureDispatcher.GestureCallbacks, DragLayer.Host, CommandActions, SettingsActions {

    private val app by lazy { application as LauncherApplication }
    private val layouts by lazy { app.workspaceLayoutManager }

    lateinit var dragLayer: DragLayer
        private set
    lateinit var workspace: WorkspaceView
        private set
    lateinit var dock: DockView
        private set
    lateinit var drawer: AppDrawerView
        private set
    lateinit var search: SearchOverlayView
        private set
    lateinit var palette: CommandPaletteView
        private set
    lateinit var settings: SettingsSheetView
        private set
    lateinit var folder: FolderView
        private set
    lateinit var hiddenApps: HiddenAppsView
        private set
    lateinit var widgetPicker: WidgetPickerView
        private set
    private lateinit var pageIndicator: PageIndicatorView
    private lateinit var searchBar: LinearLayout
    private lateinit var resizeFrame: WidgetResizeView
    private lateinit var undoBar: LinearLayout
    private lateinit var itemViews: HomeItemViews
    private lateinit var gestureDispatcher: GestureDispatcher

    /** Bottom to top. */
    private val overlays: List<OverlayView> by lazy { listOf(drawer, folder, search, palette, settings, hiddenApps, widgetPicker) }

    private var ui = LauncherUiState()
    private var content = HomeContent()
    private var hasExtraPage = false
    private val query = MutableStateFlow("")
    private val hideUndo = Runnable { undoBar.visibility = View.GONE }

    /** Widget id waiting for the bind dialog or the widget's own setup screen. */
    private var pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) configureWidget() else discardPendingWidget()
    }
    private val systemScreen = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { settings.render() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // Phones use the portrait layout only; a separate landscape layout is planned.
        if (resources.configuration.smallestScreenWidthDp < TABLET_WIDTH_DP) {
            @SuppressLint("SourceLockedOrientationActivity")
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        pendingWidgetId = savedInstanceState?.getInt(KEY_PENDING_WIDGET, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID

        buildViews()
        observeState()
        onBackPressedDispatcher.addCallback(this) { goBack() } // home is the root, so Back never leaves it
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_PENDING_WIDGET, pendingWidgetId)
    }

    // region Views

    private fun buildViews() {
        gestureDispatcher = GestureDispatcher(app.platformBridge, this)
        val recognizer = GestureRecognizer(
            this,
            waitForTripleTap = { GestureType.TRIPLE_TAP.actionIn(ui.settings.gestures) != GestureAction.NONE },
            onGestureDetected = { gestureDispatcher.dispatchAction(it.actionIn(ui.settings.gestures)) }
        )
        itemViews = HomeItemViews(this, app.iconEngine, app.widgetManager, ::onItemClick, ::onItemLongClick)
        workspace = WorkspaceView(this).apply {
            onPageChanged = { pageIndicator.show(pageCount, currentPage) }
            onEmptySpaceLongClick = ::showHomeMenu
        }
        pageIndicator = PageIndicatorView(this)
        dock = DockView(this)
        searchBar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text(15f).apply {
                text = "Search"
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(20), 0, 0, 0)
                setOnClickListener { onOpenSearch() }
            }, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
            addView(iconButton(R.drawable.ic_apps, "All apps") { onOpenAppDrawer() })
        }

        val icons = app.iconEngine
        drawer = AppDrawerView(this, icons, ::launch, ::showDrawerMenu)
        folder = FolderView(
            this, icons,
            onAppClick = { launch(content.appFor(it)) },
            onAppLongClick = ::showItemMenu,
            onRename = ::renameFolder
        )
        search = SearchOverlayView(this, icons, ::suggestedApps, ::launch).apply { onQueryChanged = { query.value = it } }
        palette = CommandPaletteView(this, CommandParser(CommandRegistry(app.platformBridge, this)), ::runCommand)
        settings = SettingsSheetView(this) { category, state -> app.settingsRepository.itemsFor(category, state, this) }
        hiddenApps = HiddenAppsView(this, icons) { hidden, row ->
            dragLayer.showMenu(row.boundsIn(dragLayer), listOf(
                MenuEntry(R.drawable.ic_open, "Open") { launch(hidden) },
                MenuEntry(R.drawable.ic_show, "Unhide") { app.appRepository.setAppHidden(hidden, false) }
            ))
        }
        widgetPicker = WidgetPickerView(this, ::loadWidgetPreview, ::addWidget)
        resizeFrame = WidgetResizeView(this)
        undoBar = buildUndoBar()

        dragLayer = DragLayer(this, workspace, dock, recognizer, this)
        dragLayer.addView(workspace, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        dragLayer.addView(pageIndicator, FrameLayout.LayoutParams(MATCH_PARENT, dp(20), Gravity.BOTTOM))
        dragLayer.addView(dock, FrameLayout.LayoutParams(MATCH_PARENT, dp(DOCK_DP), Gravity.BOTTOM))
        dragLayer.addView(searchBar, FrameLayout.LayoutParams(MATCH_PARENT, dp(SEARCH_DP), Gravity.BOTTOM))
        dragLayer.addView(resizeFrame, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        for (overlay in overlays) {
            overlay.onOpenChanged = ::onOverlaysChanged
            dragLayer.addView(overlay, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        dragLayer.addView(undoBar, FrameLayout.LayoutParams(WRAP_CONTENT, dp(48), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        dragLayer.addTopLayers()
        dragLayer.menu.onVisibilityChanged = ::updateAccessibility
        folder.onKeyboardWanted = ::showKeyboard
        search.onKeyboardWanted = ::showKeyboard
        palette.onKeyboardWanted = ::showKeyboard

        setContentView(dragLayer)
        applyInsets(Rect(), 0)
        ViewCompat.setOnApplyWindowInsetsListener(dragLayer) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            applyInsets(Rect(bars.left, bars.top, bars.right, bars.bottom), keyboard)
            WindowInsetsCompat.CONSUMED
        }
    }

    private fun applyInsets(bars: Rect, keyboard: Int) {
        fun View.margins(left: Int, top: Int, right: Int, bottom: Int) {
            (layoutParams as FrameLayout.LayoutParams).setMargins(left, top, right, bottom)
            requestLayout()
        }
        val side = dp(12)
        var bottom = bars.bottom + dp(10)
        searchBar.margins(bars.left + side, 0, bars.right + side, bottom)
        bottom += dp(SEARCH_DP) + dp(8)
        dock.margins(bars.left + side, 0, bars.right + side, bottom)
        bottom += dp(DOCK_DP) + dp(2)
        pageIndicator.margins(0, 0, 0, bottom)
        undoBar.margins(0, 0, 0, bottom)
        bottom += dp(20)
        workspace.margins(bars.left, bars.top + dp(8), bars.right, bottom)
        for (overlay in overlays) overlay.applyInsets(bars.left, bars.top, bars.right, maxOf(bars.bottom, keyboard))
        dragLayer.applyInsets(bars.left, bars.top, bars.right, bars.bottom)
    }

    private fun buildUndoBar() = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        visibility = View.GONE
        setPadding(dp(20), 0, dp(4), 0)
        addView(text(14f).apply { text = "Removed from home" })
        addView(text(14f, bold = true).apply {
            text = "Undo"
            gravity = Gravity.CENTER
            setPadding(dp(16), 0, dp(16), 0)
            setOnClickListener {
                hideUndo.run()
                layouts.undo()
            }
        }, LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT))
    }

    private fun showUndo() {
        undoBar.visibility = View.VISIBLE
        undoBar.removeCallbacks(hideUndo)
        undoBar.postDelayed(hideUndo, UNDO_MS)
    }

    private fun applyTheme() {
        val theme = ui.theme
        for (overlay in overlays) overlay.applyState(ui)
        searchBar.background = rounded(theme.dockBackground, dp(24), theme.cardBorder.withAlpha(0x40))
        // Translucent over the wallpaper, so a light theme still needs its own dark text.
        (searchBar.getChildAt(0) as android.widget.TextView).apply {
            setTextColor(theme.textPrimary)
            background = ripple(theme, radiusPx = dp(24))
        }
        (searchBar.getChildAt(1) as ImageView).setColorFilter(theme.textPrimary)
        undoBar.background = rounded(theme.surface, dp(24), theme.cardBorder)
        (undoBar.getChildAt(0) as android.widget.TextView).setTextColor(theme.textPrimary)
        (undoBar.getChildAt(1) as android.widget.TextView).setTextColor(theme.primary)
        updateSystemBars()
    }

    private fun onOverlaysChanged() {
        resizeFrame.dismiss()
        // Overlays are slightly translucent; only the wallpaper should show through them.
        val homeAlpha = if (overlays.any { it.isOpen && it != folder }) 0f else 1f
        for (view in listOf<View>(workspace, pageIndicator, dock, searchBar)) {
            view.animate().cancel()
            if (ui.reducedMotion) view.alpha = homeAlpha else view.animate().alpha(homeAlpha).setDuration(160).start()
        }
        updateSystemBars()
        updateAccessibility()
    }

    private fun updateSystemBars() {
        val covered = overlays.any { it.isOpen && it != folder }
        WindowCompat.getInsetsController(window, dragLayer).apply {
            isAppearanceLightStatusBars = covered && ui.theme.isLight
            isAppearanceLightNavigationBars = covered && ui.theme.isLight
        }
    }

    /** Screen readers should only see the topmost layer. */
    private fun updateAccessibility() {
        val top: View? = if (dragLayer.menu.isShowing) dragLayer.menu else overlays.lastOrNull { it.isOpen }
        for (view in listOf<View>(workspace, pageIndicator, dock, searchBar) + overlays) {
            view.importantForAccessibility =
                if (top == null || view == top) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                else View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
    }

    private fun showKeyboard(field: EditText, show: Boolean) {
        val controller = WindowCompat.getInsetsController(window, field)
        if (show) field.post { controller.show(WindowInsetsCompat.Type.ime()) } else controller.hide(WindowInsetsCompat.Type.ime())
    }

    // endregion
    // region State

    private fun observeState() {
        lifecycleScope.launch {
            app.uiState.collect { state ->
                ui = state
                applyTheme()
                if (app.isLayoutReady.value) layouts.fitToGrid(state.settings.gridColumns, state.settings.gridRows)
                refreshHome()
                drawer.submitApps(app.drawerApps())
            }
        }
        lifecycleScope.launch {
            combine(app.isLayoutReady, layouts.state, app.appRepository.appsFlow) { ready, _, _ -> ready }.collect { ready ->
                if (ready) refreshHome()
            }
        }
        lifecycleScope.launch {
            combine(app.appRepository.appsFlow, app.appRepository.hiddenAppsFlow) { _, hidden -> hidden }.collect { hidden ->
                drawer.submitApps(app.drawerApps())
                if (hiddenApps.isOpen) hiddenApps.submit(hidden)
            }
        }
        lifecycleScope.launch {
            query.collectLatest { text ->
                val results = withContext(Dispatchers.Default) { app.searchEngine.query(text) }
                search.submitResults(text, results)
            }
        }
    }

    private fun refreshHome(draggedItemId: String? = content.draggedItemId) {
        content = HomeContent(app.appRepository.appsFlow.value, ui, draggedItemId)
        if (!app.isLayoutReady.value) return
        val state = layouts.state.value
        workspace.bind(state, content, itemViews, hasExtraPage)
        dock.bind(state.dock, content, itemViews)
        itemViews.forgetWidgetsExcept(state.items.filterIsInstance<WorkspaceItem.Widget>().map { it.appWidgetId }.toSet())
        folder.folderId?.let { id ->
            val open = state.find(id) as? WorkspaceItem.Folder
            if (open != null) folder.bind(open, content) else folder.close()
        }
    }

    private fun suggestedApps(): List<AppInfo> {
        val visible = app.visibleApps()
        return visible.filter { it.launchCount > 0 }.sortedByDescending { it.launchCount }.take(6)
    }

    // endregion
    // region Items

    private fun launch(target: AppInfo) {
        if (!app.appRepository.launchApp(this, target)) toast("${target.displayLabel} isn't available right now")
    }

    private fun onItemClick(item: WorkspaceItem, view: View) {
        when (item) {
            is WorkspaceItem.AppIcon -> launch(content.appFor(item))
            is WorkspaceItem.Folder -> {
                folder.bind(item, content)
                folder.open()
            }
            is WorkspaceItem.Shortcut ->
                if (!app.appRepository.launchShortcut(item.packageName, item.shortcutId, item.userSerial)) {
                    toast("${item.label} isn't available right now")
                }
            is WorkspaceItem.Widget -> Unit
        }
    }

    private fun onItemLongClick(item: WorkspaceItem, view: View) =
        showItemMenu(item, (view as? AppIconView)?.dragVisual ?: view)

    private fun showItemMenu(item: WorkspaceItem, visual: View) {
        val locked = ui.settings.layoutLocked
        val entries = buildList {
            if (item is WorkspaceItem.AppIcon) addAll(appEntries(content.appFor(item)))
            if (item is WorkspaceItem.Widget && !locked) add(MenuEntry(R.drawable.ic_resize, "Resize") { resize(item) })
            if (!locked) add(MenuEntry(R.drawable.ic_remove, "Remove from home") { onRemove(item) })
        }
        if (entries.isEmpty()) return toast("The layout is locked")
        dragLayer.showMenu(visual.boundsIn(dragLayer), entries, item.takeIf { !locked }, visual)
    }

    private fun showDrawerMenu(target: AppInfo, visual: View) {
        val locked = ui.settings.layoutLocked || target.isHidden
        val item = WorkspaceLayoutManager.iconFor(target)
        val entries = buildList {
            if (!locked) add(MenuEntry(R.drawable.ic_add, "Add to home") { addToHome(item) })
            addAll(appEntries(target))
        }
        dragLayer.showMenu(visual.boundsIn(dragLayer), entries, item.takeIf { !locked }, visual, isNew = true)
    }

    private fun appEntries(target: AppInfo): List<MenuEntry> = buildList {
        for (shortcut in app.appRepository.getShortcuts(target)) {
            add(MenuEntry(R.drawable.ic_open, (shortcut.shortLabel ?: shortcut.id).toString()) {
                app.appRepository.launchShortcut(target.packageName, shortcut.id, target.userSerial)
            })
        }
        add(MenuEntry(R.drawable.ic_info, "App info") { app.appRepository.openAppInfo(this@LauncherActivity, target) })
        add(MenuEntry(R.drawable.ic_edit, "Rename") { renameApp(target) })
        if (target.isHidden) {
            add(MenuEntry(R.drawable.ic_show, "Unhide") { app.appRepository.setAppHidden(target, false) })
        } else {
            add(MenuEntry(R.drawable.ic_hide, "Hide") {
                app.appRepository.setAppHidden(target, true)
                toast("Hidden. Find it under Settings, Privacy.")
            })
        }
        if (!target.isSystemApp) {
            add(MenuEntry(R.drawable.ic_delete, "Uninstall") {
                if (!app.appRepository.requestUninstall(this@LauncherActivity, target)) toast("Can't uninstall this app")
            })
        }
    }

    private fun addToHome(item: WorkspaceItem) {
        val page = layouts.addToFirstVacant(item, workspace.currentPage, ui.settings.gridColumns, ui.settings.gridRows)
        closeOverlays()
        workspace.snapToPage(page)
    }

    private fun renameApp(target: AppInfo) {
        val field = EditText(this).apply {
            setText(target.displayLabel)
            setSingleLine()
            selectAll()
        }
        val frame = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(field)
        }
        AlertDialog.Builder(this)
            .setTitle("Rename ${target.label}")
            .setView(frame)
            .setPositiveButton("Save") { _, _ -> app.appRepository.setCustomLabel(target, field.text.toString().trim()) }
            .setNeutralButton("Use original") { _, _ -> app.appRepository.setCustomLabel(target, null) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun renameFolder(folderId: String, title: String) {
        val current = layouts.state.value.find(folderId) as? WorkspaceItem.Folder ?: return
        if (current.title != title) layouts.updateItem(current.copy(title = title))
    }

    private fun showHomeMenu() {
        val locked = ui.settings.layoutLocked
        val page = workspace.currentPage
        val entries = buildList {
            if (!locked) add(MenuEntry(R.drawable.ic_widgets, "Widgets", ::openWidgetPicker))
            add(MenuEntry(R.drawable.ic_wallpaper, "Wallpaper", ::chooseWallpaper))
            add(MenuEntry(R.drawable.ic_settings, "Launcher settings", ::onOpenSettings))
            if (!locked && layouts.state.value.pageCount < WorkspaceLayoutManager.MAX_PAGES) {
                add(MenuEntry(R.drawable.ic_add, "Add page") {
                    layouts.addPage()
                    workspace.snapToPage(workspace.pageCount - 1)
                })
            }
            if (!locked && layouts.state.value.pageCount > 1) {
                add(MenuEntry(R.drawable.ic_remove, "Remove this page") { if (layouts.removePage(page)) showUndo() })
            }
        }
        val centre = Rect(workspace.left, workspace.top, workspace.right, workspace.bottom).apply { inset(width() / 2, height() / 2) }
        dragLayer.showMenu(centre, entries)
    }

    // endregion
    // region DragLayer.Host

    override val layoutState: LayoutState get() = layouts.state.value
    override val dockCapacity: Int get() = ui.settings.dockColumns
    override val theme get() = ui.theme
    override val isHomeExposed: Boolean get() = app.isLayoutReady.value && overlays.none { it.isOpen } && !resizeFrame.isShowing

    override fun onDragStarted(item: WorkspaceItem) {
        closeOverlays(animate = false)
        refreshHome(draggedItemId = item.id)
    }

    override fun onDrop(item: WorkspaceItem, action: DragAction) {
        layouts.applyDrop(item, action)
    }

    override fun onDropRejected() = toast("There's no room there")

    override fun onRemove(item: WorkspaceItem) {
        if (layouts.removeItem(item.id)) showUndo()
    }

    override fun onDragEnded() {
        hasExtraPage = false
        refreshHome(draggedItemId = null)
    }

    override fun requestExtraPage(): Boolean {
        val state = layouts.state.value
        val lastPageUsed = state.items.any { it.position.pageIndex == state.pageCount - 1 }
        if (hasExtraPage || !lastPageUsed || state.pageCount >= WorkspaceLayoutManager.MAX_PAGES) return false
        hasExtraPage = true
        refreshHome()
        return true
    }

    // endregion
    // region Widgets

    private fun openWidgetPicker() {
        widgetPicker.open()
        val columns = ui.settings.gridColumns
        val rows = ui.settings.gridRows
        val page = workspace.currentPageView
        val (cellW, cellH) = page.cellWidth to page.cellHeight
        lifecycleScope.launch {
            widgetPicker.submit(withContext(Dispatchers.IO) {
                app.widgetManager.getAllInstalledWidgetProviders().map { info ->
                    val (w, h) = WidgetManager.calculateCellSpan(info.minWidth, info.minHeight, cellW, cellH, columns, rows)
                    WidgetChoice(info, info.loadLabel(packageManager), applicationLabel(info.provider.packageName), "$w × $h")
                }.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
            })
        }
    }

    private fun applicationLabel(packageName: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        packageName
    }

    private fun loadWidgetPreview(info: AppWidgetProviderInfo, view: ImageView) {
        view.tag = info
        view.setImageDrawable(null)
        lifecycleScope.launch {
            val preview = withContext(Dispatchers.IO) {
                try {
                    info.loadPreviewImage(this@LauncherActivity, 0) ?: info.loadIcon(this@LauncherActivity, 0)
                } catch (_: Exception) {
                    null // another app's broken resources
                }
            }
            if (view.tag == info) view.setImageDrawable(preview)
        }
    }

    private fun addWidget(info: AppWidgetProviderInfo) {
        pendingWidgetId = app.widgetManager.allocateAppWidgetId()
        if (app.widgetManager.bindIfAllowed(pendingWidgetId, info)) {
            configureWidget()
        } else {
            bindWidget.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            )
        }
    }

    private fun configureWidget() {
        val info = app.widgetManager.getWidgetInfo(pendingWidgetId) ?: return discardPendingWidget()
        if (info.configure == null) return placePendingWidget()
        val options = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle()
        } else {
            null
        }
        try {
            app.widgetManager.appWidgetHost
                .startAppWidgetConfigureActivityForResult(this, pendingWidgetId, 0, REQUEST_CONFIGURE_WIDGET, options)
        } catch (_: ActivityNotFoundException) {
            placePendingWidget()
        } catch (_: SecurityException) {
            toast("This widget can't be set up")
            discardPendingWidget()
        }
    }

    @Deprecated("AppWidgetHost only offers the request-code form")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            if (resultCode == Activity.RESULT_OK) placePendingWidget() else discardPendingWidget()
        }
    }

    private fun placePendingWidget() {
        val id = pendingWidgetId
        val info = app.widgetManager.getWidgetInfo(id) ?: return discardPendingWidget()
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        val page = workspace.currentPageView
        addToHome(
            app.widgetManager.createWidgetModel(
                id, info, page.cellWidth, page.cellHeight, ui.settings.gridColumns, ui.settings.gridRows
            )
        )
    }

    private fun discardPendingWidget() {
        if (pendingWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) app.widgetManager.deleteWidget(pendingWidgetId)
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    }

    private fun resize(item: WorkspaceItem.Widget) {
        val page = workspace.currentPageView
        val current = layouts.state.value.find(item.id) ?: return
        val bounds = page.cellBounds(current.position).apply { offset(workspace.left.toFloat(), workspace.top.toFloat()) }
        resizeFrame.show(
            bounds, current.position.spanX, current.position.spanY, page.cellWidth, page.cellHeight, ui.theme.primary
        ) { w, h -> layouts.resize(item.id, w, h, ui.settings.gridColumns, ui.settings.gridRows) }
    }

    // endregion
    // region Gestures, commands and settings

    override fun onOpenAppDrawer() = openOnly(drawer)
    override fun onOpenSearch() = openOnly(search)
    override fun onOpenCommandPalette() = openOnly(palette)
    override fun onOpenSettings() = openOnly(settings)
    override fun openLauncherSettings() = openOnly(settings)
    override fun onSwitchProfile() = switchProfile(app.profileManager.nextProfile().id)
    override fun onActionUnavailable(message: String) = toast(message)

    private fun runCommand(parsed: CommandParser.ParsedCommand) {
        val run = {
            // Closed first so that commands which open another screen are not closed with it.
            when (val result = parsed.command.also { palette.close() }.execute(this, parsed.parameters)) {
                is CommandExecutionResult.Success -> result.message?.let(::toast)
                is CommandExecutionResult.Failure -> toast(result.reason)
            }
        }
        if (parsed.command.riskLevel == RiskLevel.HIGH_CONFIRMATION_REQUIRED) {
            confirm(parsed.command.name, parsed.command.description) { run() }
        } else {
            run()
        }
    }

    override fun openApp(query: String): String? {
        val match = kotlinx.coroutines.runBlocking { app.searchEngine.query(query) }
            .firstOrNull { it.type == SearchResultType.APPLICATION }?.app ?: return null
        launch(match)
        return match.displayLabel
    }

    override fun setThemeMode(mode: String) {
        lifecycleScope.launch { app.preferencesManager.update { it.copy(themeMode = mode) } }
        if (ui.profile != DefaultProfiles.PERSONAL) toast("Saved for the Personal profile")
    }

    override fun resetLayout() {
        lifecycleScope.launch {
            app.resetLayout()
            workspace.snapToPage(0)
        }
    }

    override fun switchProfile(id: String) {
        val profile = app.profileManager.getProfile(id) ?: return
        fun activate() {
            app.profileManager.activate(id)
            toast("${profile.iconEmoji} ${profile.name}")
        }
        if (profile == DefaultProfiles.PRIVATE) unlock("Opens the Private profile") { activate() } else activate()
    }

    private fun unlock(subtitle: String, onSuccess: () -> Unit) =
        app.privacyManager.authenticate(this, subtitle, onError = ::toast, onSuccess = onSuccess)

    override val versionName: String get() = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()

    override val isDefaultLauncher: Boolean
        get() = packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName == packageName

    private val devicePolicy get() = getSystemService(DevicePolicyManager::class.java)
    override val isScreenLockAllowed: Boolean get() = devicePolicy.isAdminActive(app.platformBridge.deviceAdminComponent)

    override fun openHiddenApps() {
        fun show() {
            hiddenApps.open()
            hiddenApps.submit(app.appRepository.hiddenAppsFlow.value)
        }
        lifecycleScope.launch {
            // Read from storage: the UI state starts with defaults, in which the lock is off.
            if (app.preferencesManager.settings.first().lockHiddenApps) unlock("Shows your hidden apps") { show() } else show()
        }
    }

    /** Both directions need an unlock, so nobody else can remove the lock or lock the owner out. */
    override fun setHiddenAppsLock(enabled: Boolean) = unlock(if (enabled) "Turns the lock on" else "Turns the lock off") {
        lifecycleScope.launch { app.preferencesManager.update { it.copy(lockHiddenApps = enabled) } }
    }

    override fun setScreenLockAllowed(allowed: Boolean) {
        if (allowed) {
            openSystemScreen(
                Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, app.platformBridge.deviceAdminComponent)
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.device_admin_description))
            )
        } else {
            devicePolicy.removeActiveAdmin(app.platformBridge.deviceAdminComponent)
            // Removal finishes in the background.
            dragLayer.postDelayed({ settings.render() }, 500)
        }
    }

    override fun chooseWallpaper() = openSystemScreen(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper"))

    override fun chooseDefaultLauncher() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = getSystemService(RoleManager::class.java)
            if (roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
                return openSystemScreen(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
            }
        }
        openSystemScreen(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    override fun shareDiagnostics() = openSystemScreen(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, app.diagnosticRecorder.generateFullDiagnosticReport()),
            "Share diagnostics"
        )
    )

    private fun openSystemScreen(intent: Intent) {
        try {
            systemScreen.launch(intent)
        } catch (_: ActivityNotFoundException) {
            toast("This device doesn't offer that screen")
        }
    }

    override fun confirmResetAll() = confirm(
        "Reset launcher?", "Your home screen and settings return to their defaults. Hidden apps stay hidden."
    ) { app.resetEverything() }

    private fun confirm(title: String, message: String, onConfirm: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Reset") { _, _ -> onConfirm() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    // endregion
    // region Navigation and lifecycle

    private fun openOnly(overlay: OverlayView) {
        closeOverlays(except = overlay)
        overlay.open()
    }

    private fun closeOverlays(animate: Boolean = true, except: OverlayView? = null) {
        dragLayer.menu.dismiss()
        resizeFrame.dismiss()
        for (overlay in overlays) if (overlay != except) overlay.close(animate)
    }

    private fun goBack() {
        val top = overlays.lastOrNull { it.isOpen }
        when {
            dragLayer.menu.isShowing -> dragLayer.menu.dismiss()
            resizeFrame.isShowing -> resizeFrame.dismiss()
            top != null -> top.onBack()
            else -> workspace.snapToPage(0)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home was pressed: first close whatever is open, then return to the first page.
        val wasCovered = overlays.any { it.isOpen } || dragLayer.menu.isShowing
        dragLayer.cancelDrag()
        closeOverlays()
        if (!wasCovered) workspace.snapToPage(0)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = app.desktopModeManager.handleKeyEvent(
        event = event,
        onOpenSearch = ::onOpenSearch,
        onOpenCommandPalette = ::onOpenCommandPalette,
        onCloseOverlay = ::goBack
    ) || super.onKeyDown(keyCode, event)

    override fun onStart() {
        super.onStart()
        app.widgetManager.startListening()
    }

    override fun onResume() {
        super.onResume()
        if (settings.isOpen) settings.render()
    }

    override fun onStop() {
        super.onStop()
        app.widgetManager.stopListening()
        app.saveLayoutNow()
        dragLayer.cancelDrag()
        // Leaving the launcher locks the hidden apps again.
        hiddenApps.close(animate = false)
        if (!isChangingConfigurations) {
            drawer.close(animate = false)
            folder.close(animate = false)
            search.close(animate = false)
        }
    }

    // endregion

    private companion object {
        const val KEY_PENDING_WIDGET = "pending_widget_id"
        const val REQUEST_CONFIGURE_WIDGET = 41
        const val TABLET_WIDTH_DP = 600
        const val DOCK_DP = 76
        const val SEARCH_DP = 48
        const val UNDO_MS = 5000L
    }
}
