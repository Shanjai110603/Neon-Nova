package org.nextgen.launcher.features.workspace

import org.nextgen.launcher.core.model.ItemPosition

/**
 * High-performance 2D occupancy matrix managing grid cell collisions,
 * multi-span widget placements, and nearest-empty-cell discovery.
 */
class CellOccupancyMatrix(
    val columns: Int,
    val rows: Int
) {
    // Array where true = occupied, false = free
    private val occupied = Array(columns) { BooleanArray(rows) }

    fun clear() {
        for (x in 0 until columns) {
            for (y in 0 until rows) {
                occupied[x][y] = false
            }
        }
    }

    fun markCells(pos: ItemPosition, isOccupied: Boolean = true) {
        for (x in pos.cellX until (pos.cellX + pos.spanX).coerceAtMost(columns)) {
            for (y in pos.cellY until (pos.cellY + pos.spanY).coerceAtMost(rows)) {
                if (x in 0 until columns && y in 0 until rows) {
                    occupied[x][y] = isOccupied
                }
            }
        }
    }

    fun isRegionVacant(cellX: Int, cellY: Int, spanX: Int, spanY: Int): Boolean {
        if (cellX < 0 || cellY < 0 || cellX + spanX > columns || cellY + spanY > rows) {
            return false
        }
        for (x in cellX until cellX + spanX) {
            for (y in cellY until cellY + spanY) {
                if (occupied[x][y]) return false
            }
        }
        return true
    }

    /**
     * Finds the nearest empty cell starting from top-left (0,0).
     */
    fun findFirstVacantCell(spanX: Int = 1, spanY: Int = 1): Pair<Int, Int>? {
        for (y in 0..rows - spanY) {
            for (x in 0..columns - spanX) {
                if (isRegionVacant(x, y, spanX, spanY)) {
                    return Pair(x, y)
                }
            }
        }
        return null
    }
}
