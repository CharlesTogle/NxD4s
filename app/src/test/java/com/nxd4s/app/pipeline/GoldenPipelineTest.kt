package com.nxd4s.app.pipeline

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Checks the Kotlin pipeline against reference/nxd4s_reference.py (numpy/scipy) on the
 * golden fixture that script writes, using the shipped weights. Regenerate the fixture and
 * the weights with the script if the method changes.
 */
class GoldenPipelineTest {

    private val expected = JSONObject(resource("/golden/expected.json").bufferedReader().readText())
    private val result = NxD4sPipeline.segment(readPnm(resource("/golden/input.ppm")).toRgb(), shippedWeights())
    private val step = expected.getInt("sample_step")

    private fun assertSamples(stage: String, plane: Plane) {
        val values = expected.getJSONArray(stage)
        for (i in 0 until values.length()) {
            assertEquals("$stage at pixel ${i * step}", values.getDouble(i), plane.data[i * step], 1e-9)
        }
    }

    @Test
    fun features_matchTheReference() {
        assertSamples("Y", result.gray)
        assertSamples("smoothY", result.smoothed)
        assertSamples("gradientMag", result.gradient)
        assertSamples("localContrast", result.contrast)
    }

    @Test
    fun probabilityMaps_matchTheReference() {
        assertSamples("probability", result.probability)
        assertSamples("regularized", result.regularized)
    }

    @Test
    fun masks_matchTheReference() {
        assertEquals(expected.getInt("thresholded_pixel_count"), result.thresholded.count())
        assertEquals(expected.getInt("ablation_mask_pixel_count"), result.ablationMask.count())
        assertEquals(expected.getInt("mask_pixel_count"), result.mask.count())
        val sampled = expected.getString("mask")
        val actual = sampled.indices.joinToString("") { if (result.mask.data[it * step]) "1" else "0" }
        assertEquals(sampled, actual)
    }

    @Test
    fun rDiff_matchesTheReference_beforeAndAfterRegularization() {
        assertEquals(expected.getDouble("r_diff_raw"), result.rDiffRaw, 1e-9)
        assertEquals(expected.getDouble("r_diff"), result.rDiff, 1e-9)
    }
}
