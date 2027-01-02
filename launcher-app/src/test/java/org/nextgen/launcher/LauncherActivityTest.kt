package org.nextgen.launcher

import org.nextgen.launcher.ui.IconPickerView
import org.nextgen.launcher.features.workspace.WorkspaceLayoutManager
import org.nextgen.launcher.features.workspace.LayoutState
import org.nextgen.launcher.features.settings.FolderStyle
import org.nextgen.launcher.features.icons.CustomIcon
import org.nextgen.launcher.features.icons.AppGlyphs
import org.nextgen.launcher.features.backup.ImportedLayout
import org.nextgen.launcher.features.appdrawer.CustomTabs
import org.nextgen.launcher.features.appdrawer.CustomTab
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.os.Process
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.nextgen.launcher.core.data.LauncherSettings
import org.nextgen.launcher.core.model.AppCategory
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.automation.AutomationAction
import org.nextgen.launcher.features.automation.AutomationRule
import org.nextgen.launcher.features.automation.AutomationRules
import org.nextgen.launcher.features.automation.AutomationTrigger
import org.nextgen.launcher.features.gestures.GestureAction
import org.nextgen.launcher.features.gestures.SwipeAction
import org.nextgen.launcher.features.settings.LauncherUiState
import org.nextgen.launcher.features.settings.SettingsCategory
import org.nextgen.launcher.features.workspace.LayoutKey
import org.nextgen.launcher.features.workspace.LayoutStore
import org.nextgen.launcher.ui.boundsIn
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowToast
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34], application = TestLauncherApplication::class, qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherActivityTest {

    private val app get() = RuntimeEnvironment.getApplication() as TestLauncherApplication
    private lateinit var controller: ActivityController<LauncherActivity>
    private val activity: LauncherActivity get() = controller.get()
    private val layout get() = app.workspaceLayoutManager.state.value
    private val finger by lazy { Finger(activity.dragLayer) }

    private val apps = arrayOf(
        testApp("phone", AppCategory.COMMUNICATION, 0xFF2E7D32.toInt()),
        testApp("messages", AppCategory.COMMUNICATION, 0xFF1565C0.toInt()),
        testApp("browser", AppCategory.PRODUCTIVITY, 0xFFEF6C00.toInt()),
        testApp("camera", AppCategory.MEDIA, 0xFF6A1B9A.toInt()),
        testApp("calendar", AppCategory.PRODUCTIVITY, 0xFFC62828.toInt()),
        testApp("chess", AppCategory.GAMES, 0xFF4E342E.toInt()),
        testApp("maps", AppCategory.TOOLS, 0xFF00838F.toInt()),
        testApp("music", AppCategory.MEDIA, 0xFFAD1457.toInt()),
        testApp("notes", AppCategory.PRODUCTIVITY, 0xFFF9A825.toInt()),
        testApp("weather", AppCategory.TOOLS, 0xFF0277BD.toInt())
    )

    @Before
    fun setUp() {
        // The settings file outlives a single test, so start from known values.
        update { LauncherSettings(reducedMotion = true) }
        controller = Robolectric.buildActivity(LauncherActivity::class.java).setup()
    }

    @After
    fun tearDown() {
        controller.pause().stop().destroy()
    }

    private fun update(change: (LauncherSettings) -> LauncherSettings) {
        runBlocking { app.preferencesManager.update(change) }
        val expected = runBlocking { app.preferencesManager.settings.first() }
        try {
            waitFor("settings to reach the UI") { app.uiState.value.settings == expected }
        } catch (e: IllegalStateException) {
            val stored = runBlocking { app.preferencesManager.settings.first() }
            throw IllegalStateException("UI has ${app.uiState.value.settings}\nexpected $expected\nstored $stored", e)
        }
    }

    private fun loadApps() {
        app.fakeApps.load(*apps)
        waitFor("layout") { app.isLayoutReady.value && activity.dock.childCount > 0 }
        layoutPass()
    }

    private fun layoutPass() {
        finger.hold(50)
        val root = activity.window.decorView
        root.measure(
            View.MeasureSpec.makeMeasureSpec(root.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(root.height, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, root.width, root.height)
    }

    private fun icon(name: String): WorkspaceItem =
        (layout.items + layout.dock).first { (it as? WorkspaceItem.AppIcon)?.packageName == "com.$name" }

    private fun boundsOf(item: WorkspaceItem): Rect {
        layoutPass()
        return (activity.workspace.viewFor(item.id) ?: activity.dock.viewFor(item.id))!!.boundsIn(activity.dragLayer)
    }

    private fun texts(view: View): List<String> = when {
        view.visibility != View.VISIBLE -> emptyList()
        view is TextView -> listOf(view.text.toString())
        view is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun clickText(text: String) {
        fun find(view: View): View? = when {
            view.visibility != View.VISIBLE -> null
            view is TextView && view.text.toString().contains(text) -> view
            view is ViewGroup -> (view.childCount - 1 downTo 0).firstNotNullOfOrNull { find(view.getChildAt(it)) }
            else -> null
        }
        layoutPass()
        var target: View? = find(activity.dragLayer) ?: error("No \"$text\" on screen")
        while (target != null && !target.hasOnClickListeners()) target = target.parent as? View
        target!!.performClick()
        layoutPass()
    }

    @Test
    fun homeIsFilledOnceAppsLoadAndIsSaved() {
        assertEquals("Nothing to show before the app list arrives", 0, activity.dock.childCount)
        loadApps()
        assertEquals(
            listOf("com.phone", "com.messages", "com.browser", "com.camera"),
            layout.dock.map { (it as WorkspaceItem.AppIcon).packageName }
        )
        assertEquals(6, layout.items.size)

        app.workspaceLayoutManager.removeItem(icon("chess").id)
        val saved = LayoutStore(File(app.filesDir, "layout.json"))
        waitFor("save") {
            finger.hold(50)
            saved.load() == layout
        }
    }

    @Test
    fun draggingOneIconOntoAnotherMakesAFolder() {
        loadApps()
        val from = boundsOf(icon("chess"))
        val to = boundsOf(icon("maps"))
        finger.longPressAndDrag(from.exactCenterX(), from.exactCenterY(), to.exactCenterX(), to.exactCenterY())
        val folder = layout.items.filterIsInstance<WorkspaceItem.Folder>().single()
        assertEquals(listOf("com.maps", "com.chess"), folder.items.map { it.packageName })
        assertTrue("Dragging must not launch anything", app.fakeApps.launched.isEmpty())

        activity.workspace.viewFor(folder.id)!!.performClick()
        assertTrue(activity.folder.isOpen)
        layoutPass()
        assertTrue(texts(activity.folder).containsAll(listOf("Maps", "Chess")))

        // Drag an app back out: the folder dissolves.
        val child = (activity.folder.getChildAt(0) as ViewGroup).getChildAt(1).let { (it as ViewGroup).getChildAt(1) }
            .boundsIn(activity.dragLayer)
        finger.longPressAndDrag(child.exactCenterX(), child.exactCenterY(), 540f, 400f)
        assertFalse(activity.folder.isOpen)
        assertTrue(layout.items.none { it is WorkspaceItem.Folder })
        assertEquals(6, layout.items.size)
    }

    @Test
    fun iconsMoveBetweenHomeAndDock() {
        loadApps()
        val from = boundsOf(icon("phone"))
        finger.longPressAndDrag(from.exactCenterX(), from.exactCenterY(), 540f, 500f)
        assertEquals(3, layout.dock.size)
        assertTrue(layout.items.any { it.id == icon("phone").id })

        val back = boundsOf(icon("phone"))
        val dock = activity.dock
        finger.longPressAndDrag(back.exactCenterX(), back.exactCenterY(), dock.right - 30f, dock.top + dock.height / 2f)
        assertEquals("com.phone", (layout.dock.last() as WorkspaceItem.AppIcon).packageName)
    }

    @Test
    fun droppingOnRemoveCanBeUndone() {
        loadApps()
        val from = boundsOf(icon("notes"))
        finger.longPressAndDrag(from.exactCenterX(), from.exactCenterY(), 540f, 60f)
        assertEquals(5, layout.items.size)
        clickText("Undo")
        assertEquals(6, layout.items.size)
    }

    @Test
    fun aLockedLayoutCannotBeChanged() {
        loadApps()
        update { it.copy(layoutLocked = true) }
        val before = layout
        val from = boundsOf(icon("notes"))
        finger.longPressAndDrag(from.exactCenterX(), from.exactCenterY(), 540f, 500f)
        assertEquals(before, layout)
        assertTrue(activity.dragLayer.menu.isShowing)
        assertFalse(texts(activity.dragLayer.menu).contains("Remove from home"))
    }

    @Test
    fun swipingUpFromAnIconOpensTheDrawerWithoutLaunching() {
        loadApps()
        val at = boundsOf(icon("maps"))
        finger.swipe(at.exactCenterX(), at.exactCenterY(), at.exactCenterX(), at.exactCenterY() - 700)
        assertTrue(activity.drawer.isOpen)
        assertTrue(app.fakeApps.launched.isEmpty())
        activity.onBackPressedDispatcher.onBackPressed()
        assertFalse(activity.drawer.isOpen)

        finger.tap(at.exactCenterX(), at.exactCenterY())
        assertEquals(listOf("com.maps"), app.fakeApps.launched)
    }

    @Test
    fun doubleTapFollowsItsSetting() {
        loadApps()
        finger.tap(540f, 300f)
        finger.tap(540f, 300f)
        assertTrue(activity.palette.isOpen)
        activity.palette.close()

        update { it.copy(gestures = mapOf("DOUBLE_TAP" to "OPEN_SETTINGS")) }
        finger.hold(1000)
        finger.tap(540f, 300f)
        finger.tap(540f, 300f)
        assertTrue(activity.settings.isOpen)
    }

    @Test
    fun horizontalSwipesChangePage() {
        loadApps()
        finger.swipe(900f, 400f, 200f, 420f)
        assertEquals(1, activity.workspace.currentPage)
        assertFalse(activity.drawer.isOpen)
    }

    @Test
    fun changingSettingsChangesTheHomeScreen() {
        loadApps()
        val before = boundsOf(icon("maps")).width()
        update { it.copy(gridColumns = 7, showLabels = false) }
        assertTrue(boundsOf(icon("maps")).width() < before)
        assertFalse(texts(activity.workspace).contains("Maps"))
        update { it.copy(drawerViewMode = "LIST") }
        activity.onOpenAppDrawer()
        layoutPass()
        assertTrue(texts(activity.drawer).contains("Weather"))
    }

    @Test
    fun backInSettingsReturnsToTheSectionList() {
        loadApps()
        activity.onOpenSettings()
        clickText("Icons")
        assertEquals(SettingsCategory.ICONS, activity.settings.category)
        clickText("Labels on home screen")
        waitFor("label setting") { !app.uiState.value.settings.showLabels }
        activity.onBackPressedDispatcher.onBackPressed()
        assertTrue(activity.settings.isOpen)
        assertNull(activity.settings.category)
        activity.onBackPressedDispatcher.onBackPressed()
        assertFalse(activity.settings.isOpen)
    }

    @Test
    fun hiddenAppsDisappearEverywhere() {
        loadApps()
        app.fakeApps.setAppHidden(apps.first { it.packageName == "com.chess" }, true)
        waitFor("prune") { layout.items.size == 5 }
        assertTrue(activity.drawer.shownApps.none { it.packageName == "com.chess" })
        assertTrue(runBlocking { app.searchEngine.query("chess") }.none { it.app != null })

        activity.openHiddenApps()
        waitFor("hidden apps page") { activity.hiddenApps.isOpen }
        assertEquals(listOf("com.chess"), activity.hiddenApps.items.map { it.packageName })
    }

    @Test
    fun lockedHiddenAppsStayClosedWithoutAnUnlock() {
        loadApps()
        update { it.copy(lockHiddenApps = true) }
        activity.openHiddenApps()
        // With no screen lock set up, as on the simulated Android 8 phone, the app refuses outright.
        waitFor("unlock prompt or refusal") {
            ShadowToast.getTextOfLatestToast() == "Set up a screen lock on this device first" ||
                activity.supportFragmentManager.findFragmentByTag("androidx.biometric.BiometricFragment") != null
        }
        assertFalse(activity.hiddenApps.isOpen)

        activity.switchProfile("private")
        finger.hold(100)
        assertEquals("personal", app.profileManager.activeProfile.value.id)
        activity.setHiddenAppsLock(false)
        finger.hold(100)
        assertTrue("The lock cannot be removed without an unlock", app.uiState.value.settings.lockHiddenApps)
    }

    @Test
    fun uninstalledAppsLeaveTheHomeScreen() {
        loadApps()
        app.fakeApps.uninstall("com.phone")
        waitFor("prune") { layout.dock.size == 3 }
        assertEquals(3, activity.dock.childCount)
    }

    @Test
    fun profilesFilterTheDrawerAndChangeTheTheme() {
        loadApps()
        activity.switchProfile("work")
        waitFor("profile") { app.uiState.value.profile.id == "work" }
        waitFor("drawer") { activity.drawer.shownApps.none { it.category == AppCategory.GAMES } }
        assertEquals("nordic_light", app.uiState.value.theme.id)
        assertTrue(runBlocking { app.searchEngine.query("chess") }.none { it.app != null })
    }

    @Test
    fun commandsRunWithTheirParametersAndResetAsksFirst() {
        loadApps()
        activity.onOpenCommandPalette()
        activity.palette.field.setText("open maps")
        activity.palette.field.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_GO)
        assertEquals(listOf("com.maps"), app.fakeApps.launched)
        assertFalse(activity.palette.isOpen)

        app.workspaceLayoutManager.removeItem(icon("maps").id)
        activity.onOpenCommandPalette()
        activity.palette.field.setText("reset home screen layout")
        activity.palette.field.setText("reset home")
        activity.palette.field.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_GO)
        finger.hold(50)
        assertEquals("Nothing happens before confirming", 5, layout.items.size)
        assertNotNull(ShadowAlertDialog.getShownDialogs().lastOrNull() ?: org.robolectric.shadows.ShadowDialog.getLatestDialog())
    }

    @Test
    fun searchShowsAppsAndCalculations() {
        loadApps()
        activity.onOpenSearch()
        activity.search.field.setText("mpas")
        waitFor("typo match") { activity.search.results.firstOrNull()?.app?.packageName == "com.maps" }
        activity.search.field.setText("200 + 10%")
        waitFor("calculation") { activity.search.results.firstOrNull()?.title == "= 220" }
    }

    @Test
    fun widgetsCanBeAddedResizedAndRemoved() {
        val manager = shadowOf(AppWidgetManager.getInstance(app))
        val info = AppWidgetProviderInfo().apply {
            provider = ComponentName(app.packageName, "TestWidget")
            initialLayout = android.R.layout.simple_list_item_1
            minWidth = 300
            minHeight = 100
            ReflectionHelpers.setField(this, "providerInfo", ActivityInfo().apply {
                packageName = app.packageName
                name = "TestWidget"
                nonLocalizedLabel = "Test widget"
                applicationInfo = app.applicationInfo
            })
        }
        manager.addInstalledProvidersForProfile(Process.myUserHandle(), info)
        manager.putWidgetInfo(7, info)
        shadowOf(app.widgetManager.appWidgetHost).setAppWidgetIdToAllocate(7)
        loadApps()
        finger.down(540f, 300f)
        finger.hold(700)
        finger.up(540f, 300f)
        clickText("Widgets")
        waitFor("widget list") { activity.widgetPicker.items.isNotEmpty() }
        clickText("Test widget")
        assertTrue("Nothing is placed before the user allows it", layout.items.none { it is WorkspaceItem.Widget })
        val request = shadowOf(activity).nextStartedActivity
        assertEquals(AppWidgetManager.ACTION_APPWIDGET_BIND, request.action)
        shadowOf(activity).receiveResult(request, Activity.RESULT_OK, null)
        val widget = layout.items.filterIsInstance<WorkspaceItem.Widget>().single()
        assertEquals(2, widget.position.spanX)
        val bounds = boundsOf(widget)

        finger.down(bounds.exactCenterX(), bounds.exactCenterY())
        finger.hold(700)
        finger.up(bounds.exactCenterX(), bounds.exactCenterY())
        clickText("Resize")
        val cell = activity.workspace.currentPageView.cellHeight
        finger.down(bounds.exactCenterX(), bounds.bottom.toFloat())
        finger.move(bounds.exactCenterX(), bounds.bottom + cell.toFloat())
        finger.up(bounds.exactCenterX(), bounds.bottom + cell.toFloat())
        assertEquals(2, layout.find(widget.id)!!.position.spanY)
        finger.tap(540f, 1700f)

        finger.longPressAndDrag(bounds.exactCenterX(), bounds.exactCenterY(), 540f, 60f)
        assertNull(layout.find(widget.id))
    }

    @Test
    fun homeSurvivesRecreation() {
        loadApps()
        controller.recreate()
        waitFor("rebind") { activity.dock.childCount == 4 }
    }

    private fun rotate(landscape: Boolean) {
        RuntimeEnvironment.setQualifiers(if (landscape) "w891dp-h411dp-land-420dpi" else "w411dp-h891dp-port-420dpi")
        controller.configurationChange(app.resources.configuration)
        waitFor("rotation") { app.uiState.value.isLandscape == landscape }
        layoutPass()
    }

    @Test
    fun listHomeShowsFavouritesThatCanBeReorderedAndKeepsTheGridLayout() {
        loadApps()
        val grid = layout
        update { it.copy(homeStyle = "LIST") }
        layoutPass()
        assertEquals(6, layout.dock.size)
        assertEquals(View.GONE, activity.workspace.visibility)
        assertTrue(texts(activity.favourites).containsAll(listOf("Phone", "Camera")))

        fun row(name: String) = activity.favourites.viewFor(icon(name).id)!!.boundsIn(activity.dragLayer)
        finger.tap(row("phone").exactCenterX(), row("phone").exactCenterY())
        assertEquals(listOf("com.phone"), app.fakeApps.launched)

        val from = row("phone")
        val to = row("browser")
        finger.longPressAndDrag(from.left + 60f, from.exactCenterY(), from.left + 60f, to.bottom - 2f)
        assertEquals("com.phone", (layout.dock[2] as WorkspaceItem.AppIcon).packageName)
        layoutPass()

        val out = row("camera")
        finger.longPressAndDrag(out.left + 60f, out.exactCenterY(), 540f, 60f)
        assertEquals(5, layout.dock.size)

        // Letters open the drawer at that letter.
        finger.down(activity.dragLayer.width - 20f, activity.favourites.top + activity.favourites.height / 2f)
        finger.up(activity.dragLayer.width - 20f, activity.favourites.top + activity.favourites.height / 2f)
        assertTrue(activity.drawer.isOpen)
        activity.drawer.close()

        val favourites = layout
        update { it.copy(homeStyle = "GRID") }
        assertEquals("The grid is untouched by edits to the list", grid, layout)
        update { it.copy(homeStyle = "LIST") }
        assertEquals(favourites, layout)
    }

    @Test
    fun landscapeHasItsOwnLayout() {
        loadApps()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, activity.requestedOrientation)
        update { it.copy(allowRotation = true) }
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
        val portrait = layout
        rotate(landscape = true)
        assertEquals(portrait.items.map { it.id }.toSet(), layout.items.map { it.id }.toSet())
        app.workspaceLayoutManager.removeItem(icon("maps").id)
        val landscape = layout
        rotate(landscape = false)
        assertEquals(portrait, layout)
        rotate(landscape = true)
        assertEquals(landscape, layout)
        val store = LayoutStore(File(app.filesDir, "layout.json"))
        waitFor("both saved") {
            finger.hold(50)
            store.load(LayoutKey.PORTRAIT) == portrait && store.load(LayoutKey.LANDSCAPE) == landscape
        }
    }

    /** The simulator keeps its window size when rotated, so positions are checked on a phone that starts sideways. */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land-420dpi")
    fun everythingFitsSideways() {
        update { it.copy(allowRotation = true) }
        loadApps()
        waitFor("landscape") { app.uiState.value.isLandscape }
        layoutPass()
        val root = activity.dragLayer
        assertTrue(root.width > root.height)
        for (item in layout.items + layout.dock) {
            val b = boundsOf(item)
            assertTrue("$item at $b", root.width >= b.right && root.height >= b.bottom && b.left >= 0 && b.top >= 0)
            assertTrue("$item is too small to tap: $b", b.height() >= 48 * 2.625f - 1)
        }
        assertTrue("Dock sits beside the search bar", activity.dock.left > 200 * 2.6f)
        val dir = System.getProperty("screenshots")?.let(::File)?.takeIf { android.os.Build.VERSION.SDK_INT == 34 }
        dir?.let { shoot(it, "home-landscape") }

        val from = boundsOf(icon("maps"))
        val dock = activity.dock
        finger.longPressAndDrag(from.exactCenterX(), from.exactCenterY(), dock.right - 30f, dock.top + dock.height / 2f)
        assertEquals("com.maps", (layout.dock.last() as WorkspaceItem.AppIcon).packageName)

        update { it.copy(homeStyle = "LIST") }
        layoutPass()
        for (item in layout.dock) {
            val b = activity.favourites.viewFor(item.id)!!.boundsIn(root)
            assertTrue("$item at $b", b.top >= 0 && b.bottom <= root.height)
        }
        dir?.let { shoot(it, "home-list-landscape") }
        update { it.copy(homeStyle = "GRID") }
        activity.onOpenAppDrawer()
        dir?.let { shoot(it, "drawer-landscape") }
    }

    @Test
    fun iconsCanHaveTheirOwnSwipe() {
        loadApps()
        fun assign(action: SwipeAction) =
            app.workspaceLayoutManager.updateItem((icon("maps") as WorkspaceItem.AppIcon).copy(swipeUp = action.encode()))
        fun swipe(name: String) = boundsOf(icon(name)).let {
            finger.swipe(it.exactCenterX(), it.exactCenterY(), it.exactCenterX(), it.exactCenterY() - 700)
        }
        assign(SwipeAction.OpenApp(apps.first { it.packageName == "com.notes" }.id))
        swipe("maps")
        assertEquals(listOf("com.notes"), app.fakeApps.launched)
        assertFalse(activity.drawer.isOpen)
        assign(SwipeAction.Run(GestureAction.OPEN_SETTINGS))
        swipe("maps")
        assertTrue(activity.settings.isOpen)
        activity.settings.close()
        swipe("chess")
        assertTrue("Other icons keep the normal swipe", activity.drawer.isOpen)
    }

    @Test
    fun notificationDotsFollowTheListener() {
        loadApps()
        app.notificationDots.value = mapOf(LauncherUiState.dotKey("com.phone", 0) to 1)
        finger.hold(50)
        assertTrue(activity.dock.viewFor(icon("phone").id)!!.contentDescription.contains("notifications"))
        assertFalse(activity.dock.viewFor(icon("messages").id)!!.contentDescription.contains("notifications"))
    }

    @Test
    fun automationRulesRunFromSystemEvents() {
        loadApps()
        val rule = AutomationRule(AutomationTrigger.Charging(true), AutomationAction.SetTheme("DARK"))
        val sneaky = AutomationRule(AutomationTrigger.Charging(true), AutomationAction.SwitchProfile("private"))
        update { it.copy(automationRules = AutomationRules.encode(listOf(rule, sneaky))) }
        app.sendBroadcast(Intent(Intent.ACTION_POWER_CONNECTED))
        waitFor("theme") { app.uiState.value.settings.themeMode == "DARK" }
        finger.hold(50)
        assertEquals("Rules never open the Private profile", "personal", app.profileManager.activeProfile.value.id)
    }

    @Test
    fun suggestedFoldersGoOnANewPage() {
        loadApps()
        finger.down(540f, 300f)
        finger.hold(700)
        finger.up(540f, 300f)
        clickText("Suggest folders")
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).performClick()
        finger.hold(50)
        val folder = layout.items.filterIsInstance<WorkspaceItem.Folder>().single()
        assertEquals("Productivity", folder.title)
        assertEquals(2, folder.position.pageIndex)
        assertEquals(2, activity.workspace.currentPage)
    }

    @Test
    fun backupRestoresLayoutSettingsAndHiddenApps() {
        loadApps()
        update { it.copy(gridColumns = 6) }
        app.fakeApps.setAppHidden(apps.first { it.packageName == "com.chess" }, true)
        waitFor("prune") { layout.items.size == 5 }
        val saved = layout
        val uri = android.net.Uri.parse("content://files/backup")
        val file = java.io.ByteArrayOutputStream()
        val files = shadowOf(app.contentResolver)
        files.registerOutputStream(uri, file)
        val flow = activity.backup
        flow.write(uri, "long passphrase".toCharArray())
        waitFor("backup") { ShadowToast.getTextOfLatestToast() != null }
        assertEquals("Backup saved", ShadowToast.getTextOfLatestToast())
        assertFalse(file.toString().contains("chess"))
        files.registerInputStreamSupplier(uri) { file.toByteArray().inputStream() }

        app.resetEverything()
        app.fakeApps.setAppHidden(apps.first { it.packageName == "com.chess" }, false)
        waitFor("reset") { app.uiState.value.settings.gridColumns == 5 && layout != saved }

        flow.read(uri, "wrong".toCharArray())
        waitFor("refusal") { ShadowToast.getTextOfLatestToast().startsWith("Wrong passphrase") }
        assertTrue(layout != saved)

        flow.read(uri, "long passphrase".toCharArray())
        waitFor("question") { (org.robolectric.shadows.ShadowDialog.getLatestDialog() as? androidx.appcompat.app.AlertDialog)?.isShowing == true }
        assertTrue("Nothing changes before confirming", layout != saved)
        (org.robolectric.shadows.ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog)
            .getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).performClick()
        waitFor("restore") { ShadowToast.getTextOfLatestToast() == "Backup restored" }
        assertEquals(saved, layout)
        assertEquals(6, app.uiState.value.settings.gridColumns)
        assertEquals(listOf("com.chess"), app.fakeApps.hiddenAppsFlow.value.map { it.packageName })
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-240dpi")
    fun largeScreensGetATaskbar() {
        loadApps()
        assertTrue(activity.canLockRotation.not())
        waitFor("landscape") { app.uiState.value.isLandscape }
        layoutPass()
        val dock = activity.dock
        assertTrue(dock.left > 0 && dock.right < activity.dragLayer.width && dock.bottom > activity.dragLayer.height * 0.9)
        System.getProperty("screenshots")?.let { shoot(File(it), "tablet-taskbar") }
    }

    @Test
    fun searchBarCanBeHiddenAndDrawerSortedByUse() {
        loadApps()
        update { it.copy(showSearchBar = false, drawerSort = "NEWEST") }
        layoutPass()
        assertFalse("Search" in texts(activity.dragLayer))
        val newest = app.fakeApps.appsFlow.value.last()
        app.fakeApps.load(*app.fakeApps.appsFlow.value.map { if (it.id == newest.id) it.copy(firstInstallTime = 5) else it }.toTypedArray())
        waitFor("newest first") { activity.drawer.shownApps.firstOrNull()?.id == newest.id }
        activity.onOpenAppDrawer()
        activity.drawer.showLetter('C')
        assertEquals(activity.drawer.shownApps.map { it.displayLabel.lowercase() }.sorted(), activity.drawer.shownApps.map { it.displayLabel.lowercase() })
    }

    @Test
    fun pinnedShortcutIsAddedOnceThereIsRoom() {
        loadApps()
        fun shortcut(id: String) = WorkspaceItem.Shortcut(id, ItemPosition(0, 0, 0), "com.browser", id, "News page")
        assertTrue(runBlocking { app.hasRoomForShortcut() })
        app.addShortcut(shortcut("one"))
        assertEquals("one", (layout.find("one") as WorkspaceItem.Shortcut).shortcutId)
        waitFor("icon on home") { "News page" in texts(activity.workspace) }
        update { it.copy(layoutLocked = true) }
        assertFalse(runBlocking { app.hasRoomForShortcut() })
        update { it.copy(layoutLocked = false, homeStyle = "LIST") }
        app.addShortcut(shortcut("two"))
        assertTrue(layout.dock.any { it.id == "two" })
    }

    @Test
    fun searchOffersUnitsSettingsAndWeb() {
        activity.onOpenSearch()
        activity.search.field.setText("10 km to miles")
        waitFor("conversion") { activity.search.results.firstOrNull()?.title == "= 6.213712 mi" }
        assertEquals("Find in the app store", activity.search.results.last().title)
        activity.search.field.setText("gestures")
        waitFor("section") { activity.search.results.firstOrNull()?.title == "Gestures" }
        activity.search.results.first().onClick(activity)
        assertTrue(activity.settings.isOpen)
        assertEquals(SettingsCategory.GESTURES, activity.settings.category)
    }

    @Test
    fun gesturesCanOpenApps() {
        loadApps()
        val notes = SwipeAction.OpenApp(apps.first { it.packageName == "com.notes" }.id).encode()
        update { it.copy(gestures = mapOf("SWIPE_DOWN" to notes, "HOME_BUTTON" to "OPEN_SEARCH")) }
        finger.swipe(540f, 300f, 540f, 1000f)
        assertEquals(listOf("com.notes"), app.fakeApps.launched)

        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        controller.pause().stop()
        controller.start().newIntent(home).resume()
        assertFalse("Returning from an app is not a second press", activity.search.isOpen)
        controller.pause().newIntent(home).resume()
        assertTrue(activity.search.isOpen)
    }

    @Test
    fun homeButtonReturnsToTheDefaultPage() {
        loadApps()
        update { it.copy(defaultPage = 1, gestures = mapOf("HOME_BUTTON" to "OPEN_SEARCH")) }
        layoutPass()
        assertEquals(0, activity.workspace.currentPage)
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        controller.pause().newIntent(home).resume()
        assertEquals(1, activity.workspace.currentPage)
        assertFalse(activity.search.isOpen)
    }

    @Test
    fun endlessPagesWrapAround() {
        loadApps()
        app.workspaceLayoutManager.addPage()
        layoutPass()
        fun swipe(from: Float, to: Float) {
            finger.swipe(from, 300f, to, 300f)
            finger.hold(600)
            layoutPass()
        }
        swipe(200f, 900f)
        assertEquals("Off by default", 0, activity.workspace.currentPage)
        fun settledAt(page: Int) = waitFor("settling") {
            finger.hold(50)
            activity.workspace.computeScroll() // called for each frame on a phone
            activity.workspace.scrollX == page * activity.workspace.width
        }
        for (reduced in listOf(true, false)) {
            update { it.copy(infinitePages = true, reducedMotion = reduced) }
            layoutPass()
            swipe(200f, 900f)
            assertEquals(2, activity.workspace.currentPage)
            settledAt(2)
            swipe(900f, 200f)
            assertEquals(0, activity.workspace.currentPage)
            settledAt(0)
        }
    }

    @Test
    fun launcherActionsWorkAsIconsAndStay() {
        loadApps()
        app.addShortcut(WorkspaceItem.Shortcut("act", ItemPosition(0, 0, 0), app.packageName, "action:OPEN_SETTINGS", "Open launcher settings"))
        app.fakeApps.uninstall("com.chess")
        waitFor("icon") { activity.workspace.viewFor("act") != null }
        activity.workspace.viewFor("act")!!.performClick()
        assertTrue(activity.settings.isOpen)
    }

    @Test
    fun folderCanOpenItsFirstApp() {
        loadApps()
        val from = boundsOf(icon("chess"))
        val to = boundsOf(icon("maps"))
        finger.longPressAndDrag(from.exactCenterX(), from.exactCenterY(), to.exactCenterX(), to.exactCenterY())
        fun folder() = layout.items.filterIsInstance<WorkspaceItem.Folder>().single()
        app.workspaceLayoutManager.updateItem(folder().copy(opensFirstApp = true))
        layoutPass()
        activity.workspace.viewFor(folder().id)!!.performClick()
        assertEquals(listOf("com.maps"), app.fakeApps.launched)
        assertFalse(activity.folder.isOpen)
        val at = boundsOf(folder())
        finger.swipe(at.exactCenterX(), at.exactCenterY(), at.exactCenterX(), at.exactCenterY() - 700)
        assertTrue(activity.folder.isOpen)
        assertFalse(activity.drawer.isOpen)
    }

    @Test
    fun customTabsFilterTheDrawer() {
        loadApps()
        val ids = apps.filter { it.packageName in listOf("com.maps", "com.chess") }.map { it.id }.toSet()
        update { it.copy(drawerTabs = CustomTabs.encode(listOf(CustomTab("t", "Trips", ids))), drawerCategories = false) }
        activity.onOpenAppDrawer()
        layoutPass()
        finger.swipe(800f, 1200f, 200f, 1200f)
        assertEquals("Trips", activity.drawer.selectedTitle)
        assertEquals(listOf("com.chess", "com.maps"), activity.drawer.shownApps.map { it.packageName })
        finger.swipe(200f, 1200f, 800f, 1200f)
        assertEquals(apps.size, activity.drawer.shownApps.size)
        update { it.copy(drawerTabs = "broken") }
        assertEquals(apps.size, activity.drawer.shownApps.size)
    }

    @Test
    fun dockAndPageDotsCanBeHidden() {
        loadApps()
        layoutPass()
        val before = activity.workspace.height
        update { it.copy(showDock = false, showPageDots = false) }
        layoutPass()
        assertEquals(View.GONE, activity.dock.visibility)
        assertTrue(activity.workspace.height > before)
        assertEquals("The dock keeps its icons", 4, layout.dock.size)
        // Dropping near the bottom lands on the page, not in the hidden dock.
        val from = boundsOf(icon("chess"))
        finger.longPressAndDrag(from.exactCenterX(), from.exactCenterY(), 900f, activity.workspace.bottom - 60f)
        assertEquals(4, layout.dock.size)
    }

    @Test
    fun appIconCanBeReplaced() {
        loadApps()
        val maps = apps.first { it.packageName == "com.maps" }
        app.fakeApps.setCustomIcon(maps, CustomIcon.Symbol("map").encode())
        activity.iconPicker.show(AppGlyphs.all.keys.map { IconPickerView.Choice(it, CustomIcon.Symbol(it)) }) {}
        assertTrue(activity.iconPicker.shown.size > 30)
        activity.iconPicker.close()
        for (key in listOf("symbol:map", "symbol:gone", "pack:not.installed/x", "image:../../layout.json", "rubbish")) {
            val view = android.widget.ImageView(activity)
            app.iconEngine.loadInto(view, maps.copy(customIconKey = key), app.uiState.value.iconStyle, 96)
            waitFor("a picture for $key") {
                finger.hold(20)
                view.drawable != null
            }
        }
        assertNull(CustomIcon.decode("image:../../layout.json"))
    }

    @Test
    fun countsReplaceDots() {
        loadApps()
        update { it.copy(notificationCounts = true) }
        app.notificationDots.value = mapOf(LauncherUiState.dotKey("com.phone", 0) to 12)
        finger.hold(50)
        assertTrue(activity.dock.viewFor(icon("phone").id)!!.contentDescription.contains("12 notifications"))
    }

    @Test
    fun importedHomeReplacesTheUprightOne() {
        loadApps()
        val maps = WorkspaceLayoutManager.iconFor(apps.first { it.packageName == "com.maps" }, ItemPosition(1, 5, 7))
        val gone = maps.copy(id = "gone", position = ItemPosition(0, 0, 0), packageName = "com.gone")
        val imported = ImportedLayout(LayoutState(listOf(maps, gone), pageCount = 2), 6, 8, 0, 0)
        assertEquals(1, app.countMissing(imported.layout))
        val job = activity.lifecycleScope.launch { app.importLayout(imported) }
        waitFor("import") { job.isCompleted }
        layoutPass()
        assertEquals(listOf(maps), layout.items)
        assertEquals(6, app.uiState.value.columns)
        assertEquals(8, app.uiState.value.rows)
    }

    @Test
    fun newAppsCanBeAddedToHome() {
        loadApps()
        fun install(name: String) {
            app.fakeApps.load(*(app.fakeApps.appsFlow.value + testApp(name)).toTypedArray())
            finger.hold(100)
        }
        fun isOnHome(name: String) = (layout.items).any { (it as? WorkspaceItem.AppIcon)?.packageName == "com.$name" }
        install("first")
        assertFalse("Off by default", isOnHome("first"))
        update { it.copy(addNewApps = true) }
        install("second")
        assertTrue(isOnHome("second"))
        assertFalse(isOnHome("first"))
    }

    /** Writes PNGs for a person to look at when -Dscreenshots=<dir> is given. */
    @Test
    fun screenshots() {
        val dir = System.getProperty("screenshots")?.let(::File) ?: return
        dir.mkdirs()
        loadApps()
        shoot(dir, "home")
        val maps = boundsOf(icon("maps"))
        finger.down(maps.exactCenterX(), maps.exactCenterY())
        finger.hold(700)
        finger.up(maps.exactCenterX(), maps.exactCenterY())
        shoot(dir, "menu")
        activity.dragLayer.menu.dismiss()
        for (name in listOf("chess", "music")) {
            val from = boundsOf(icon(name))
            val to = (layout.items.firstOrNull { it is WorkspaceItem.Folder } ?: icon("maps")).let(::boundsOf)
            finger.longPressAndDrag(from.exactCenterX(), from.exactCenterY(), to.exactCenterX(), to.exactCenterY())
        }
        shoot(dir, "home-folder")
        activity.workspace.viewFor(layout.items.first { it is WorkspaceItem.Folder }.id)!!.performClick()
        shoot(dir, "folder")
        activity.folder.close()
        activity.onOpenAppDrawer()
        shoot(dir, "drawer")
        update { it.copy(drawerViewMode = "LIST", themeMode = "DARK") }
        shoot(dir, "drawer-list-dark")
        activity.onOpenSearch()
        activity.search.field.setText("ca")
        waitFor("results") { activity.search.results.isNotEmpty() }
        shoot(dir, "search-dark")
        activity.onOpenCommandPalette()
        shoot(dir, "commands-dark")
        activity.onOpenSettings()
        shoot(dir, "settings-dark")
        clickText("Icons")
        shoot(dir, "settings-icons-dark")
        activity.settings.show(SettingsCategory.GESTURES)
        shoot(dir, "settings-gestures-dark")
        activity.settings.show(SettingsCategory.HOME_SCREEN)
        shoot(dir, "settings-home-dark")
        activity.settings.show(SettingsCategory.PROFILES)
        shoot(dir, "settings-profiles-dark")
        activity.settings.close()
        app.notificationDots.value = mapOf(LauncherUiState.dotKey("com.phone", 0) to 1, LauncherUiState.dotKey("com.messages", 0) to 3)
        update { it.copy(homeStyle = "LIST", themeMode = "DARK") }
        shoot(dir, "home-list")
        update { it.copy(homeStyle = "GRID", themeMode = "LIGHT", allowRotation = true) }
        shoot(dir, "home-dots")
        for (page in listOf(SettingsCategory.DOCK_FOLDERS, SettingsCategory.APP_DRAWER, SettingsCategory.GESTURES)) {
            activity.openSettings(page)
            shoot(dir, "new-settings-" + page.name.lowercase())
        }
        activity.settings.close()
        activity.iconPicker.show(AppGlyphs.all.keys.map { IconPickerView.Choice(it, CustomIcon.Symbol(it)) }) {}
        shoot(dir, "new-icon-picker")
        activity.iconPicker.close()
        GestureAction.entries.drop(1).take(8).forEach {
            app.addShortcut(WorkspaceItem.Shortcut(it.name, ItemPosition(0, 0, 0), app.packageName, "action:" + it.name, it.displayName))
        }
        for (style in FolderStyle.entries) {
            update { it.copy(folderStyle = style.name, notificationCounts = true, dockLabels = true, labelLines = 2, themeMode = "DARK") }
            shoot(dir, "new-home-" + style.name.lowercase())
        }
        update { it.copy(gridColumns = 9, gridRows = 12, iconSizeDp = 40, dockBackground = false, dockLabels = false, labelLines = 1, labelSizeSp = 9) }
        shoot(dir, "new-home-dense")
        val clocks = android.widget.LinearLayout(activity).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            for (id in listOf(R.layout.widget_clock, R.layout.widget_clock_date, R.layout.widget_date)) {
                addView(activity.layoutInflater.inflate(id, this, false), ViewGroup.LayoutParams.MATCH_PARENT, 400)
            }
        }
        activity.dragLayer.addView(clocks)
        shoot(dir, "new-widgets")
        activity.dragLayer.removeView(clocks)
        update { it.copy(gridColumns = 5, gridRows = 6, iconSizeDp = 56, dockBackground = true, labelSizeSp = 12, notificationCounts = false) }
        val real = listOf(
            "android.dialer" to "Phone", "android.messaging" to "Messages", "android.chrome" to "Chrome", "android.camera" to "Camera",
            "android.calendar" to "Calendar", "android.deskclock" to "Clock", "android.calculator2" to "Calculator", "android.contacts" to "Contacts",
            "android.settings" to "Settings", "android.email" to "Email", "google.android.apps.maps" to "Maps", "android.music" to "Music",
            "android.documentsui" to "Files", "google.android.apps.photos" to "Photos", "android.vending" to "Store", "chess" to "Chess"
        )
        app.fakeApps.load(*real.mapIndexed { i, (name, label) -> testApp(name, color = apps[i % apps.size].let { a -> (a.icon as android.graphics.drawable.ColorDrawable).color }).copy(label = label) }.toTypedArray())
        activity.onOpenAppDrawer()
        update { it.copy(drawerViewMode = "GRID") }
        for (mode in listOf("DARK", "NEON", "LIGHT")) {
            update { it.copy(themedIcons = true, themeMode = mode) }
            shoot(dir, "themed-" + mode.lowercase())
        }
    }

    private fun shoot(dir: File, name: String) {
        repeat(5) {
            Thread.sleep(40) // icons render on a background thread
            layoutPass()
        }
        val view = activity.dragLayer
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawPaint(Paint().apply {
            shader = LinearGradient(0f, 0f, view.width.toFloat(), view.height.toFloat(), 0xFF27406B.toInt(), 0xFFB0657A.toInt(), Shader.TileMode.CLAMP)
        })
        view.draw(canvas)
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
