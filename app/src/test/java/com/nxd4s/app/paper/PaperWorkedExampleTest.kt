package com.nxd4s.app.paper

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Paper, "Worked Pixel-Count Computation" (eq. 2.32 onward): Image 2, clean condition,
 * NxD4S lambda = 0.5. The recorded pixel counts must give the reported metrics.
 */
class PaperWorkedExampleTest {

    private val counts = ConfusionCounts(tp = 2_859, tn = 44_306, fp = 18_086, fn = 285)

    @Test
    fun countsCoverTheWholeImage() {
        assertEquals(65_536L, counts.total) // N = 256 x 256
    }

    @Test
    fun reportedMetricsFollowFromTheCounts() {
        assertEquals(0.237370, counts.dice, 5e-7)
        assertEquals(0.134668, counts.iou, 5e-7)
        assertEquals(0.136500, counts.precision, 5e-7)
        assertEquals(0.909351, counts.recall, 5e-7)
        assertEquals(0.237370, counts.f1, 5e-7) // F1 equals Dice for binary masks
        assertEquals(0.719681, counts.accuracy, 5e-7)
    }
}
