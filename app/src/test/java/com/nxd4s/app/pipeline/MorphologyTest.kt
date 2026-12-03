package com.nxd4s.app.pipeline

import org.junit.Assert.assertEquals
import org.junit.Test

class MorphologyTest {

    private fun maskOf(vararg rows: String): Mask {
        val width = rows.first().length
        return Mask(width, rows.size, BooleanArray(width * rows.size) { rows[it / width][it % width] == '#' })
    }

    private fun Mask.rows(): List<String> =
        (0 until height).map { y -> String(CharArray(width) { x -> if (data[y * width + x]) '#' else '.' }) }

    @Test
    fun cleanUp_dropsRegionsTouchingTheBorder() {
        val mask = maskOf(
            "##......",
            "........",
            "...##...",
            "...##...",
            "........",
            ".......#",
        )
        assertEquals(
            listOf("........", "........", "...##...", "...##...", "........", "........"),
            Morphology.cleanUp(mask, 0.2).rows(),
        )
    }

    @Test
    fun cleanUp_dropsRegionsUnderTheFractionOfTheLargest_andKeepsDiagonalNeighboursTogether() {
        val mask = maskOf(
            "..........",
            ".####.....",
            ".####..#..",
            ".####...#.",  // diagonal pair: one region of 2, 2/12 of the largest
            "..........",
        )
        assertEquals(
            listOf("..........", ".####.....", ".####.....", ".####.....", ".........."),
            Morphology.cleanUp(mask, 0.2).rows(),
        )
        assertEquals(mask.rows(), Morphology.cleanUp(mask, 0.1).rows())
    }

    @Test
    fun cleanUp_fillsHoles() {
        val mask = maskOf(
            ".......",
            ".#####.",
            ".#...#.",
            ".#####.",
            ".......",
        )
        assertEquals(
            listOf(".......", ".#####.", ".#####.", ".#####.", "......."),
            Morphology.cleanUp(mask, 0.2).rows(),
        )
    }

    @Test
    fun cleanUp_returnsAnEmptyMask_whenEveryRegionTouchesTheBorder() {
        val mask = maskOf("###", "...", "..#")
        assertEquals(0, Morphology.cleanUp(mask, 0.2).count())
    }
}
