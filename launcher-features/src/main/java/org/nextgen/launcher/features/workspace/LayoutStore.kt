package org.nextgen.launcher.features.workspace

import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.FileNotFoundException
import org.json.JSONObject

/** The separately arranged home screens. LIST keeps its favourites in [LayoutState.dock]. */
enum class LayoutKey(val id: String) { PORTRAIT("portrait"), LANDSCAPE("landscape"), LIST("list") }

/** Persists every layout to a single JSON file. */
class LayoutStore(private val file: File) {

    private val atomicFile = AtomicFile(file)

    /** Returns null when nothing usable is saved, in which case a default layout should be built. */
    @Synchronized
    fun load(key: LayoutKey = LayoutKey.PORTRAIT): LayoutState? = try {
        readRoot()?.getJSONObject("layouts")?.optJSONObject(key.id)?.let(LayoutState::fromJson)
    } catch (e: org.json.JSONException) {
        // Keep the unreadable file for recovery instead of silently overwriting it.
        Log.e("LayoutStore", "Saved layout is unreadable; starting from defaults", e)
        file.copyTo(File(file.path + ".corrupt"), overwrite = true)
        atomicFile.delete()
        null
    }

    @Synchronized
    fun save(state: LayoutState, key: LayoutKey = LayoutKey.PORTRAIT) {
        val layouts = try { readRoot()?.optJSONObject("layouts") } catch (_: org.json.JSONException) { null }
        write((layouts ?: JSONObject()).put(key.id, state.toJson()))
    }

    private fun write(layouts: JSONObject) {
        val root = JSONObject().put("version", VERSION).put("layouts", layouts)
        val out = atomicFile.startWrite()
        try {
            out.write(root.toString().toByteArray())
            atomicFile.finishWrite(out)
        } catch (e: java.io.IOException) {
            atomicFile.failWrite(out)
            throw e
        }
    }

    /** Replaces every saved layout, e.g. after restoring a backup. */
    @Synchronized
    fun replaceAll(layouts: Map<LayoutKey, LayoutState>) =
        write(JSONObject().also { for ((key, layout) in layouts) it.put(key.id, layout.toJson()) })

    private fun readRoot(): JSONObject? = try {
        JSONObject(String(atomicFile.readFully()))
    } catch (_: FileNotFoundException) {
        null
    }

    private companion object {
        const val VERSION = 2
    }
}
