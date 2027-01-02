package org.nextgen.launcher

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.io.IOException

/**
 * Keeps the last crash for the diagnostics report, and notices when the launcher keeps crashing right after
 * it starts. A home screen that cannot start leaves the phone hard to use, so widgets are then paused.
 */
class CrashGuard(private val directory: File, private val now: () -> Long = System::currentTimeMillis) {

    private val report = File(directory, "last_crash.txt")
    private val counter = File(directory, "start_crashes")
    private val startedAt = now()

    /** Crashes soon after start, without a stable run in between. */
    private val startCrashes: Int = try { counter.readText().trim().toInt() } catch (_: IOException) { 0 } catch (_: NumberFormatException) { 0 }

    val widgetsPaused: Boolean = startCrashes >= LIMIT

    val lastCrash: String? get() = try { report.readText() } catch (_: IOException) { null }

    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            record(error)
            previous?.uncaughtException(thread, error)
        }
    }

    fun record(error: Throwable) {
        try {
            report.writeText("Android ${Build.VERSION.SDK_INT}\n${Log.getStackTraceString(error)}".take(MAX_CHARS))
            if (now() - startedAt < STABLE_MS) counter.writeText((startCrashes + 1).toString())
        } catch (_: IOException) {
            // Nothing more can be done while crashing.
        }
    }

    /** Call once the launcher has run for [STABLE_MS]. Keeps widgets paused until the user turns them on. */
    fun onStable() {
        if (!widgetsPaused) counter.delete()
    }

    /** Takes effect the next time the launcher starts. */
    fun resumeWidgets() {
        counter.delete()
    }

    companion object {
        const val STABLE_MS = 30_000L
        const val LIMIT = 3
        private const val MAX_CHARS = 20_000

        fun create(context: Context) = CrashGuard(context.filesDir)
    }
}
