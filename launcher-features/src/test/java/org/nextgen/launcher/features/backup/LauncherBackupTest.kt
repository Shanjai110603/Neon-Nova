package org.nextgen.launcher.features.backup

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test
import org.nextgen.launcher.core.data.LauncherSettings
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.backup.LauncherBackup.ReadResult
import org.nextgen.launcher.features.workspace.LayoutKey
import org.nextgen.launcher.features.workspace.LayoutState

class LauncherBackupTest {
    private val settings = LauncherSettings(
        gridColumns = 6, gridRows = 7, dockColumns = 4, iconSizeDp = 50, showLabels = false, iconShape = "CIRCLE",
        themeMode = "DARK", activeProfileId = "work", layoutLocked = true, drawerViewMode = "LIST", drawerColumns = 5,
        lockHiddenApps = true, reducedMotion = true, gestures = mapOf("SWIPE_UP" to "NONE"), homeStyle = "LIST",
        allowRotation = true, landscapeColumns = 8, landscapeRows = 4, iconPack = "com.pack", automationRules = "[1]", themedIcons = true,
            pageEffect = "CUBE", drawerSort = "NEWEST", showSearchBar = false, hideStatusBar = true
    )
    private val layout = LayoutState(
        listOf(WorkspaceItem.AppIcon("a", ItemPosition(0, 1, 1), "com.secret", "Main", "A", swipeUp = "app:x"))
    )
    private val text = LauncherBackup(settings, mapOf(LayoutKey.LANDSCAPE to layout), JSONObject().put("hidden", "x"))
        .encrypt("correct horse".toCharArray())

    @Test
    fun backupRestoresEverything() {
        val result = LauncherBackup.decrypt(text, "correct horse".toCharArray()) as ReadResult.Success
        assertEquals(settings, result.backup.settings)
        assertEquals(mapOf(LayoutKey.LANDSCAPE to layout), result.backup.layouts)
        assertEquals("x", result.backup.appState.getString("hidden"))
    }

    @Test
    fun contentsAreNotReadable() = assertFalse(text.contains("secret"))

    @Test
    fun wrongPassphraseAndOtherFilesAreToldApart() {
        assertSame(ReadResult.WrongPassphrase, LauncherBackup.decrypt(text, "wrong".toCharArray()))
        assertSame(ReadResult.NotABackup, LauncherBackup.decrypt("hello", "x".toCharArray()))
        assertSame(ReadResult.NotABackup, LauncherBackup.decrypt("{}", "x".toCharArray()))
    }
}
