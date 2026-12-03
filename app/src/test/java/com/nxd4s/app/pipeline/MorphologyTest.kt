package com.nxd4s.app.pipeline

import org.junit.Assert.assertEquals
import org.junit.Test

class MorphologyTest {

    @Test
    fun removeSmallRegions_dropsRegionsBelowTheMinimum_andKeepsDiagonalNeighboursTogether() {
        val mask = maskOf(
            "##.....",
            "..#....",  // diagonal link: 8-connected to the pair above, region of 3
            ".......",
            "....#..",  // isolated single pixel
        )
        val result = Morphology.removeSmallRegions(mask, minPixels = 3)
        assertEquals(listOf("##.....", "..#....", ".......", "......."), result.rows())
    }

    @Test
    fun fillHoles_fillsEnclosedBackground_butNotBackgroundTouchingTheBorder() {
        val mask = maskOf(
            ".#####.",
            ".#...#.",
            ".#####.",
            "...#...",
            "..#.#..",  // centre pixel is closed off on all 4 sides, so it is a hole
            "...#...",
        )
        val result = Morphology.fillHoles(mask)
        assertEquals(
            listOf(".#####.", ".#####.", ".#####.", "...#...", "..###..", "...#..."),
            result.rows(),
        )
    }

    @Test
    fun fillHoles_leavesOpenShapesAlone() {
        val mask = maskOf(
            "#####",
            "#...#",
            "#...#",
            "##.##",
        )
        assertEquals(mask.rows(), Morphology.fillHoles(mask).rows())
    }
}
