package com.nxd4s.app.paper

import com.nxd4s.app.pipeline.Plane
import java.util.Random
import kotlin.math.sqrt

/** MATLAB imnoise equivalents for the paper's noise conditions, seeded for repeatability. */
object ImageNoise {

    /** imnoise(I, 'gaussian', 0, level^2): add zero-mean noise with standard deviation [level]. */
    fun gaussian(image: Plane, level: Double, random: Random): Plane =
        image.map { it + level * random.nextGaussian() }.clamp()

    /** imnoise(I, 'salt & pepper', density): half the affected pixels go black, half white. */
    fun saltAndPepper(image: Plane, density: Double, random: Random): Plane = image.map {
        val draw = random.nextDouble()
        when {
            draw < density / 2 -> 0.0
            draw < density -> 1.0
            else -> it
        }
    }

    /** imnoise(I, 'speckle', variance): multiplicative uniform noise, J = I + sqrt(12v) * I * (u - 0.5). */
    fun speckle(image: Plane, variance: Double, random: Random): Plane =
        image.map { it + sqrt(12 * variance) * it * (random.nextDouble() - 0.5) }.clamp()

    private fun Plane.clamp() = map { it.coerceIn(0.0, 1.0) }
}
