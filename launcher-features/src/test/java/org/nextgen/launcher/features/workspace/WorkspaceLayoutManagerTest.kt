package org.nextgen.launcher.features.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.widgets.WidgetManager

class WorkspaceLayoutManagerTest {

    private lateinit var manager: WorkspaceLayoutManager
    private val state get() = manager.state.value

    @Before
    fun setUp() {
        manager = WorkspaceLayoutManager()
    }

    private fun icon(name: String, x: Int = 0, y: Int = 0, page: Int = 0, serial: Long = AppInfo.OWNER) =
        WorkspaceItem.AppIcon(name, ItemPosition(page, x, y), "com.$name", "Main", name, userSerial = serial)

    private fun coordinator() = DragAndDropCoordinator(5, 6, 100f, 100f, 0f, 0f)

    private fun dropOnCell(item: WorkspaceItem, x: Int, y: Int, page: Int = 0) =
        manager.applyDrop(item, coordinator().resolveDropAction(item, page, x, y, state.items))

    @Test
    fun layoutSurvivesARoundTrip() {
        val original = LayoutState(
            items = listOf(
                icon("a", 1, 2).copy(customLabel = "Renamed", isWorkProfile = true, userSerial = 10),
                WorkspaceItem.Folder("f", ItemPosition(1, 0, 0), "Games", listOf(icon("b"), icon("c"))),
                WorkspaceItem.Widget("w", ItemPosition(1, 1, 1, 3, 2), 7, "p", "c", 100, 50),
                WorkspaceItem.Shortcut("s", ItemPosition(0, 0, 0), "p", "sid", "Call", "uri", 10)
            ),
            dock = listOf(icon("d"), icon("e")).reindexed(),
            pageCount = 4
        )
        manager.restore(original)
        val copy = WorkspaceLayoutManager()
        assertTrue(copy.importFromJson(manager.exportToJson()))
        assertEquals(original, copy.state.value)
        assertFalse(copy.importFromJson("{broken"))
        assertEquals("A failed import changes nothing", original, copy.state.value)
    }

    @Test
    fun droppingIconOnIconMakesAFolderAndUndoRestoresIt() {
        manager.restore(LayoutState(listOf(icon("a", 0, 0), icon("b", 1, 0))))
        assertTrue(dropOnCell(state.find("a")!!, 1, 0))
        val folder = state.items.single() as WorkspaceItem.Folder
        assertEquals(listOf("b", "a"), folder.items.map { it.id })
        assertEquals(1, folder.position.cellX)

        assertTrue(manager.undo())
        assertEquals(setOf("a", "b"), state.items.map { it.id }.toSet())
    }

    @Test
    fun draggingOutOfAFolderCollapsesIt() {
        val folder = WorkspaceItem.Folder("f", ItemPosition(0, 2, 2), "F", listOf(icon("a"), icon("b")))
        manager.restore(LayoutState(listOf(folder)))
        assertTrue(dropOnCell(folder.items[0], 0, 0))
        assertEquals(ItemPosition(0, 2, 2), state.find("b")!!.position)
        assertEquals(ItemPosition(0, 0, 0), state.find("a")!!.position)
    }

    @Test
    fun droppingBackOnTheSameFolderChangesNothing() {
        val folder = WorkspaceItem.Folder("f", ItemPosition(0, 2, 2), "F", listOf(icon("a"), icon("b")))
        manager.restore(LayoutState(listOf(folder)))
        assertFalse(dropOnCell(folder.items[0], 2, 2))
        assertEquals(folder, state.items.single())
    }

    @Test
    fun widgetsCannotLandOnOtherItems() {
        val widget = WorkspaceItem.Widget("w", ItemPosition(0, 0, 0, 2, 2), 1, "p", "c")
        manager.restore(LayoutState(listOf(widget, icon("a", 3, 3))))
        assertFalse(dropOnCell(widget, 2, 2))
        assertTrue(dropOnCell(widget, 1, 0))
    }

    @Test
    fun dockInsertsReordersGroupsAndRespectsCapacity() {
        manager.restore(LayoutState(listOf(icon("x", 0, 0)), listOf(icon("a"), icon("b"), icon("c")).reindexed()))
        fun drop(id: String, slot: Float, capacity: Int = 5) = manager.applyDrop(
            state.find(id)!!, DragAndDropCoordinator.resolveDockDrop(state.find(id)!!, slot, state.dock, capacity)
        )
        assertTrue(drop("a", 2.95f))
        assertEquals(listOf("b", "c", "a"), state.dock.map { it.id })
        assertEquals(listOf(0, 1, 2), state.dock.map { it.position.cellX })

        assertFalse("A full dock has no room beside an empty slot", drop("x", 3.5f, capacity = 3))
        assertTrue("Dropping on the centre groups", drop("x", 1.5f, capacity = 3))
        assertTrue(state.dock[1] is WorkspaceItem.Folder)
        assertTrue(state.items.isEmpty())
    }

    @Test
    fun newItemsGoToTheNextPageWhenFull() {
        manager.restore(LayoutState((0 until 4).map { icon("i$it", it % 2, it / 2) }, pageCount = 1))
        assertEquals(1, manager.addToFirstVacant(icon("new"), 0, 2, 2))
        assertEquals(2, state.pageCount)
    }

    @Test
    fun shrinkingTheGridKeepsEveryItemReachable() {
        manager.restore(LayoutState(listOf(icon("a", 6, 7), icon("b", 0, 0), WorkspaceItem.Widget("w", ItemPosition(0, 0, 1, 6, 2), 1, "p", "c"))))
        manager.fitToGrid(4, 4)
        assertEquals(3, state.items.size)
        for (item in state.items) {
            assertTrue(item.position.cellX + item.position.spanX <= 4 && item.position.cellY + item.position.spanY <= 4)
            assertTrue(state.items.none { it !== item && it.position.overlaps(item.position) })
        }
    }

    @Test
    fun uninstalledAppsAreRemovedEverywhereAndNotBroughtBackByUndo() {
        val folder = WorkspaceItem.Folder("f", ItemPosition(0, 1, 0), "F", listOf(icon("gone2"), icon("b")))
        manager.restore(LayoutState(listOf(icon("gone", 0, 0), folder), listOf(icon("gone3"), icon("d")).reindexed()))
        manager.removeItem("d")
        manager.pruneMissing { pkg, _, _ -> !pkg.startsWith("com.gone") }
        assertEquals(listOf("b"), state.items.map { it.id })
        assertTrue(state.dock.isEmpty())
        manager.undo()
        assertEquals(listOf("d"), state.dock.map { it.id })
    }

    @Test
    fun removingAPageShiftsLaterPages() {
        manager.restore(LayoutState(listOf(icon("a", page = 0), icon("b", page = 1), icon("c", page = 2)), pageCount = 3))
        assertTrue(manager.removePage(1))
        assertNull(state.find("b"))
        assertEquals(1, state.find("c")!!.position.pageIndex)
        assertTrue(manager.removePage(1))
        assertFalse("The last page stays", manager.removePage(0))
    }

    @Test
    fun widgetResizeRespectsNeighboursAndEdges() {
        manager.restore(LayoutState(listOf(WorkspaceItem.Widget("w", ItemPosition(0, 0, 0, 2, 2), 1, "p", "c"), icon("a", 3, 0))))
        assertTrue(manager.resize("w", 3, 2, 5, 6))
        assertFalse(manager.resize("w", 4, 2, 5, 6))
        assertFalse(manager.resize("w", 3, 7, 5, 6))
        assertFalse(manager.resize("w", 0, 1, 5, 6))
    }

    @Test
    fun defaultLayoutPutsEverydayAppsInTheDock() {
        val apps = listOf("com.android.dialer", "com.android.chrome", "com.android.camera2", "com.a", "com.b", "com.c")
            .map { AppInfo(it, it, "Main", it) } + AppInfo("work", "com.android.dialer", "Main", "W", userSerial = 10)
        val layout = WorkspaceLayoutManager.defaultLayout(apps, 5, 6, 5)
        assertEquals(
            listOf("com.android.dialer", "com.android.chrome", "com.android.camera2"),
            layout.dock.map { (it as WorkspaceItem.AppIcon).packageName }
        )
        assertEquals(3, layout.items.size)
        assertTrue(layout.items.all { it.position.cellY == 5 })
        assertEquals("No app appears twice", 6, (layout.items + layout.dock).map { it.id }.toSet().size)
    }

    @Test
    fun iconsResolveToTheRightProfile() {
        val personal = AppInfo("1", "com.a", "Main", "A")
        val work = AppInfo("2", "com.a", "Main", "A", userSerial = 10)
        val apps = listOf(personal, work)
        assertEquals(work, icon("a", serial = 10).resolve(apps))
        assertEquals(personal, icon("a").copy(activityName = "RenamedByUpdate").resolve(apps))
        assertNull(icon("a", serial = 11).resolve(apps))
    }

    @Test
    fun widgetSpansUsePixels() {
        assertEquals(Pair(2, 1), WidgetManager.calculateCellSpan(300, 120, 200, 260, 5, 6))
        assertEquals(Pair(5, 6), WidgetManager.calculateCellSpan(9000, 9000, 200, 260, 5, 6))
    }

    @Test
    fun reflowKeepsOrderAndFitsTheOtherGrid() {
        val source = LayoutState((0 until 20).map { icon("i$it", it % 4, it / 4) }, listOf(icon("d")).reindexed())
        val result = WorkspaceLayoutManager.reflow(source, 7, 2)
        assertEquals(source.items.map { it.id }, result.items.map { it.id })
        assertEquals(2, result.pageCount)
        assertEquals(ItemPosition(1, 5, 0), result.items.last().position)
        assertEquals(source.dock, result.dock)
    }

    @Test
    fun severalFoldersAreAddedAndUndoneTogether() {
        manager.restore(LayoutState(listOf(icon("a"))))
        val folders = (0 until 5).map { WorkspaceItem.Folder("f$it", ItemPosition(0, 0, 0), "F", listOf(icon("x$it"), icon("y$it"))) }
        assertTrue(manager.addAllToNewPages(folders, 2, 2))
        assertEquals(3, state.pageCount)
        assertEquals("Existing pages are left alone", listOf("a"), state.items.filter { it.position.pageIndex == 0 }.map { it.id })
        manager.undo()
        assertEquals(1, state.items.size)
    }
}
