package com.nxd4s.app.paper

import com.nxd4s.app.pipeline.Mask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Ignore
import org.junit.Test

/**
 * The paper's leave-one-image-out evaluation, clean condition, on the app's pipeline.
 *
 * The method as the paper states it (Appendix B.7: fitglm on all pixels, threshold 0.50)
 * does not reproduce Table 3. About 3% of the pixels are lesion, so the fitted probabilities
 * rarely reach 0.50 and the masks miss every lesion: mean Dice 0.0000 against the paper's
 * 0.0888, accuracy 0.9607 against 0.7107. The Table 3 comparisons are ignored with those
 * numbers; the tests that run check that the app gives what the numpy reference gives.
 */
class PaperCleanResultsTest {

    companion object {
        private lateinit var samples: List<PaperDataset.Sample>
        private lateinit var expected: PaperDataset.Expected

        @BeforeClass
        @JvmStatic
        fun load() {
            samples = PaperDataset.evaluateOrSkip()
            expected = PaperDataset.expected()
        }
    }

    private fun mean(mask: (PaperDataset.Sample) -> Mask, metric: (ConfusionCounts) -> Double) =
        samples.map { metric(ConfusionCounts.of(mask(it), it.truth)) }.average()

    @Test
    fun referenceMasks_matchTheNumpyReference() {
        assertEquals(expected.truthPixels, samples.map { it.truth.count() })
    }

    @Test
    fun regularizedMasks_matchTheNumpyReference() {
        assertEquals(expected.maskPixels, samples.map { it.result.mask.count() })
    }

    @Test
    fun ablationMasks_matchTheNumpyReference() {
        assertEquals(expected.ablationMaskPixels, samples.map { it.result.ablationMask.count() })
    }

    @Test
    fun regularization_lowersRDiffOnEveryImage() {
        // Smoothing the probability map is what lambda = 0.5 means, so R_diff (eq. 2.8) must drop.
        samples.forEach { assertTrue(it.result.rDiff < it.result.rDiffRaw) }
    }

    @Ignore("Not reproduced by the stated method: Dice 0.0000 vs 0.0888, recall 0.0000 vs 0.5091, accuracy 0.9607 vs 0.7107")
    @Test
    fun regularizedMetricsMatchTable3() {
        assertEquals(0.0888, mean({ it.result.mask }) { it.dice }, 0.01)
        assertEquals(0.0494, mean({ it.result.mask }) { it.iou }, 0.01)
        assertEquals(0.0518, mean({ it.result.mask }) { it.precision }, 0.01)
        assertEquals(0.5091, mean({ it.result.mask }) { it.recall }, 0.01)
        assertEquals(0.7107, mean({ it.result.mask }) { it.accuracy }, 0.01)
    }

    @Ignore("Not reproduced by the stated method: Dice 0.0000 vs 0.0929, recall 0.0000 vs 0.5786, accuracy 0.9596 vs 0.7103")
    @Test
    fun ablationMetricsMatchTable3() {
        assertEquals(0.0929, mean({ it.result.ablationMask }) { it.dice }, 0.01)
        assertEquals(0.0515, mean({ it.result.ablationMask }) { it.iou }, 0.01)
        assertEquals(0.0549, mean({ it.result.ablationMask }) { it.precision }, 0.01)
        assertEquals(0.5786, mean({ it.result.ablationMask }) { it.recall }, 0.01)
        assertEquals(0.7103, mean({ it.result.ablationMask }) { it.accuracy }, 0.01)
    }
}
