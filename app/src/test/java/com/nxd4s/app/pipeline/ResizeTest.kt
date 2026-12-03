package com.nxd4s.app.pipeline

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class ResizeTest {

    @Test
    fun bicubic_keepsAFlatImageFlat_whenShrinkingAndGrowing() {
        val flat = Plane(40, 30, DoubleArray(1200) { 0.7 })
        Resize.bicubic(flat, 16, 16).data.forEach { assertEquals(0.7, it, 1e-12) }
        Resize.bicubic(flat, 64, 64).data.forEach { assertEquals(0.7, it, 1e-12) }
    }

    @Test
    fun bicubic_shrinkingAveragesFineStripes_insteadOfAliasing() {
        // One-pixel stripes of 0 and 1: a 4x shrink should land near the 0.5 average.
        val stripes = Plane(64, 64, DoubleArray(64 * 64) { (it % 64 % 2).toDouble() })
        // The outer columns are left out: imresize repeats the edge pixel there, which shifts them.
        val shrunk = Resize.bicubic(stripes, 16, 16)
        for (y in 0 until 16) for (x in 1 until 15) assertEquals(0.5, shrunk[x, y], 0.05)
    }

    @Test
    fun bicubic_matchesTheReference_whenStretchingANonSquareImage() {
        // Same pattern as resize_pattern() in reference/nxd4s_reference.py.
        val pattern = Plane(100, 60, DoubleArray(6000) { ((it % 100 * 7 + it / 100 * 13) % 32) / 31.0 })
        val expected = JSONObject(resource("/golden/expected.json").bufferedReader().readText())

        val shrunk = expected.getJSONArray("resize_shrink")
        val actualShrunk = Resize.bicubic(pattern, 16, 16)
        for (i in 0 until shrunk.length()) assertEquals(shrunk.getDouble(i), actualShrunk.data[i], 1e-12)

        val row = expected.getJSONArray("resize_enlarge_row_40")
        val enlarged = Resize.bicubic(pattern, 128, 96)
        for (x in 0 until row.length()) assertEquals(row.getDouble(x), enlarged[x, 40], 1e-12)
    }

    @Test
    fun run_stretchesAnyPhotoSizeToTheWorkingSize() {
        val channel = Plane(300, 200, DoubleArray(60000) { 0.5 })
        val result = NxD4sPipeline.run(RgbImage(channel, channel, channel), shippedWeights())
        assertEquals(NxD4sPipeline.IMAGE_SIZE, result.mask.width)
        assertEquals(NxD4sPipeline.IMAGE_SIZE, result.mask.height)
    }
}
