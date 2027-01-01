package org.nextgen.launcher.features.diagnostics

import android.os.Debug
import android.os.Process
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiagnosticLog(
    val timestamp: Long,
    val level: String,
    val tag: String,
    val message: String
)

/**
 * High-performance local diagnostics recorder tracking memory usage,
 * lifecycle durations, and error telemetry strictly on-device.
 */
class DiagnosticRecorder {

    private val ringBuffer = mutableListOf<DiagnosticLog>()
    private val maxLogs = 200
    private var startupDurationMs: Long = 0L

    fun setStartupDuration(ms: Long) {
        startupDurationMs = ms
        log("PERF", "Startup", "Launcher cold start completed in ${ms}ms")
    }

    fun log(level: String, tag: String, message: String) {
        val entry = DiagnosticLog(System.currentTimeMillis(), level, tag, message)
        synchronized(ringBuffer) {
            ringBuffer.add(entry)
            if (ringBuffer.size > maxLogs) {
                ringBuffer.removeAt(0)
            }
        }
    }

    fun getMemoryStats(): String {
        val runtime = Runtime.getRuntime()
        val usedMemMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        val maxMemMb = runtime.maxMemory() / (1024 * 1024)
        val pssMb = Debug.getPss() / 1024

        return "Memory: ${usedMemMb}MB used / ${maxMemMb}MB max (PSS: ${pssMb}MB)"
    }

    fun generateFullDiagnosticReport(): String = buildString {
        appendLine("=== NEXTGEN LAUNCHER DIAGNOSTIC REPORT ===")
        appendLine("Generated At: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
        appendLine("Process PID: ${Process.myPid()}")
        appendLine("Startup Duration: ${startupDurationMs}ms")
        appendLine(getMemoryStats())
        appendLine()
        appendLine("--- RECENT EVENT LOGS (${ringBuffer.size}) ---")
        synchronized(ringBuffer) {
            for (log in ringBuffer) {
                val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(log.timestamp))
                appendLine("[$time] [${log.level}] ${log.tag}: ${log.message}")
            }
        }
        appendLine("=== END OF REPORT ===")
    }
}
