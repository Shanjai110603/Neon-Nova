package org.nextgen.launcher

import org.nextgen.launcher.ui.IconPickerView
import org.nextgen.launcher.features.icons.CustomIcon
import org.nextgen.launcher.features.icons.AppGlyphs
import org.nextgen.launcher.features.gestures.glyph
import org.nextgen.launcher.features.appdrawer.CustomTabs
import org.nextgen.launcher.features.appdrawer.CustomTab
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.data.LauncherSettings
import java.util.UUID
import androidx.core.content.ContextCompat
import androidx.activity.result.PickVisualMediaRequest
import android.net.Uri
import android.media.AudioManager
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.Color
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityOptions
import android.app.TimePickerDialog
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
import org.nextgen.launcher.features.appdrawer.DrawerController
import org.nextgen.launcher.features.automation.AutomationAction
import org.nextgen.launcher.features.automation.AutomationRule
import org.nextgen.launcher.features.automation.AutomationRules
import org.nextgen.launcher.features.automation.AutomationTrigger
import org.nextgen.launcher.features.commands.CommandActions
import org.nextgen.launcher.features.commands.CommandExecutionResult
import org.nextgen.launcher.features.commands.CommandParser
import org.nextgen.launcher.features.commands.CommandRegistry
import org.nextgen.launcher.features.commands.RiskLevel
import org.nextgen.launcher.features.desktop.DesktopModeManager
import org.nextgen.launcher.features.folders.FolderManager
import org.nextgen.launcher.features.gestures.GestureAction
import org.nextgen.launcher.features.gestures.GestureDispatcher
import org.nextgen.launcher.features.gestures.GestureRecognizer
import org.nextgen.launcher.features.gestures.GestureType
import org.nextgen.launcher.features.gestures.SwipeAction
import org.nextgen.launcher.features.profiles.DefaultProfiles
import org.nextgen.launcher.features.search.SearchResultType
import org.nextgen.launcher.features.settings.SettingsCategory
import org.nextgen.launcher.features.settings.LauncherUiState
import org.nextgen.launcher.features.settings.SettingsActions
import org.nextgen.launcher.features.themes.ThemeMode
import org.nextgen.launcher.features.widgets.WidgetManager
import org.nextgen.launcher.features.workspace.DragAction
import org.nextgen.launcher.features.workspace.LayoutState
import org.nextgen.launcher.features.workspace.WorkspaceLayoutManager
import org.nextgen.launcher.notifications.NotificationDotsService
import org.nextgen.launcher.ui.AppDrawerView
import org.nextgen.launcher.ui.AppIconView
import org.nextgen.launcher.ui.CommandPaletteView
import org.nextgen.launcher.ui.DockView
import org.nextgen.launcher.ui.DragLayer
import org.nextgen.launcher.ui.FavouritesView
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
    lateinit var favourites: FavouritesView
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
    lateinit var iconPicker: IconPickerView
        private set
    private lateinit var pageIndicator: PageIndicatorView
    private lateinit var searchBar: LinearLayout
    private lateinit var taskbar: View
    private lateinit var taskbarClock: TextClock
    private lateinit var resizeFrame: WidgetResizeView
    private lateinit var undoBar: LinearLayout
    private lateinit var itemViews: HomeItemViews
    private lateinit var gestureDispatcher: GestureDispatcher

    /** Bottom to top. */
    private val overlays: List<OverlayView> by lazy { listOf(drawer, folder, search, palette, settings, hiddenApps, widgetPicker, iconPicker) }

    private var ui = LauncherUiState()
    private var content = HomeContent()
    private var hasExtraPage = false
    private var bars = Rect()
    private var keyboardHeight = 0
    internal val backup = BackupFlow(this, ::toast)
    private val query = MutableStateFlow("")
    private val hideUndo = Runnable { undoBar.visibility = View.GONE }

    private val homeViews: List<View> by lazy { listOf(workspace, favourites, pageIndicator, taskbar, dock, searchBar, taskbarClock) }

    /** Widget id waiting for the bind dialog or the widget's own setup screen. */
    private var pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) configureWidget() else discardPendingWidget()
    }
    /** True from leaving the home screen until it is in front again. */
    private var isReturning = false

    /** App waiting for a photo to be picked as its icon. */
    private var pendingIconApp: String? = null
    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) usePhoto(uri) }
    private val systemScreen = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { settings.render() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        app.setLandscape(resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
        pendingWidgetId = savedInstanceState?.getInt(KEY_PENDING_WIDGET, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID

        pendingIconApp = savedInstanceState?.getString(KEY_PENDING_ICON)
        buildViews()
        observeState()
        onBackPressedDispatcher.addCallback(this) { goBack() } // home is the root, so Back never leaves it
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        dragLayer.cancelDrag()
        dragLayer.menu.dismiss()
        resizeFrame.dismiss()
        app.setLandscape(newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE)
        arrangeHome()
    }

    private fun applyOrientation() {
        @SuppressLint("SourceLockedOrientationActivity")
        val wanted = if (canLockRotation && !ui.settings.allowRotation) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (requestedOrientation != wanted) requestedOrientation = wanted
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_PENDING_WIDGET, pendingWidgetId)
        outState.putString(KEY_PENDING_ICON, pendingIconApp)
    }

    // region Views

    private fun buildViews() {
        gestureDispatcher = GestureDispatcher(app.platformBridge, this)
        val recognizer = GestureRecognizer(
            this,
            waitForTripleTap = { GestureType.TRIPLE_TAP.targetIn(ui.settings.gestures) != SwipeAction.Run(GestureAction.NONE) },
            onGestureDetected = ::onGesture
        )
        itemViews = HomeItemViews(
            this, app.iconEngine, app.widgetManager,
            shortcutIcon = ::iconFor,
            widgetsPaused = app.crashGuard.widgetsPaused,
            onClick = ::onItemClick, onLongClick = ::onItemLongClick
        )
        workspace = WorkspaceView(this).apply {
            onPageChanged = { pageIndicator.show(pageCount, currentPage) }
            onEmptySpaceLongClick = ::showHomeMenu
        }
        pageIndicator = PageIndicatorView(this)
        dock = DockView(this)
        favourites = FavouritesView(this) { letter ->
            openOnly(drawer)
            drawer.showLetter(letter)
        }.apply { onEmptySpaceLongClick = ::showHomeMenu }
        taskbar = View(this)
        taskbarClock = TextClock(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            format12Hour = "h:mm\nEEE d MMM"
            format24Hour = "HH:mm\nEEE d MMM"
        }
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
        iconPicker = IconPickerView(this, ::loadPicture)
        resizeFrame = WidgetResizeView(this)
        undoBar = buildUndoBar()

        dragLayer = DragLayer(this, workspace, dock, favourites, recognizer, this)
        dragLayer.addView(workspace, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        dragLayer.addView(favourites, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        dragLayer.addView(taskbar, FrameLayout.LayoutParams(MATCH_PARENT, 0, Gravity.BOTTOM))
        dragLayer.addView(pageIndicator, FrameLayout.LayoutParams(MATCH_PARENT, dp(20), Gravity.BOTTOM))
        dragLayer.addView(dock, FrameLayout.LayoutParams(MATCH_PARENT, dp(DOCK_DP), Gravity.BOTTOM))
        dragLayer.addView(searchBar, FrameLayout.LayoutParams(MATCH_PARENT, dp(SEARCH_DP), Gravity.BOTTOM))
        dragLayer.addView(taskbarClock, FrameLayout.LayoutParams(dp(CLOCK_DP), dp(DOCK_DP), @Suppress("RtlHardcoded") (Gravity.BOTTOM or Gravity.RIGHT)))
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
        arrangeHome()
        ViewCompat.setOnApplyWindowInsetsListener(dragLayer) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            this.bars = Rect(bars.left, bars.top, bars.right, bars.bottom)
            keyboardHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            arrangeHome()
            WindowInsetsCompat.CONSUMED
        }
    }

    /**
     * Positions the home screen. Upright, the dock sits above the search bar. Sideways and on large screens
     * they share one bar, which saves height; large screens also get a background and a clock, like a taskbar.
     */
    private fun arrangeHome() {
        fun View.place(left: Int, top: Int, right: Int, bottom: Int, width: Int = MATCH_PARENT) {
            val lp = layoutParams as FrameLayout.LayoutParams
            if (lp.leftMargin == left && lp.topMargin == top && lp.rightMargin == right && lp.bottomMargin == bottom && lp.width == width) return
            lp.width = width
            lp.setMargins(left, top, right, bottom)
            layoutParams = lp
        }
        val isList = ui.isListHome
        val isTaskbar = !isList && DesktopModeManager.usesTaskbar(resources.configuration)
        val sharedBar = !isList && (ui.isLandscape || isTaskbar)
        for (view in listOf<View>(workspace, dock, pageIndicator)) view.visibility = if (isList) View.GONE else View.VISIBLE
        val hasSearch = ui.settings.showSearchBar
        searchBar.visibility = if (hasSearch) View.VISIBLE else View.GONE
        // A taskbar without its icons would be an empty bar, so large screens always show them.
        val hasDock = ui.settings.showDock || isTaskbar
        if (!hasDock) dock.visibility = View.GONE
        if (!ui.settings.showPageDots) pageIndicator.visibility = View.GONE
        favourites.visibility = if (isList) View.VISIBLE else View.GONE
        for (view in listOf(taskbar, taskbarClock)) view.visibility = if (isTaskbar) View.VISIBLE else View.GONE

        val side = dp(12)
        var bottom = bars.bottom + dp(if (sharedBar) 6 else 10)
        if (sharedBar) {
            val clock = if (isTaskbar) dp(CLOCK_DP) else 0
            searchBar.place(bars.left + side, 0, 0, bottom + dp(DOCK_DP - SEARCH_DP) / 2, width = dp(SHARED_SEARCH_DP))
            dock.place(bars.left + side + (if (hasSearch) dp(SHARED_SEARCH_DP) + side else 0), 0, bars.right + side + clock, bottom)
            taskbarClock.place(0, 0, bars.right + side, bottom, width = dp(CLOCK_DP))
            bottom += dp(DOCK_DP) + dp(4)
            taskbar.layoutParams = (taskbar.layoutParams as FrameLayout.LayoutParams).apply { height = bottom }
        } else {
            searchBar.place(bars.left + side, 0, bars.right + side, bottom)
            if (hasSearch) bottom += dp(SEARCH_DP) + dp(8)
            dock.place(bars.left + side, 0, bars.right + side, bottom)
            if (!isList && hasDock) bottom += dp(DOCK_DP) + dp(2)
        }
        pageIndicator.place(0, 0, 0, bottom)
        undoBar.place(0, 0, 0, bottom, width = WRAP_CONTENT)
        favourites.place(bars.left, bars.top + dp(8), bars.right, bottom)
        bottom += dp(20)
        workspace.place(bars.left, bars.top + dp(8), bars.right, bottom)
        for (overlay in overlays) overlay.applyInsets(bars.left, bars.top, bars.right, maxOf(bars.bottom, keyboardHeight))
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
        taskbar.setBackgroundColor(theme.background.withAlpha(0xB3))
        taskbarClock.setTextColor(theme.textPrimary)
        undoBar.background = rounded(theme.surface, dp(24), theme.cardBorder)
        (undoBar.getChildAt(0) as android.widget.TextView).setTextColor(theme.textPrimary)
        (undoBar.getChildAt(1) as android.widget.TextView).setTextColor(theme.primary)
        updateSystemBars()
    }

    private fun onOverlaysChanged() {
        resizeFrame.dismiss()
        // Overlays are slightly translucent; only the wallpaper should show through them.
        val homeAlpha = if (overlays.any { it.isOpen && it != folder }) 0f else 1f
        for (view in homeViews) {
            view.animate().cancel()
            if (ui.reducedMotion) view.alpha = homeAlpha else view.animate().alpha(homeAlpha).setDuration(160).start()
        }
        updateSystemBars()
        updateAccessibility()
    }

    private fun updateSystemBars() {
        val covered = overlays.any { it.isOpen && it != folder }
        WindowCompat.getInsetsController(window, dragLayer).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (ui.settings.hideStatusBar) hide(WindowInsetsCompat.Type.statusBars()) else show(WindowInsetsCompat.Type.statusBars())
            isAppearanceLightStatusBars = covered && ui.theme.isLight
            isAppearanceLightNavigationBars = covered && ui.theme.isLight
        }
    }

    /** Screen readers should only see the topmost layer. */
    private fun updateAccessibility() {
        val top: View? = if (dragLayer.menu.isShowing) dragLayer.menu else overlays.lastOrNull { it.isOpen }
        for (view in homeViews + overlays) {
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
                if (state.isListHome != ui.isListHome || state.isLandscape != ui.isLandscape) {
                    dragLayer.cancelDrag() // the item may not exist in the other layout
                    hideUndo.run()
                }
                ui = state
                app.iconEngine.usePack(state.settings.iconPack)
                applyOrientation()
                applyTheme()
                arrangeHome()
                fitLayout()
                refreshHome()
                drawer.submitApps(app.drawerApps())
            }
        }
        lifecycleScope.launch {
            combine(app.isLayoutReady, layouts.state, app.appRepository.appsFlow) { ready, _, _ -> ready }.collect { ready ->
                if (ready) {
                    fitLayout()
                    refreshHome()
                }
            }
        }
        lifecycleScope.launch {
            combine(app.appRepository.appsFlow, app.appRepository.hiddenAppsFlow) { _, hidden -> hidden }.collect { hidden ->
                drawer.submitApps(app.drawerApps())
                if (ui.isListHome) refreshHome()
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

    private fun fitLayout() {
        if (!app.isLayoutReady.value) return
        app.selectLayout(ui)
        if (!ui.isListHome) layouts.fitToGrid(ui.columns, ui.rows)
    }

    private fun refreshHome(draggedItemId: String? = content.draggedItemId) {
        content = HomeContent(app.appRepository.appsFlow.value, ui, draggedItemId)
        if (!app.isLayoutReady.value) return
        val state = layouts.state.value
        if (ui.isListHome) {
            favourites.bind(state.dock, DrawerController.alphabetIndex(app.drawerApps()).keys.sorted(), content, itemViews)
        } else {
            workspace.bind(state, content, itemViews, hasExtraPage)
            dock.bind(state.dock, content, itemViews)
        }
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
                val first = item.items.firstOrNull()
                if (item.opensFirstApp && first != null) launch(content.appFor(first)) else openFolder(item)
            }
            is WorkspaceItem.Shortcut ->
                if (item.packageName == packageName) {
                    (SwipeAction.decode(item.shortcutId) as? SwipeAction.Run)?.let { gestureDispatcher.dispatchAction(it.action) }
                } else if (!app.appRepository.launchShortcut(item.packageName, item.shortcutId, item.userSerial)) {
                    toast("${item.label} isn't available right now")
                }
            is WorkspaceItem.Widget -> Unit
        }
    }

    private fun openFolder(item: WorkspaceItem.Folder) {
        folder.bind(item, content)
        folder.open()
    }

    private val actionIcons = mutableMapOf<GestureAction, Drawable>()

    private fun iconFor(item: WorkspaceItem.Shortcut): Drawable? {
        if (item.packageName != packageName) return app.appRepository.getShortcutIcon(item.packageName, item.shortcutId, item.userSerial)
        val action = (SwipeAction.decode(item.shortcutId) as? SwipeAction.Run)?.action ?: return null
        return actionIcons.getOrPut(action) {
            val glyph = ContextCompat.getDrawable(this, action.glyph)!!.mutate().apply { setTint(Color.WHITE) }
            AdaptiveIconDrawable(ColorDrawable(ACTION_PLATE), InsetDrawable(glyph, 0.32f))
        }
    }

    private fun chooseLauncherAction() {
        val actions = GestureAction.entries - GestureAction.NONE
        choose("Add a launcher action", actions.map { it.displayName }) { which ->
            val action = actions[which]
            addToHome(
                WorkspaceItem.Shortcut(
                    UUID.randomUUID().toString(), ItemPosition(0, 0, 0), packageName, SwipeAction.Run(action).encode(), action.displayName
                )
            )
        }
    }

    private fun onItemLongClick(item: WorkspaceItem, view: View) =
        showItemMenu(item, (view as? AppIconView)?.dragVisual ?: view)

    private fun showItemMenu(item: WorkspaceItem, visual: View) {
        val locked = ui.settings.layoutLocked
        val entries = buildList {
            if (item is WorkspaceItem.AppIcon) addAll(appEntries(content.appFor(item)))
            if (item is WorkspaceItem.Folder) {
                add(MenuEntry(R.drawable.ic_open, "Open folder") { openFolder(item) })
                if (!locked) add(MenuEntry(R.drawable.ic_swipe, if (item.opensFirstApp) "Tap opens the folder" else "Tap opens the first app") {
                    layouts.updateItem(item.copy(opensFirstApp = !item.opensFirstApp))
                    if (!item.opensFirstApp) toast("Swipe up on it to open the folder")
                })
            }
            if (item is WorkspaceItem.Widget && !locked) add(MenuEntry(R.drawable.ic_resize, "Resize") { resize(item) })
            // Apps inside a folder can't be swiped on their own.
            if (item is WorkspaceItem.AppIcon && !locked && layouts.state.value.find(item.id) != null) {
                add(MenuEntry(R.drawable.ic_swipe, "Swipe up action") { chooseSwipeAction(item) })
            }
            if (!locked) add(MenuEntry(R.drawable.ic_remove, "Remove from home") { onRemove(item) })
        }
        if (entries.isEmpty()) return toast("The layout is locked")
        dragLayer.showMenu(visual.boundsIn(dragLayer), entries, item.takeIf { !locked }, visual)
    }

    private fun showDrawerMenu(target: AppInfo, visual: View) {
        val locked = ui.settings.layoutLocked || target.isHidden
        val item = WorkspaceLayoutManager.iconFor(target)
        val entries = buildList {
            if (!locked) add(MenuEntry(R.drawable.ic_add, if (ui.isListHome) "Add to favourites" else "Add to home") { addToHome(item) })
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
        add(MenuEntry(R.drawable.ic_wallpaper, "Change icon") { chooseIcon(target) })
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

    private fun chooseIcon(target: AppInfo) {
        val packs = iconPacks
        val titles = listOf("The app's own icon", "A symbol", "A photo") + packs.map { "From ${it.second}" }
        choose("Icon for ${target.displayLabel}", titles) { which ->
            when (which) {
                0 -> setIcon(target.id, null)
                1 -> iconPicker.show(AppGlyphs.all.keys.map { IconPickerView.Choice(it, CustomIcon.Symbol(it)) }) { setIcon(target.id, it) }
                2 -> {
                    pendingIconApp = target.id
                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                else -> lifecycleScope.launch {
                    val pack = packs[which - 3].first
                    val names = withContext(Dispatchers.IO) { app.iconEngine.openPack(pack)?.allNames().orEmpty() }
                    if (names.isEmpty()) toast("This pack has no icons to choose from")
                    else iconPicker.show(names.map { IconPickerView.Choice(it, CustomIcon.Pack(pack, it)) }) { setIcon(target.id, it) }
                }
            }
        }
    }

    private fun setIcon(appId: String, icon: CustomIcon?) {
        val target = (app.appRepository.appsFlow.value + app.appRepository.hiddenAppsFlow.value).firstOrNull { it.id == appId } ?: return
        (target.customIconKey?.let(CustomIcon::decode) as? CustomIcon.Image)?.let { CustomIcon.file(this, it).delete() }
        app.appRepository.setCustomIcon(target, icon?.encode())
    }

    private fun usePhoto(uri: Uri) {
        val appId = pendingIconApp ?: return
        pendingIconApp = null
        lifecycleScope.launch {
            val image = withContext(Dispatchers.IO) { IconPhotos.save(this@LauncherActivity, uri) }
            if (image == null) toast("This picture can't be used") else setIcon(appId, image)
        }
    }

    private fun loadPicture(icon: CustomIcon, view: ImageView) {
        view.tag = icon
        view.setImageDrawable(null)
        lifecycleScope.launch {
            val picture = withContext(Dispatchers.IO) {
                when (icon) {
                    is CustomIcon.Pack -> app.iconEngine.openPack(icon.packageName)?.named(icon.drawable)
                    is CustomIcon.Symbol -> AppGlyphs.named(icon.name)?.let { ContextCompat.getDrawable(this@LauncherActivity, it) }
                    is CustomIcon.Image -> null
                }
            }
            if (view.tag == icon) view.setImageDrawable(picture)
        }
    }

    private fun chooseSwipeAction(item: WorkspaceItem.AppIcon) {
        val actions = GestureAction.entries - GestureAction.NONE
        val current = SwipeAction.decode(item.swipeUp)
        val titles = listOf("Same as the home screen", "Open an app…") + actions.map { it.displayName }
        val selected = when (current) {
            null -> 0
            is SwipeAction.OpenApp -> 1
            is SwipeAction.Run -> 2 + actions.indexOf(current.action)
        }
        fun save(action: SwipeAction?) {
            layouts.updateItem(item.copy(swipeUp = action?.encode()))
        }
        choose("Swipe up on ${content.appFor(item).displayLabel}", titles, selected) { which ->
            when (which) {
                0 -> save(null)
                1 -> {
                    val apps = app.visibleApps()
                    choose("Open which app?", apps.map { it.displayLabel }, apps.indexOfFirst { (current as? SwipeAction.OpenApp)?.appId == it.id }) {
                        save(SwipeAction.OpenApp(apps[it].id))
                    }
                }
                else -> save(SwipeAction.Run(actions[which - 2]))
            }
        }
    }

    private fun choose(title: String, options: List<String>, selected: Int = -1, onSelect: (Int) -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(options.toTypedArray(), selected) { dialog, which ->
                dialog.dismiss()
                onSelect(which)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun suggestFolders() {
        val placed = layouts.state.value.items.plus(layouts.state.value.dock).filterIsInstance<WorkspaceItem.Folder>()
            .flatMap { it.items }.map { AppInfo.idOf(it.packageName, it.activityName, it.userSerial) }.toSet()
        val folders = FolderManager().generateSmartFolderSuggestions(app.visibleApps().filter { it.id !in placed })
        if (folders.isEmpty()) return toast("There aren't enough similar apps to group")
        val picked = BooleanArray(folders.size) { true }
        AlertDialog.Builder(this)
            .setTitle("Add folders on a new page")
            .setMultiChoiceItems(folders.map { "${it.title} (${it.items.size} apps)" }.toTypedArray(), picked) { _, which, on -> picked[which] = on }
            .setPositiveButton("Add") { _, _ ->
                val page = layouts.state.value.pageCount
                val chosen = folders.filterIndexed { i, _ -> picked[i] }
                when {
                    chosen.isEmpty() -> Unit
                    layouts.addAllToNewPages(chosen, ui.columns, ui.rows) -> workspace.snapToPage(page)
                    else -> toast("There's no room for another page")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun addToHome(item: WorkspaceItem) {
        if (ui.isListHome) {
            if (layouts.addToDock(item, dockCapacity)) closeOverlays() else toast("Favourites are full. Remove one first.")
            return
        }
        val page = layouts.addToFirstVacant(item, workspace.currentPage, ui.columns, ui.rows)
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
        val isList = ui.isListHome
        val page = workspace.currentPage
        val entries = buildList {
            if (!locked && !isList) {
                add(MenuEntry(R.drawable.ic_widgets, "Widgets", ::openWidgetPicker))
                add(MenuEntry(R.drawable.ic_folder, "Suggest folders", ::suggestFolders))
                add(MenuEntry(R.drawable.ic_command, "Launcher action", ::chooseLauncherAction))
            }
            add(MenuEntry(R.drawable.ic_wallpaper, "Wallpaper", ::chooseWallpaper))
            add(MenuEntry(R.drawable.ic_settings, "Launcher settings", ::onOpenSettings))
            if (!locked && !isList && layouts.state.value.pageCount < WorkspaceLayoutManager.MAX_PAGES) {
                add(MenuEntry(R.drawable.ic_add, "Add page") {
                    layouts.addPage()
                    workspace.snapToPage(workspace.pageCount - 1)
                })
            }
            if (!isList && page != defaultPage) {
                add(MenuEntry(R.drawable.ic_open, "Make this the default page") { updateSettings { it.copy(defaultPage = page) } })
            }
            if (!locked && !isList && layouts.state.value.pageCount > 1) {
                add(MenuEntry(R.drawable.ic_remove, "Remove this page") { if (layouts.removePage(page)) showUndo() })
            }
        }
        val area: View = if (isList) favourites else workspace
        val centre = Rect(area.left, area.top, area.right, area.bottom).apply { inset(width() / 2, height() / 2) }
        dragLayer.showMenu(centre, entries)
    }

    // endregion
    // region DragLayer.Host

    override val layoutState: LayoutState get() = layouts.state.value
    override val dockCapacity: Int get() = ui.dockCapacity
    override val isListHome: Boolean get() = ui.isListHome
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
        val columns = ui.columns
        val rows = ui.rows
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
                id, info, page.cellWidth, page.cellHeight, ui.columns, ui.rows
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
        ) { w, h -> layouts.resize(item.id, w, h, ui.columns, ui.rows) }
    }

    // endregion
    // region Gestures, commands and settings

    private fun onGesture(type: GestureType) {
        val touched = dragLayer.touchedItem
        if (type == GestureType.SWIPE_UP && touched is WorkspaceItem.Folder && touched.opensFirstApp) return openFolder(touched)
        val swipe = if (type == GestureType.SWIPE_UP) SwipeAction.decode((touched as? WorkspaceItem.AppIcon)?.swipeUp) else null
        when (val target = swipe ?: type.targetIn(ui.settings.gestures)) {
            is SwipeAction.Run -> gestureDispatcher.dispatchAction(target.action)
            is SwipeAction.OpenApp ->
                app.visibleApps().firstOrNull { it.id == target.appId }?.let(::launch) ?: toast("That app isn't available right now")
        }
    }

    override fun onOpenAppDrawer() = openOnly(drawer)
    override fun onOpenSearch() = openOnly(search)
    override fun onOpenCommandPalette() = openOnly(palette)
    override fun onOpenSettings() = openOnly(settings)
    fun openSettings(category: SettingsCategory) {
        openOnly(settings)
        settings.show(category)
    }

    override fun openLauncherSettings() = openOnly(settings)
    override fun onSwitchProfile() = switchProfile(app.profileManager.nextProfile().id)
    override fun onLauncherAction(action: GestureAction) {
        when (action) {
            GestureAction.DEFAULT_PAGE -> workspace.snapToPage(defaultPage)
            GestureAction.ADD_WIDGET -> if (ui.isListHome || ui.settings.layoutLocked) toast("Widgets can't be added here") else openWidgetPicker()
            GestureAction.CHANGE_WALLPAPER -> chooseWallpaper()
            GestureAction.TOGGLE_DARK_THEME -> setThemeMode(if (ui.theme.isLight) ThemeMode.DARK.name else ThemeMode.LIGHT.name)
            GestureAction.OPEN_VOLUME ->
                getSystemService(AudioManager::class.java).adjustSuggestedStreamVolume(
                    AudioManager.ADJUST_SAME, AudioManager.STREAM_MUSIC, AudioManager.FLAG_SHOW_UI
                )
            GestureAction.OPEN_ASSISTANT -> openSystemScreen(Intent(Intent.ACTION_VOICE_COMMAND))
            GestureAction.OPEN_HIDDEN_APPS -> openHiddenApps()
            else -> Unit // handled by the dispatcher
        }
    }

    private val defaultPage: Int get() = ui.settings.defaultPage.coerceIn(0, (workspace.pageCount - 1).coerceAtLeast(0))

    private fun updateSettings(change: (LauncherSettings) -> LauncherSettings) {
        lifecycleScope.launch { app.preferencesManager.update(change) }
    }

    override fun appLabel(appId: String): String =
        app.visibleApps().firstOrNull { it.id == appId }?.displayLabel ?: "an app that isn't available"

    override fun chooseGestureApp(type: GestureType) {
        val apps = app.visibleApps()
        choose("Open which app?", apps.map { it.displayLabel }) { which ->
            updateSettings { it.copy(gestures = it.gestures + (type.name to SwipeAction.OpenApp(apps[which].id).encode())) }
        }
    }

    override fun addDrawerTab() = editTab(CustomTab(UUID.randomUUID().toString(), "", emptySet()))

    override fun editDrawerTab(tab: CustomTab) = choose(tab.title, listOf("Change name and apps", "Delete")) { which ->
        if (which == 0) editTab(tab) else updateTabs { tabs -> tabs.filter { it.id != tab.id } }
    }

    private fun updateTabs(change: (List<CustomTab>) -> List<CustomTab>) =
        updateSettings { it.copy(drawerTabs = CustomTabs.encode(change(CustomTabs.decode(it.drawerTabs)))) }

    private fun editTab(tab: CustomTab) = askText("Tab name", tab.title) { title ->
        val apps = app.visibleApps()
        val picked = BooleanArray(apps.size) { apps[it].id in tab.appIds }
        AlertDialog.Builder(this)
            .setTitle("Apps in $title")
            .setMultiChoiceItems(apps.map { it.displayLabel }.toTypedArray(), picked) { _, which, on -> picked[which] = on }
            .setPositiveButton("Save") { _, _ ->
                // Apps that are not shown now, e.g. because of the profile, stay in the tab.
                val unseen = tab.appIds - apps.map { it.id }.toSet()
                val edited = tab.copy(title = title, appIds = unseen + apps.filterIndexed { i, _ -> picked[i] }.map { it.id })
                updateTabs { tabs -> if (tabs.any { it.id == tab.id }) tabs.map { if (it.id == tab.id) edited else it } else tabs + edited }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun askText(title: String, initial: String, onDone: (String) -> Unit) {
        val field = EditText(this).apply {
            setText(initial)
            setSingleLine()
        }
        val frame = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(field)
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(frame)
            .setPositiveButton("Next") { _, _ -> field.text.toString().trim().let { if (it.isEmpty()) toast("Enter a name") else onDone(it) } }
            .setNegativeButton("Cancel", null)
            .show()
    }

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
            toast("${profile.name} profile")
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

    override val canLockRotation: Boolean get() = resources.configuration.smallestScreenWidthDp < TABLET_WIDTH_DP
    override val areNotificationDotsAllowed: Boolean
        get() = packageName in NotificationManagerCompat.getEnabledListenerPackages(this)
    override val iconPacks: List<Pair<String, String>> get() = app.iconEngine.installedPacks().map { it.packageName to it.label }

    override fun openNotificationAccess() = openSystemScreen(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(this, NotificationDotsService::class.java).flattenToString()
            )
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
    )

    /** Backups contain and replace the hidden apps and their lock, so they are protected by the same lock. */
    private fun unlockBackups(subtitle: String, then: () -> Unit) {
        lifecycleScope.launch {
            if (app.preferencesManager.settings.first().lockHiddenApps) unlock(subtitle, then) else then()
        }
    }

    override fun createBackup() = unlockBackups("Saves your setup, including hidden apps", backup::create)
    override fun importNovaBackup() = backup.importNova()
    override fun restoreBackup() = unlockBackups("Replaces your setup, including hidden apps", backup::restore)

    override fun addAutomationRule() {
        val levels = listOf(10, 15, 20, 30, 50)
        choose("When", listOf("At a time of day", "When charging starts", "When charging stops", "When the battery is low")) { which ->
            when (which) {
                0 -> TimePickerDialog(
                    this, { _, hour, minute -> chooseRuleAction(AutomationTrigger.Time(hour, minute)) }, 22, 0, DateFormat.is24HourFormat(this)
                ).show()
                1 -> chooseRuleAction(AutomationTrigger.Charging(true))
                2 -> chooseRuleAction(AutomationTrigger.Charging(false))
                else -> choose("Below", levels.map { "$it%" }) { chooseRuleAction(AutomationTrigger.BatteryBelow(levels[it])) }
            }
        }
    }

    private fun chooseRuleAction(trigger: AutomationTrigger) {
        val profiles = app.profileManager.getAllProfiles() - DefaultProfiles.PRIVATE
        val options = profiles.map { "Switch to ${it.name}" to AutomationAction.SwitchProfile(it.id) } +
            ThemeMode.entries.map { "Theme: ${it.title}" to AutomationAction.SetTheme(it.name) }
        choose("Do this", options.map { it.first }) { which ->
            updateRules { it + AutomationRule(trigger, options[which].second) }
        }
    }

    override fun editAutomationRule(rule: AutomationRule) =
        choose(rule.trigger.title, listOf(if (rule.isEnabled) "Turn off" else "Turn on", "Delete")) { which ->
            updateRules { rules ->
                if (which == 1) rules.filter { it.id != rule.id }
                else rules.map { if (it.id == rule.id) it.copy(isEnabled = !rule.isEnabled) else it }
            }
        }

    private fun updateRules(change: (List<AutomationRule>) -> List<AutomationRule>) {
        lifecycleScope.launch {
            app.preferencesManager.update {
                it.copy(automationRules = AutomationRules.encode(change(AutomationRules.decode(it.automationRules))))
            }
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
                .putExtra(Intent.EXTRA_TEXT, diagnosticReport()),
            "Share diagnostics"
        )
    )

    private fun diagnosticReport() = buildString {
        appendLine("Launcher $versionName, Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine(app.diagnosticRecorder.generateFullDiagnosticReport())
        appendLine("Last crash:")
        appendLine(app.crashGuard.lastCrash ?: "none")
    }

    override val areWidgetsPaused: Boolean get() = app.crashGuard.widgetsPaused

    override fun resumeWidgets() {
        app.crashGuard.resumeWidgets()
        app.saveLayoutNow()
        toast("Widgets return the next time the launcher starts")
    }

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
            else -> workspace.snapToPage(defaultPage)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home was pressed: first close whatever is open, then return to the first page.
        val wasCovered = overlays.any { it.isOpen } || dragLayer.menu.isShowing
        dragLayer.cancelDrag()
        closeOverlays()
        if (wasCovered) return
        // Coming back from another app also lands here, before onResume.
        val wasAtHome = !isReturning && intent.hasCategory(Intent.CATEGORY_HOME)
        if (wasAtHome && (ui.isListHome || workspace.currentPage == defaultPage)) onGesture(GestureType.HOME_BUTTON)
        else workspace.snapToPage(defaultPage)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = DesktopModeManager.handleKeyEvent(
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
        isReturning = false
        if (settings.isOpen) settings.render()
    }

    override fun onStop() {
        super.onStop()
        isReturning = true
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
        const val KEY_PENDING_ICON = "pending_icon_app"
        const val ACTION_PLATE = 0xFF3A4A7A.toInt()
        const val KEY_PENDING_WIDGET = "pending_widget_id"
        const val REQUEST_CONFIGURE_WIDGET = 41
        const val TABLET_WIDTH_DP = 600
        const val DOCK_DP = 76
        const val SEARCH_DP = 48
        const val SHARED_SEARCH_DP = 200
        const val CLOCK_DP = 110
        const val UNDO_MS = 5000L
    }
}
