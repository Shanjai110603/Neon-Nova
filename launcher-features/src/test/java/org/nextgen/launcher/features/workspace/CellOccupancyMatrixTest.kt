package org.nextgen.launcher.features.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.nextgen.launcher.core.model.ItemPosition

class CellOccupancyMatrixTest {

    private lateinit var matrix: CellOccupancyMatrix

    @Before
    fun setUp() {
        // Standard 4 columns by 6 rows workspace page grid
        matrix = CellOccupancyMatrix(columns = 4, rows = 6)
    }

    @Test
    fun testEmptyMatrixAllVacant() {
        assertTrue("Cell (0,0) should be vacant initially", matrix.isRegionVacant(0, 0, 1, 1))
        assertTrue("Cell (3,5) should be vacant initially", matrix.isRegionVacant(3, 5, 1, 1))
        assertTrue("Full 4x2 region should be vacant initially", matrix.isRegionVacant(0, 0, 4, 2))
    }

    @Test
    fun testOutOfBoundsIsNeverVacant() {
        assertFalse("Negative coordinates must be invalid", matrix.isRegionVacant(-1, 0, 1, 1))
        assertFalse("Negative coordinates must be invalid", matrix.isRegionVacant(0, -1, 1, 1))
        assertFalse("Exceeding columns must be invalid", matrix.isRegionVacant(3, 0, 2, 1))
        assertFalse("Exceeding rows must be invalid", matrix.isRegionVacant(0, 5, 1, 2))
    }

    @Test
    fun testMarkAndClearSingleCell() {
        matrix.markCells(ItemPosition(pageIndex = 0, cellX = 1, cellY = 2, spanX = 1, spanY = 1), isOccupied = true)

        assertFalse("Marked cell (1,2) must be occupied", matrix.isRegionVacant(1, 2, 1, 1))
        assertTrue("Neighbor cell (0,2) must remain vacant", matrix.isRegionVacant(0, 2, 1, 1))
        assertTrue("Neighbor cell (1,1) must remain vacant", matrix.isRegionVacant(1, 1, 1, 1))

        matrix.clear()
        assertTrue("After clear, cell (1,2) must be vacant again", matrix.isRegionVacant(1, 2, 1, 1))
    }

    @Test
    fun testMultiSpanWidgetOccupancy() {
        // Place a 4x2 widget at top of page (0,0 to 3,1)
        matrix.markCells(ItemPosition(pageIndex = 0, cellX = 0, cellY = 0, spanX = 4, spanY = 2), isOccupied = true)

        assertFalse("Region (0,0, 4,2) must be occupied", matrix.isRegionVacant(0, 0, 4, 2))
        assertFalse("Cell (2,1) inside widget must be occupied", matrix.isRegionVacant(2, 1, 1, 1))
        assertTrue("Row below widget (0,2) must be vacant", matrix.isRegionVacant(0, 2, 4, 1))
    }

    @Test
    fun testFindFirstVacantCell() {
        // Place item at (0,0)
        matrix.markCells(ItemPosition(pageIndex = 0, cellX = 0, cellY = 0, spanX = 1, spanY = 1), isOccupied = true)

        val nextVacant = matrix.findFirstVacantCell(spanX = 1, spanY = 1)
        assertNotNull("Should find a vacant cell", nextVacant)
        assertEquals("First vacant should be (1,0)", Pair(1, 0), nextVacant)
    }

    @Test
    fun testFindFirstVacantCellWhenGridFull() {
        // Fill entire grid
        for (x in 0 until 4) {
            for (y in 0 until 6) {
                matrix.markCells(ItemPosition(pageIndex = 0, cellX = x, cellY = y, spanX = 1, spanY = 1), isOccupied = true)
            }
        }

        val nextVacant = matrix.findFirstVacantCell(spanX = 1, spanY = 1)
        assertNull("Grid is completely full, should return null", nextVacant)
    }
}
