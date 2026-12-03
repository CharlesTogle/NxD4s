package com.nxd4s.app.pipeline

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Checks the Kotlin pipeline against reference/nxd4s_reference.py (numpy/scipy) on the
 * golden fixture that script writes. Regenerate both with the script if the pipeline changes.
 */
class GoldenPipelineTest {

    private val expected = JSONObject(resource("/golden/expected.json").bufferedReader().readText())
    private val result = NxD4sPipeline.segment(readPgm(resource("/golden/input.pgm")))
    private val step = expected.getInt("sample_step")

    private fun assertSamples(stage: String, plane: Plane) {
        val values = expected.getJSONArray(stage)
        for (i in 0 until values.length()) {
            assertEquals("$stage at pixel ${i * step}", values.getDouble(i), plane.data[i * step], 1e-9)
        }
    }

    @Test
    fun intermediateStages_matchTheReference() {
        assertSamples("smoothed", result.smoothed)
        assertSamples("probability", result.probability)
        assertSamples("gradient", result.edges)
        assertSamples("regularized", result.regularized)
    }

    @Test
    fun masks_matchTheReference() {
        assertEquals(expected.getInt("thresholded_pixel_count"), result.thresholded.count())
        assertEquals(expected.getInt("mask_pixel_count"), result.mask.count())
        val sampled = expected.getString("mask")
        val actual = sampled.indices.joinToString("") { if (result.mask.data[it * step]) "1" else "0" }
        assertEquals(sampled, actual)
    }

    @Test
    fun rDiff_matchesTheReference() {
        assertEquals(expected.getDouble("r_diff"), result.rDiff, 1e-9)
    }
}
