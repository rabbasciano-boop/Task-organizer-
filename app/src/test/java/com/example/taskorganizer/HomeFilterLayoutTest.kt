package com.example.taskorganizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFilterLayoutTest {
    private val labelsWithInsets = listOf(59, 70, 72, 94)

    @Test fun wideScreensKeepOriginalSpacing() {
        val spec = homeFilterLayout(640, labelsWithInsets, 4, 8, 9)
        assertEquals(4, spec.columns)
        assertEquals(8, spec.gap)
        assertEquals(labelsWithInsets.map { it + 18 }, spec.widths)
    }

    @Test fun compactRowPreservesWidthsAndFitsLastFilter() {
        val spec = homeFilterLayout(371, labelsWithInsets, 4, 8, 9)
        assertEquals(4, spec.columns)
        assertEquals(371, spec.widths.sum() + spec.gap * 3)
        assertTrue(spec.widths.zip(labelsWithInsets).all { (actual, required) -> actual >= required })
    }

    @Test fun minimumSingleRowWidthAndOnePixelLess() {
        val limit = labelsWithInsets.sum() + 3 * 4
        val row = homeFilterLayout(limit, labelsWithInsets, 4, 8, 9)
        assertEquals(4, row.columns)
        assertEquals(4, row.gap)
        assertEquals(labelsWithInsets, row.widths)
        assertEquals(2, homeFilterLayout(limit - 1, labelsWithInsets, 4, 8, 9).columns)
    }

    @Test fun largerLabelsAndOddPixelWidthsNeverLeaveOneStrandedFilter() {
        for (scale in 1..3) {
            val widths = labelsWithInsets.map { it * scale }
            for (available in 240..1400) {
                val spec = homeFilterLayout(available, widths, 4, 8, 9)
                assertTrue(spec.columns == 2 || spec.columns == 4)
                val rows = spec.widths.chunked(spec.columns)
                assertTrue(rows.all { it.sum() + spec.gap * (it.size - 1) <= available })
                if (spec.columns == 2) {
                    assertEquals(rows[0], rows[1])
                    assertEquals(available, rows[0].sum() + spec.gap)
                } else {
                    assertTrue(spec.widths.zip(widths).all { (actual, required) -> actual >= required })
                }
            }
        }
    }
}
