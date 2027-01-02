package org.nextgen.launcher.features.search

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.nextgen.launcher.core.model.AppInfo

class ShortcutSearchProviderTest {
    private val browser = AppInfo("browser", "com.browser", "Main", "Browser")
    private var time = 0L
    private var loads = 0
    private var hidden = false
    private val provider = ShortcutSearchProvider(
        load = { loads++; listOf(AppShortcut("new", "New tab", browser)) },
        isVisible = { !hidden }, onLaunch = {}, now = { time }
    )

    private fun titles(query: String) = runBlocking { provider.search(query) }.map { it.title }

    @Test
    fun findsShortcutsAndReadsThemOncePerMinute() {
        assertEquals(listOf("New tab"), titles("new tab"))
        titles("new")
        assertEquals(1, loads)
        time = 61_000
        titles("new")
        assertEquals(2, loads)
    }

    @Test
    fun appHiddenAfterLoadingDisappearsAtOnce() {
        titles("new tab")
        hidden = true
        assertEquals(emptyList<String>(), titles("new tab"))
    }
}
