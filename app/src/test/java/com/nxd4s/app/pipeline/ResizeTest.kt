package com.nxd4s.app.pipeline

import org.junit.Assert.assertEquals
import org.junit.Test

class ResizeTest {

    @Test
    fun centerSquare_cropsTheLongerSideEvenly() {
        val wide = Plane(6, 2, DoubleArray(12) { (it % 6).toDouble() })
        val square = Resize.centerSquare(wide)
        assertEquals(2, square.width)
        assertEquals(2, square.height)
        assertEquals(2.0, square[0, 0], 0.0)
        assertEquals(3.0, square[1, 1], 0.0)
    }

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
        Resize.bicubic(stripes, 16, 16).data.forEach { assertEquals(0.5, it, 0.05) }
    }

    @Test
    fun run_producesTheWorkingSizeFromAnyPhotoSize() {
        val photo = Plane(300, 200, DoubleArray(60000) { 0.5 })
        val result = NxD4sPipeline.run(photo)
        assertEquals(NxD4sPipeline.IMAGE_SIZE, result.mask.width)
        assertEquals(NxD4sPipeline.IMAGE_SIZE, result.mask.height)
    }
}
