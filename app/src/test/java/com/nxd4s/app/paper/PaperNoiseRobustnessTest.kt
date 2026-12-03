package com.nxd4s.app.paper

import com.nxd4s.app.pipeline.Plane
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.util.Random

/**
 * Paper's robustness findings (Table 4): synthetic noise at 5, 10 and 20% does not
 * uniformly reduce Dice; retention stays at or above 92.26% and only one condition falls
 * below the clean Dice.
 *
 * The paper's MATLAB code sets no random seed, so its exact noisy values cannot be
 * reproduced: per-condition Dice moves by about +-0.02 between seeds here. Each condition
 * is therefore averaged over [SEEDS] seeded runs (the paper's recommendation 2), and the
 * tests check the findings, not the individual table values.
 */
class PaperNoiseRobustnessTest {

    companion object {
        private const val SEEDS = 5
        private lateinit var samples: List<PaperDataset.Sample>
        private var cleanDice = 0.0
        private lateinit var noisyDice: Map<String, Double>

        private val conditions: Map<String, (Plane, Random) -> Plane> = mapOf(
            "Gaussian 5%" to { p, r -> ImageNoise.gaussian(p, 0.05, r) },
            "Gaussian 10%" to { p, r -> ImageNoise.gaussian(p, 0.10, r) },
            "Gaussian 20%" to { p, r -> ImageNoise.gaussian(p, 0.20, r) },
            "Salt & pepper 5%" to { p, r -> ImageNoise.saltAndPepper(p, 0.05, r) },
            "Salt & pepper 10%" to { p, r -> ImageNoise.saltAndPepper(p, 0.10, r) },
            "Salt & pepper 20%" to { p, r -> ImageNoise.saltAndPepper(p, 0.20, r) },
            "Speckle 5%" to { p, r -> ImageNoise.speckle(p, 0.05, r) },
            "Speckle 10%" to { p, r -> ImageNoise.speckle(p, 0.10, r) },
            "Speckle 20%" to { p, r -> ImageNoise.speckle(p, 0.20, r) },
        )

        @BeforeClass
        @JvmStatic
        fun runAllConditions() {
            samples = PaperDataset.loadOrSkip()
            cleanDice = PaperDataset.meanOver(samples) { it.dice }
            noisyDice = conditions.mapValues { (_, addNoise) ->
                (0 until SEEDS).map { seed ->
                    val random = Random(seed.toLong())
                    PaperDataset.meanOver(samples, { addNoise(it, random) }) { it.dice }
                }.average()
            }
        }
    }

    @Test
    fun retentionStaysAbove90PercentUnderEveryCondition() {
        for ((name, dice) in noisyDice) {
            val retention = Robustness.retentionPercent(cleanDice, dice)
            assertTrue("$name retention $retention%", retention >= 90.0)
        }
    }

    @Test
    fun atMostOneConditionFallsBelowTheCleanDice() {
        val below = noisyDice.filterValues { it < cleanDice }.keys
        assertTrue("below clean: $below", below.size <= 1)
    }

    @Test
    fun noisyDiceStaysInTheSameRangeAsThePaper() {
        // Paper Table 3, lambda = 0.5: noisy means 0.0819-0.1290. Allow +-0.03 for the
        // unseeded noise and the low-resolution images.
        for ((name, dice) in noisyDice) {
            assertTrue("$name Dice $dice", dice in 0.0519..0.1590)
        }
    }
}
