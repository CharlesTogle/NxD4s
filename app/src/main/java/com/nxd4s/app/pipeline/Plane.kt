package com.nxd4s.app.pipeline

/** A single-channel image stored row by row: value at (x, y) is data[y * width + x]. */
class Plane(val width: Int, val height: Int, val data: DoubleArray = DoubleArray(width * height)) {
    init {
        require(width > 0 && height > 0) { "Plane must be at least 1x1" }
        require(data.size == width * height) { "Data size ${data.size} != $width x $height" }
    }

    operator fun get(x: Int, y: Int): Double = data[y * width + x]

    /** Value with coordinates clamped to the edge (MATLAB 'replicate' padding). */
    fun clamped(x: Int, y: Int): Double =
        data[y.coerceIn(0, height - 1) * width + x.coerceIn(0, width - 1)]

    inline fun map(transform: (Double) -> Double): Plane =
        Plane(width, height, DoubleArray(data.size) { transform(data[it]) })

    inline fun zip(other: Plane, combine: (Double, Double) -> Double): Plane {
        require(other.width == width && other.height == height) { "Plane sizes differ" }
        return Plane(width, height, DoubleArray(data.size) { combine(data[it], other.data[it]) })
    }
}

/** A binary image; true marks a foreground (lesion) pixel. */
class Mask(val width: Int, val height: Int, val data: BooleanArray = BooleanArray(width * height)) {
    init {
        require(data.size == width * height) { "Data size ${data.size} != $width x $height" }
    }

    fun count(): Int = data.count { it }
}

/** A colour image as three planes of the same size, values nominally in [0, 1]. */
class RgbImage(val r: Plane, val g: Plane, val b: Plane) {
    init {
        require(r.width == g.width && r.width == b.width && r.height == g.height && r.height == b.height) {
            "Channel sizes differ"
        }
    }

    val width: Int get() = r.width
    val height: Int get() = r.height
}
