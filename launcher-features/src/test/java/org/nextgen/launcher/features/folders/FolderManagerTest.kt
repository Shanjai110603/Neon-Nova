package org.nextgen.launcher.features.folders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.nextgen.launcher.core.model.AppCategory
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem

class FolderManagerTest {

    private lateinit var folderManager: FolderManager

    @Before
    fun setUp() {
        folderManager = FolderManager()
    }

    @Test
    fun testGenerateSmartFolderSuggestionsGroupsByCategory() {
        val testApps = listOf(
            createMockApp("com.slack", "Slack", AppCategory.PRODUCTIVITY),
            createMockApp("com.notion", "Notion", AppCategory.PRODUCTIVITY),
            createMockApp("com.trello", "Trello", AppCategory.PRODUCTIVITY),
            createMockApp("com.spotify", "Spotify", AppCategory.MEDIA),
            createMockApp("com.netflix", "Netflix", AppCategory.MEDIA),
            createMockApp("com.vlc", "VLC", AppCategory.MEDIA),
            createMockApp("com.solo", "SoloApp", AppCategory.GAMES) // Only 1 app, should be excluded (< 3)
        )

        val folders = folderManager.generateSmartFolderSuggestions(testApps)

        assertEquals("Should create 2 smart folders (Productivity and Media)", 2, folders.size)

        val productivityFolder = folders.find { it.title == AppCategory.PRODUCTIVITY.displayName }
        assertTrue("Productivity folder must be present", productivityFolder != null)
        assertEquals("Productivity folder must contain 3 items", 3, productivityFolder!!.items.size)

        val mediaFolder = folders.find { it.title == AppCategory.MEDIA.displayName }
        assertTrue("Media folder must be present", mediaFolder != null)
        assertEquals("Media folder must contain 3 items", 3, mediaFolder!!.items.size)
    }

    @Test
    fun testIgnoresUncategorizedAndHiddenApps() {
        val testApps = listOf(
            createMockApp("com.app1", "App1", AppCategory.UNCATEGORIZED),
            createMockApp("com.app2", "App2", AppCategory.UNCATEGORIZED),
            createMockApp("com.app3", "App3", AppCategory.UNCATEGORIZED),
            createMockApp("com.app4", "App4", AppCategory.UNCATEGORIZED),
            createMockApp("com.priv1", "Priv1", AppCategory.HIDDEN),
            createMockApp("com.priv2", "Priv2", AppCategory.HIDDEN),
            createMockApp("com.priv3", "Priv3", AppCategory.HIDDEN)
        )

        val folders = folderManager.generateSmartFolderSuggestions(testApps)
        assertTrue("Uncategorized and Hidden apps should not form smart folders", folders.isEmpty())
    }

    @Test
    fun testCreateFolderFromIcons() {
        val icon1 = WorkspaceItem.AppIcon(
            id = "icon_1",
            position = ItemPosition(0, 0, 0),
            packageName = "com.google.android.youtube",
            activityName = "com.google.android.youtube.MainActivity",
            label = "YouTube"
        )
        val icon2 = WorkspaceItem.AppIcon(
            id = "icon_2",
            position = ItemPosition(0, 1, 0),
            packageName = "com.spotify.music",
            activityName = "com.spotify.music.MainActivity",
            label = "Spotify"
        )

        val folder = folderManager.createFolderFromIcons(icon1, icon2, title = "Entertainment")

        assertEquals("Entertainment", folder.title)
        assertEquals(2, folder.items.size)
        assertEquals("com.google.android.youtube", folder.items[0].packageName)
        assertEquals("com.spotify.music", folder.items[1].packageName)
    }

    private fun createMockApp(packageName: String, label: String, category: AppCategory): AppInfo {
        return AppInfo(
            id = "$packageName.MainActivity",
            packageName = packageName,
            activityName = "$packageName.MainActivity",
            label = label,
            category = category
        )
    }
}
