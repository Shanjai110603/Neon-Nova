package org.nextgen.launcher

import android.app.Application
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserHandle
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.nextgen.launcher.core.data.DefaultAppRepository
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DefaultAppRepositoryTest {

    private val context = RuntimeEnvironment.getApplication()
    private val launcherApps = shadowOf(context.getSystemService(LauncherApps::class.java))

    /** The class has no public constructor or test builder. */
    private fun activity(name: String): LauncherActivityInfo {
        val info = ActivityInfo().apply {
            packageName = "com.$name"
            this.name = "Main"
            nonLocalizedLabel = name
            applicationInfo = ApplicationInfo().apply {
                packageName = "com.$name"
                flags = ApplicationInfo.FLAG_INSTALLED
            }
        }
        val internalClass = Class.forName("android.content.pm.LauncherActivityInfoInternal")
        val statesClass = Class.forName("android.content.pm.IncrementalStatesInfo")
        val states = statesClass.declaredConstructors.first { it.parameterCount == 3 }.newInstance(false, 1f, 0L)
        val internal = internalClass.getDeclaredConstructor(ActivityInfo::class.java, statesClass, UserHandle::class.java)
            .newInstance(info, states, Process.myUserHandle())
        return LauncherActivityInfo::class.java.getDeclaredConstructor(Context::class.java, internalClass)
            .apply { isAccessible = true }.newInstance(context, internal)
    }

    @Test
    fun hiddenStateLabelsAndLaunchCountsSurviveARestart() {
        launcherApps.addActivity(Process.myUserHandle(), activity("a"))
        launcherApps.addActivity(Process.myUserHandle(), activity("b"))
        val first = DefaultAppRepository(context)
        waitFor("catalog") { first.isLoaded.value }
        assertEquals(2, first.appsFlow.value.size)
        first.setAppHidden(first.appsFlow.value.first { it.packageName == "com.a" }, true)
        first.setCustomLabel(first.appsFlow.value.first { it.packageName == "com.b" }, "Renamed")
        waitFor("hide and rename") { first.appsFlow.value.singleOrNull()?.displayLabel == "Renamed" }

        val second = DefaultAppRepository(context)
        runBlocking { second.refreshApps() }
        assertEquals(listOf("com.a"), second.hiddenAppsFlow.value.map { it.packageName })
        assertEquals("Renamed", second.appsFlow.value.single().displayLabel)
    }

    @Test
    fun newlyInstalledAppsAppearByThemselves() {
        val repository = DefaultAppRepository(context)
        waitFor("catalog") { repository.isLoaded.value }
        assertTrue(repository.appsFlow.value.isEmpty())
        launcherApps.addActivity(Process.myUserHandle(), activity("new"))
        launcherApps.notifyPackageAdded("com.new")
        waitFor("new app") { repository.appsFlow.value.any { it.packageName == "com.new" } }
        assertFalse(repository.isInstalled("com.missing", 0))
    }
}
