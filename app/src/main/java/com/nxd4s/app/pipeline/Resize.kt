package com.nxd4s.app.pipeline

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/** Resizing that matches MATLAB imresize's default: bicubic with antialiasing. */
object Resize {

    /** Bicubic resize; when shrinking, the kernel is widened so every source pixel contributes. */
    fun bicubic(plane: Plane, width: Int, height: Int): Plane {
        val horizontal = resizeAxis(plane, width, alongX = true)
        return resizeAxis(horizontal, height, alongX = false)
    }

    private fun resizeAxis(plane: Plane, size: Int, alongX: Boolean): Plane {
        val inSize = if (alongX) plane.width else plane.height
        if (inSize == size) return plane
        val scale = size.toDouble() / inSize
        val kernelScale = min(scale, 1.0)
        val support = 2.0 / kernelScale
        val out = if (alongX) Plane(size, plane.height) else Plane(plane.width, size)
        val lines = if (alongX) plane.height else plane.width
        for (o in 0 until size) {
            val center = (o + 0.5) / scale - 0.5
            // A tap outside the image takes the edge pixel's value, as imresize does.
            val first = floor(center - support).toInt()
            val last = ceil(center + support).toInt()
            val weights = DoubleArray(last - first + 1) { cubic(kernelScale * (center - (first + it))) }
            val total = weights.sum()
            for (line in 0 until lines) {
                var sum = 0.0
                for (k in weights.indices) {
                    val source = (first + k).coerceIn(0, inSize - 1)
                    sum += weights[k] * if (alongX) plane[source, line] else plane[line, source]
                }
                val value = sum / total
                if (alongX) out.data[line * size + o] = value else out.data[o * plane.width + line] = value
            }
        }
        return out
    }

    /** Keys cubic convolution kernel with a = -0.5, as MATLAB and Pillow use. */
    private fun cubic(x: Double): Double {
        val t = abs(x)
        return when {
            t <= 1 -> (1.5 * t - 2.5) * t * t + 1
            t < 2 -> ((-0.5 * t + 2.5) * t - 4) * t + 2
            else -> 0.0
        }
    }
}
