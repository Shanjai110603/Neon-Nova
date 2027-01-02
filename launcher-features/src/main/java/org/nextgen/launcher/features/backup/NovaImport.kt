package org.nextgen.launcher.features.backup

import android.content.Intent
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URISyntaxException
import java.util.UUID
import java.util.zip.ZipInputStream
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.workspace.LayoutState
import org.nextgen.launcher.features.workspace.WorkspaceLayoutManager

/** What could be read from another launcher's backup. */
data class ImportedLayout(
    val layout: LayoutState,
    val columns: Int,
    val rows: Int,
    val skippedWidgets: Int,
    val skippedOther: Int
)

/**
 * Reads the home screen from a Nova Launcher backup: a zip file holding a database in the format that
 * Android's own launcher uses. Widgets cannot be moved between launchers, and drawer groups are left out.
 */
object NovaImport {
    private const val MAX_DATABASE_BYTES = 50L * 1024 * 1024
    private const val MAX_DOCK = 9
    private const val DESKTOP = -100
    private const val HOTSEAT = -101
    private const val TYPE_APP = 0
    private const val TYPE_SHORTCUT = 1
    private const val TYPE_FOLDER = 2
    private val WIDGET_TYPES = 4..5

    private class Row(
        val id: Int, val type: Int, val container: Int, val screen: Int,
        val x: Int, val y: Int, val spanX: Int, val spanY: Int, val rank: Int, val title: String, val intent: String
    )

    /** Returns null when [input] holds no readable layout. [temp] is overwritten and deleted. Slow; call off the main thread. */
    @Throws(IOException::class)
    fun read(input: InputStream, temp: File): ImportedLayout? {
        return try {
            if (!extractDatabase(input, temp)) return null
            SQLiteDatabase.openDatabase(temp.path, null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
                .use { db -> db.rawQuery("SELECT * FROM favorites", null).use(::rows) }
                .let(::build)
        } catch (_: SQLiteException) {
            null
        } catch (_: IllegalArgumentException) {
            null // a column we need is missing, or the zip has unreadable names
        } finally {
            SQLiteDatabase.deleteDatabase(temp)
        }
    }

    /** Only the one database is written, always to [target], whatever path the zip gives it. */
    private fun extractDatabase(input: InputStream, target: File): Boolean = ZipInputStream(input).use { zip ->
        generateSequence { zip.nextEntry }.any { entry ->
            if (entry.isDirectory || !entry.name.endsWith(".db")) return@any false
            target.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = zip.read(buffer)
                    if (n < 0) break
                    total += n
                    if (total > MAX_DATABASE_BYTES) throw IOException("Database is too large")
                    out.write(buffer, 0, n)
                }
            }
            true
        }
    }

    private fun rows(c: Cursor): List<Row> {
        fun int(name: String, missing: Int? = null): Int {
            val column = if (missing == null) c.getColumnIndexOrThrow(name) else c.getColumnIndex(name)
            // Positions can be fractions, because Nova can place icons between cells.
            return if (column < 0 || c.isNull(column)) missing ?: 0 else c.getDouble(column).toInt()
        }
        fun text(name: String) = c.getColumnIndexOrThrow(name).let { if (c.isNull(it)) "" else c.getString(it) }
        return buildList {
            while (c.moveToNext()) add(
                Row(
                    int("_id"), int("itemType"), int("container"), int("screen", 0), int("cellX"), int("cellY"),
                    int("spanX", 1).coerceAtLeast(1), int("spanY", 1).coerceAtLeast(1), int("rank", 0), text("title"), text("intent")
                )
            )
        }
    }

    private fun build(rows: List<Row>): ImportedLayout? {
        var widgets = 0
        var other = 0
        val children = rows.filter { it.container > 0 }.groupBy { it.container }

        fun item(row: Row, position: ItemPosition): WorkspaceItem? {
            val result = when (row.type) {
                TYPE_APP, TYPE_SHORTCUT -> icon(row, position)
                TYPE_FOLDER -> {
                    val inside = children[row.id].orEmpty().sortedWith(compareBy({ it.screen }, { it.rank }, { it.y }, { it.x }))
                    val apps = inside.mapNotNull { icon(it, ItemPosition(0, 0, 0)) }
                    other += inside.size - apps.size
                    when (apps.size) {
                        0 -> return null
                        1 -> apps.single().at(position)
                        else -> WorkspaceItem.Folder("folder_${UUID.randomUUID()}", position, row.title.ifEmpty { "Folder" }, apps)
                    }
                }
                else -> null
            }
            if (result == null) if (row.type in WIDGET_TYPES) widgets++ else other++
            return result
        }

        val desktop = rows.filter { it.container == DESKTOP && it.x >= 0 && it.y >= 0 }
        val pages = desktop.map { it.screen }.distinct().sorted()
        val columns = desktop.maxOfOrNull { it.x + it.spanX } ?: 0
        val lines = desktop.maxOfOrNull { it.y + it.spanY } ?: 0
        val dock = rows.filter { it.container == HOTSEAT }.sortedWith(compareBy({ it.screen }, { it.x }, { it.y }))
            .mapNotNull { item(it, ItemPosition(0, 0, 0)) }

        val placed = mutableListOf<WorkspaceItem>()
        val homeless = dock.drop(MAX_DOCK).toMutableList()
        for (row in desktop) {
            val wanted = item(row, ItemPosition(pages.indexOf(row.screen), row.x, row.y)) ?: continue
            // Two icons half a cell apart round to the same cell.
            if (placed.any { it.position.overlaps(wanted.position) }) homeless += wanted else placed += wanted
        }
        if (placed.isEmpty() && dock.isEmpty()) return null
        val manager = WorkspaceLayoutManager()
        manager.restore(LayoutState(placed, pageCount = pages.size.coerceAtLeast(1)))
        for (rest in homeless) manager.addToFirstVacant(rest, rest.position.pageIndex, columns.coerceAtLeast(4), lines.coerceAtLeast(4))
        for (kept in dock.take(MAX_DOCK)) manager.addToDock(kept, MAX_DOCK)
        return ImportedLayout(manager.state.value, columns, lines, widgets, other)
    }

    private fun icon(row: Row, position: ItemPosition): WorkspaceItem.AppIcon? {
        if (row.type != TYPE_APP && row.type != TYPE_SHORTCUT) return null
        val intent = try {
            Intent.parseUri(row.intent, 0)
        } catch (_: URISyntaxException) {
            return null
        }
        val target = intent.component ?: return null
        // A shortcut to something inside an app cannot be told apart from it later, so only plain app starts count.
        if (row.type == TYPE_SHORTCUT && !intent.hasCategory(Intent.CATEGORY_LAUNCHER)) return null
        return WorkspaceItem.AppIcon(
            UUID.randomUUID().toString(), position, target.packageName, target.className, row.title.ifEmpty { target.packageName }
        )
    }
}
