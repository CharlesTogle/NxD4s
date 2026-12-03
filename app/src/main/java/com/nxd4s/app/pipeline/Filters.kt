package com.nxd4s.app.pipeline

import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.hypot

/** Image filters matching the MATLAB functions used in the NxD4S paper. */
object Filters {

    /** imgaussfilt: separable Gaussian, kernel size 2*ceil(2*sigma)+1, replicate padding. */
    fun gaussianBlur(plane: Plane, sigma: Double): Plane {
        val radius = ceil(2 * sigma).toInt()
        val kernel = DoubleArray(2 * radius + 1) { i ->
            val offset = (i - radius).toDouble()
            exp(-(offset * offset) / (2 * sigma * sigma))
        }
        val total = kernel.sum()
        for (i in kernel.indices) kernel[i] /= total

        val w = plane.width
        val h = plane.height
        val horizontal = Plane(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            var sum = 0.0
            for (i in kernel.indices) sum += kernel[i] * plane.clamped(x + i - radius, y)
            horizontal.data[y * w + x] = sum
        }
        val result = Plane(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            var sum = 0.0
            for (i in kernel.indices) sum += kernel[i] * horizontal.clamped(x, y + i - radius)
            result.data[y * w + x] = sum
        }
        return result
    }

    /** mat2gray: rescale to [0, 1]. A flat plane becomes all zeros. */
    fun normalize(plane: Plane): Plane {
        val low = plane.data.min()
        val high = plane.data.max()
        if (high == low) return Plane(plane.width, plane.height)
        val range = high - low
        return plane.map { (it - low) / range }
    }

    /** imgradientxy(plane, 'sobel'): horizontal and vertical Sobel responses, replicate padding. */
    fun sobel(plane: Plane): Pair<Plane, Plane> {
        val w = plane.width
        val h = plane.height
        val gx = Plane(w, h)
        val gy = Plane(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val topLeft = plane.clamped(x - 1, y - 1)
            val top = plane.clamped(x, y - 1)
            val topRight = plane.clamped(x + 1, y - 1)
            val left = plane.clamped(x - 1, y)
            val right = plane.clamped(x + 1, y)
            val bottomLeft = plane.clamped(x - 1, y + 1)
            val bottom = plane.clamped(x, y + 1)
            val bottomRight = plane.clamped(x + 1, y + 1)
            gx.data[y * w + x] = (topRight + 2 * right + bottomRight) - (topLeft + 2 * left + bottomLeft)
            gy.data[y * w + x] = (bottomLeft + 2 * bottom + bottomRight) - (topLeft + 2 * top + topRight)
        }
        return gx to gy
    }

    /**
     * hypot of MATLAB gradient(plane): central differences, one-sided at the borders.
     * This is the gradient-magnitude feature of the logistic predictor.
     */
    fun centralGradientMagnitude(plane: Plane): Plane {
        val w = plane.width
        val h = plane.height
        return Plane(w, h, DoubleArray(w * h) {
            val x = it % w
            val y = it / w
            val dx = difference(plane.clamped(x - 1, y), plane.clamped(x + 1, y), x, w)
            val dy = difference(plane.clamped(x, y - 1), plane.clamped(x, y + 1), y, h)
            hypot(dx, dy)
        })
    }

    /** (after - before) / 2 inside the image; at a border the clamped neighbour makes it one-sided. */
    private fun difference(before: Double, after: Double, position: Int, size: Int): Double =
        if (position == 0 || position == size - 1) after - before else (after - before) / 2

    /** Mean of gx^2 + gy^2 over the Sobel responses: the paper's R_diff. */
    fun sobelEnergy(plane: Plane): Double {
        val (gx, gy) = sobel(plane)
        var sum = 0.0
        for (i in gx.data.indices) sum += gx.data[i] * gx.data[i] + gy.data[i] * gy.data[i]
        return sum / gx.data.size
    }
}
