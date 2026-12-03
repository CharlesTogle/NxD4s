package com.nxd4s.app.pipeline

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class FiltersTest {

    private fun planeOf(width: Int, vararg values: Double) = Plane(width, values.size / width, values)

    @Test
    fun gaussianBlur_keepsAFlatImageFlat() {
        val flat = Plane(9, 7, DoubleArray(63) { 0.4 })
        Filters.gaussianBlur(flat, 1.2).data.forEach { assertEquals(0.4, it, 1e-12) }
    }

    @Test
    fun gaussianBlur_preservesTotalOfACentredImpulse_andSpreadsItSymmetrically() {
        val impulse = Plane(15, 15).also { it.data[7 * 15 + 7] = 1.0 }
        val blurred = Filters.gaussianBlur(impulse, 1.2)
        assertEquals(1.0, blurred.data.sum(), 1e-12)
        assertEquals(blurred[6, 7], blurred[8, 7], 1e-15)
        assertEquals(blurred[7, 6], blurred[7, 8], 1e-15)
    }

    @Test
    fun normalize_rescalesToUnitRange_andTurnsAFlatPlaneToZeros() {
        assertArrayEquals(doubleArrayOf(0.0, 0.5, 1.0), Filters.normalize(planeOf(3, 2.0, 3.0, 4.0)).data, 1e-12)
        assertArrayEquals(doubleArrayOf(0.0, 0.0), Filters.normalize(planeOf(2, 5.0, 5.0)).data, 0.0)
    }

    @Test
    fun sobel_respondsToAVerticalEdgeOnlyInX() {
        // Columns 0..1 are dark, 2..3 bright: a vertical edge between x = 1 and x = 2.
        val edge = Plane(4, 3, DoubleArray(12) { if (it % 4 >= 2) 1.0 else 0.0 })
        val (gx, gy) = Filters.sobel(edge)
        assertEquals(4.0, gx[1, 1], 1e-12)
        assertEquals(4.0, gx[2, 1], 1e-12)
        assertEquals(0.0, gx[0, 1], 1e-12)
        gy.data.forEach { assertEquals(0.0, it, 1e-12) }
    }

    @Test
    fun centralGradientMagnitude_halvesInteriorDifferences_andIsOneSidedAtBorders() {
        // Each row is 0, 1, 4, 9: MATLAB gradient gives 1, 2, 4, 5 along x and 0 along y.
        val ramp = Plane(4, 3, DoubleArray(12) { (it % 4 * (it % 4)).toDouble() })
        val gradient = Filters.centralGradientMagnitude(ramp)
        for (y in 0 until 3) {
            assertArrayEquals(doubleArrayOf(1.0, 2.0, 4.0, 5.0), DoubleArray(4) { gradient[it, y] }, 1e-12)
        }
    }
}
