package org.nextgen.launcher

import android.database.sqlite.SQLiteDatabase
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.backup.NovaImport
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Uses files made here after public descriptions of the format, not a backup from a real phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestLauncherApplication::class)
class NovaImportTest {
    private val folder = RuntimeEnvironment.getApplication().cacheDir
    private val temp = File(folder, "import.db")

    private fun app(name: String) =
        "#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;component=com.$name/com.$name.Main;end"

    private fun zip(vararg files: Pair<String, ByteArray>) = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip ->
            for ((name, bytes) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
            }
        }
    }.toByteArray()

    private fun database(rows: List<List<Any?>>): ByteArray {
        val file = File(folder, "source.db").also { SQLiteDatabase.deleteDatabase(it) }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE favorites (_id INTEGER, itemType INTEGER, container INTEGER, screen INTEGER, cellX REAL, cellY REAL, " +
                    "spanX REAL, spanY REAL, title TEXT, intent TEXT)"
            )
            for (row in rows) db.execSQL("INSERT INTO favorites VALUES (?,?,?,?,?,?,?,?,?,?)", row.toTypedArray())
        }
        return file.readBytes()
    }

    private fun read(bytes: ByteArray) = NovaImport.read(bytes.inputStream(), temp)

    @Test
    fun readsPagesFoldersAndDock() {
        val db = database(
            listOf(
                listOf(1, 0, -100, 3, 0, 0, 1, 1, "Maps", app("maps")),
                listOf(2, 0, -100, 7, 4, 5, 1, 1, "Notes", app("notes")),
                listOf(3, 2, -100, 3, 1, 0, 1, 1, "Fun", null),
                listOf(4, 0, 3, 0, 1, 0, 1, 1, "Music", app("music")),
                listOf(5, 0, 3, 0, 0, 0, 1, 1, "Chess", app("chess")),
                listOf(6, 4, -100, 3, 0, 2, 4, 2, "Clock", null),
                listOf(7, 0, -101, 1, 1, 0, 1, 1, "Camera", app("camera")),
                listOf(8, 0, -101, 0, 0, 0, 1, 1, "Phone", app("phone")),
                listOf(9, 1, -100, 3, 3, 0, 1, 1, "A chat", "#Intent;action=x;component=com.chat/com.chat.Open;end"),
                listOf(10, 0, -100, 3, 0.5, 0, 1, 1, "Half a cell on", app("browser")),
                listOf(11, 0, -200, 0, 0, 0, 1, 1, "In a drawer group", app("weather"))
            )
        )
        val result = read(zip("nova.xml" to "<map/>".toByteArray(), "../../nova.db" to db))!!
        val layout = result.layout
        assertEquals(listOf("com.phone", "com.camera"), layout.dock.map { (it as WorkspaceItem.AppIcon).packageName })
        assertEquals(2, layout.pageCount)
        val notes = layout.items.first { (it as? WorkspaceItem.AppIcon)?.packageName == "com.notes" }.position
        assertEquals(listOf(1, 4, 5), listOf(notes.pageIndex, notes.cellX, notes.cellY))
        val folder = layout.items.filterIsInstance<WorkspaceItem.Folder>().single()
        assertEquals("Fun", folder.title)
        assertEquals(listOf("com.chess", "com.music"), folder.items.map { it.packageName })
        assertEquals("Icons sharing a cell are all kept", 4, layout.items.size)
        for (a in layout.items) for (b in layout.items) if (a !== b) assertFalse(a.position.overlaps(b.position))
        assertEquals(1, result.skippedWidgets)
        assertEquals(1, result.skippedOther)
        assertEquals(listOf(5, 6), listOf(result.columns, result.rows))
        assertFalse("Nothing is left behind", temp.exists())
    }

    @Test
    fun otherFilesAreRefused() {
        assertNull(read("hello".toByteArray()))
        assertNull(read(zip("readme.txt" to "hi".toByteArray())))
        assertNull(read(zip("nova.db" to ByteArray(5000) { it.toByte() })))
        assertNull(read(zip("nova.db" to database(emptyList()))))
        assertFalse(temp.exists())
    }
}
