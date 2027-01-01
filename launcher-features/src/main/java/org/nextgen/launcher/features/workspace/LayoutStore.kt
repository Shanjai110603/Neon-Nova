package org.nextgen.launcher.features.workspace

import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.FileNotFoundException
import org.json.JSONObject

/**
 * Persists layouts to a single JSON file. Each orientation has its own entry so that separate
 * portrait and landscape layouts can be added without changing the format.
 */
class LayoutStore(private val file: File) {

    enum class Orientation(val key: String) { PORTRAIT("portrait"), LANDSCAPE("landscape") }

    private val atomicFile = AtomicFile(file)

    /** Returns null when nothing usable is saved, in which case a default layout should be built. */
    @Synchronized
    fun load(orientation: Orientation = Orientation.PORTRAIT): LayoutState? = try {
        readRoot()?.getJSONObject("layouts")?.optJSONObject(orientation.key)?.let(LayoutState::fromJson)
    } catch (e: org.json.JSONException) {
        // Keep the unreadable file for recovery instead of silently overwriting it.
        Log.e("LayoutStore", "Saved layout is unreadable; starting from defaults", e)
        file.copyTo(File(file.path + ".corrupt"), overwrite = true)
        atomicFile.delete()
        null
    }

    @Synchronized
    fun save(state: LayoutState, orientation: Orientation = Orientation.PORTRAIT) {
        val layouts = try { readRoot()?.optJSONObject("layouts") } catch (_: org.json.JSONException) { null }
        val root = JSONObject()
            .put("version", VERSION)
            .put("layouts", (layouts ?: JSONObject()).put(orientation.key, state.toJson()))
        val out = atomicFile.startWrite()
        try {
            out.write(root.toString().toByteArray())
            atomicFile.finishWrite(out)
        } catch (e: java.io.IOException) {
            atomicFile.failWrite(out)
            throw e
        }
    }

    private fun readRoot(): JSONObject? = try {
        JSONObject(String(atomicFile.readFully()))
    } catch (_: FileNotFoundException) {
        null
    }

    private companion object {
        const val VERSION = 2
    }
}
