package org.nextgen.launcher

import android.content.Context
import android.content.pm.ShortcutInfo
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import org.nextgen.launcher.core.data.AppRepository
import org.nextgen.launcher.core.model.AppCategory
import org.nextgen.launcher.core.model.AppInfo
import org.robolectric.Shadows.shadowOf

/** In-memory catalog; [load] plays the part of the slow first load. */
class FakeAppRepository : AppRepository {
    private var all = emptyList<AppInfo>()
    override val appsFlow = MutableStateFlow(emptyList<AppInfo>())
    override val hiddenAppsFlow = MutableStateFlow(emptyList<AppInfo>())
    override val isLoaded = MutableStateFlow(false)
    val launched = mutableListOf<String>()

    fun load(vararg apps: AppInfo) {
        publish(apps.toList())
        isLoaded.value = true
    }

    private fun publish(apps: List<AppInfo>) {
        all = apps
        hiddenAppsFlow.value = apps.filter { it.isHidden }.sortedBy { it.displayLabel }
        appsFlow.value = apps.filter { !it.isHidden }.sortedBy { it.displayLabel }
    }

    fun uninstall(packageName: String) = publish(all.filter { it.packageName != packageName })

    override suspend fun refreshApps() = Unit
    override fun launchApp(context: Context, app: AppInfo) = launched.add(app.packageName)
    override fun openAppInfo(context: Context, app: AppInfo) = Unit
    override fun requestUninstall(context: Context, app: AppInfo) = true
    override fun setAppHidden(app: AppInfo, hidden: Boolean) =
        publish(all.map { if (it.id == app.id) it.copy(isHidden = hidden) else it })
    override fun setCustomLabel(app: AppInfo, customLabel: String?) =
        publish(all.map { if (it.id == app.id) it.copy(customLabel = customLabel) else it })
    override fun setCustomIcon(app: AppInfo, key: String?) =
        publish(all.map { if (it.id == app.id) it.copy(customIconKey = key) else it })
    override fun isInstalled(packageName: String, userSerial: Long) = all.any { it.packageName == packageName }
    override fun getShortcuts(app: AppInfo) = emptyList<ShortcutInfo>()
    override fun getShortcutIcon(packageName: String, shortcutId: String, userSerial: Long) = null
    override fun exportState() = JSONObject().put("hidden", JSONArray(all.filter { it.isHidden }.map { it.id }))
    override suspend fun importState(json: JSONObject) {
        val hidden = json.getJSONArray("hidden").let { a -> List(a.length()) { a.getString(it) } }
        publish(all.map { it.copy(isHidden = it.id in hidden) })
    }
    override fun launchShortcut(packageName: String, shortcutId: String, userSerial: Long) = false
}

class TestLauncherApplication : LauncherApplication() {
    val fakeApps = FakeAppRepository()
    override fun createAppRepository(): AppRepository = fakeApps
    override fun watchForCrashes() = Unit
}

fun testApp(name: String, category: AppCategory = AppCategory.UNCATEGORIZED, color: Int = Color.BLUE) = AppInfo(
    id = AppInfo.idOf("com.$name", "Main", AppInfo.OWNER),
    packageName = "com.$name",
    activityName = "Main",
    label = name.replaceFirstChar(Char::uppercase),
    icon = ColorDrawable(color),
    category = category
)

/** Runs the main looper until [condition] holds; settings and the layout file use real background threads. */
fun waitFor(what: String, condition: () -> Boolean) {
    // Generous, because CI runs lint on the same cores. A passing wait ends as soon as the condition holds.
    val deadline = System.nanoTime() + 20_000_000_000
    while (true) {
        shadowOf(Looper.getMainLooper()).idle()
        if (condition()) return
        check(System.nanoTime() < deadline) { "Timed out waiting for: $what" }
        Thread.sleep(5)
    }
}

/** Plays touches on a root view in its own coordinates. */
class Finger(private val root: View) {
    private var downTime = 0L

    private fun send(action: Int, x: Float, y: Float) {
        if (action == MotionEvent.ACTION_DOWN) downTime = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
        root.dispatchTouchEvent(event)
        event.recycle()
    }

    fun down(x: Float, y: Float) = send(MotionEvent.ACTION_DOWN, x, y)
    fun move(x: Float, y: Float) = send(MotionEvent.ACTION_MOVE, x, y)
    fun up(x: Float, y: Float) = send(MotionEvent.ACTION_UP, x, y)
    fun hold(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms))

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float) {
        down(x1, y1)
        for (i in 1..10) {
            hold(10)
            move(x1 + (x2 - x1) * i / 10, y1 + (y2 - y1) * i / 10)
        }
        up(x2, y2)
        hold(400)
    }

    fun tap(x: Float, y: Float) {
        down(x, y)
        hold(20)
        up(x, y)
        hold(20)
    }

    fun longPressAndDrag(x1: Float, y1: Float, x2: Float, y2: Float) {
        down(x1, y1)
        hold(700)
        move(x1 + (x2 - x1) / 2, y1 + (y2 - y1) / 2)
        move(x2, y2)
        up(x2, y2)
        hold(50)
    }
}
