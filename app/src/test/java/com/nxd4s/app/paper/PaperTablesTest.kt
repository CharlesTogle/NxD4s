package com.nxd4s.app.paper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Findings that follow from the paper's own published tables. Table values are rounded to
 * 4 decimals, which bounds the tolerances: +-0.00015 Dice, +-0.15 percentage points.
 */
class PaperTablesTest {

    private val cleanDice = 0.0888
    private val conditions = listOf(
        "Gaussian 5%", "Gaussian 10%", "Gaussian 20%",
        "Salt & pepper 5%", "Salt & pepper 10%", "Salt & pepper 20%",
        "Speckle 5%", "Speckle 10%", "Speckle 20%",
    )

    // Table 3, mean Dice per noisy condition.
    private val regularizedDice = listOf(0.1235, 0.1258, 0.1169, 0.1005, 0.1134, 0.0819, 0.0999, 0.0911, 0.1290)
    private val ablationDice = listOf(0.1146, 0.1191, 0.1131, 0.0972, 0.1062, 0.0822, 0.0981, 0.0896, 0.1196)
    private val ablationCleanDice = 0.0929

    // Table 4: degradation, relative degradation (%), robustness retention (%).
    private val table4 = listOf(
        Triple(-0.0348, -39.17, 139.17), Triple(-0.0370, -41.67, 141.67), Triple(-0.0281, -31.68, 131.68),
        Triple(-0.0117, -13.19, 113.19), Triple(-0.0247, -27.80, 127.80), Triple(0.0069, 7.74, 92.26),
        Triple(-0.0112, -12.59, 112.59), Triple(-0.0024, -2.66, 102.66), Triple(-0.0402, -45.32, 145.32),
    )

    @Test
    fun table4_robustnessFollowsFromTable3() {
        for ((i, noisy) in regularizedDice.withIndex()) {
            val (degradation, relative, retention) = table4[i]
            val name = conditions[i]
            assertEquals(name, degradation, Robustness.degradation(cleanDice, noisy), 1.5e-4)
            assertEquals(name, relative, Robustness.relativeDegradationPercent(cleanDice, noisy), 0.15)
            assertEquals(name, retention, Robustness.retentionPercent(cleanDice, noisy), 0.15)
        }
    }

    @Test
    fun only20PercentSaltAndPepperFallsBelowTheCleanDice() {
        val belowClean = conditions.filterIndexed { i, _ -> regularizedDice[i] < cleanDice }
        assertEquals(listOf("Salt & pepper 20%"), belowClean)
        assertEquals(92.26, table4.minOf { it.third }, 0.0)
        assertEquals(145.32, table4.maxOf { it.third }, 0.0)
    }

    @Test
    fun regularizationHelpsInMostNoisyConditions_butNotOnCleanImages() {
        val better = conditions.filterIndexed { i, _ -> regularizedDice[i] > ablationDice[i] }
        assertEquals(conditions - "Salt & pepper 20%", better)
        assertTrue("ablation is higher on clean images", ablationCleanDice > cleanDice)
    }

    @Test
    fun largestImprovementIs0_0094At20PercentSpeckle() {
        val gains = regularizedDice.zip(ablationDice) { r, a -> r - a }
        val best = gains.indices.maxBy { gains[it] }
        assertEquals("Speckle 20%", conditions[best])
        assertEquals(0.0094, gains[best], 1e-9)
    }

    @Test
    fun fiveImagePairsCannotReachSignificance_smallestPossiblePIs0_0625() {
        // The paper's smallest p was 0.0625: with 5 paired images that is the floor of the
        // exact two-sided Wilcoxon test (all 5 differences in one direction: 2 / 2^5).
        assertEquals(0.0625, WilcoxonSignedRank.twoSidedP(listOf(0.01, 0.02, 0.03, 0.04, 0.05)), 1e-12)
        assertEquals(0.0625, WilcoxonSignedRank.twoSidedP(listOf(-0.01, -0.02, -0.03, -0.04, -0.05)), 1e-12)
        assertTrue(WilcoxonSignedRank.twoSidedP(listOf(0.01, -0.02, 0.03, 0.04, 0.05)) > 0.05)
    }
}
