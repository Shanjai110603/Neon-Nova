package org.nextgen.launcher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class CrashGuardTest {
    @get:Rule val folder = TemporaryFolder()
    private var time = 0L

    private fun start() = CrashGuard(folder.root) { time }

    @Test
    fun pausesWidgetsOnlyAfterRepeatedCrashesAtStart() {
        repeat(3) {
            val guard = start()
            assertFalse(guard.widgetsPaused)
            guard.record(IllegalStateException("broken widget"))
        }
        val paused = start()
        assertTrue(paused.widgetsPaused)
        assertTrue(paused.lastCrash!!.contains("broken widget"))
        paused.onStable()
        assertTrue("a stable run must not bring the crash back", start().widgetsPaused)
        paused.resumeWidgets()
        assertFalse(start().widgetsPaused)
    }

    @Test
    fun crashesLongAfterStartDoNotCount() {
        repeat(5) {
            val guard = start()
            time += CrashGuard.STABLE_MS
            guard.record(IllegalStateException())
        }
        assertFalse(start().widgetsPaused)
    }

    @Test
    fun aStableRunForgetsEarlierCrashes() {
        repeat(2) { start().record(IllegalStateException()) }
        start().onStable()
        start().record(IllegalStateException())
        assertFalse(start().widgetsPaused)
    }
}
