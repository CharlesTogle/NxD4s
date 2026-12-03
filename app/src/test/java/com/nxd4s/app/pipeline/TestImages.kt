package com.nxd4s.app.pipeline

import java.io.File
import java.io.InputStream

/**
 * A binary 8-bit PGM (P5, one channel) or PPM (P6, three channels) image.
 * Unit tests use these because Android's unit-test classpath has no PNG/JPEG decoder.
 */
class PnmImage(private val bytes: ByteArray) {
    val width: Int
    val height: Int
    val channels: Int
    private val dataStart: Int

    init {
        var position = 0
        fun token(): String {
            while (true) {
                while (bytes[position].toInt().toChar().isWhitespace()) position++
                if (bytes[position] == '#'.code.toByte()) {
                    while (bytes[position] != '\n'.code.toByte()) position++
                } else {
                    break
                }
            }
            val start = position
            while (!bytes[position].toInt().toChar().isWhitespace()) position++
            return String(bytes, start, position - start)
        }
        channels = when (token()) {
            "P5" -> 1
            "P6" -> 3
            else -> throw IllegalArgumentException("Only binary PGM (P5) and PPM (P6) are supported")
        }
        width = token().toInt()
        height = token().toInt()
        require(token().toInt() == 255) { "Only 8-bit images are supported" }
        dataStart = position + 1 // single whitespace before the pixel data
        require(bytes.size - dataStart >= width * height * channels) { "Pixel data is truncated" }
    }

    /** One channel as a plane with values in [0, 1]; a large photo is read one channel at a time. */
    fun channel(index: Int): Plane {
        require(index in 0 until channels) { "No channel $index" }
        return Plane(width, height, DoubleArray(width * height) {
            (bytes[dataStart + it * channels + index].toInt() and 0xFF) / 255.0
        })
    }

    /** The image as RGB after [transform] on each channel (a PGM is used for all three). */
    fun toRgb(transform: (Plane) -> Plane = { it }): RgbImage {
        fun plane(index: Int) = transform(channel(if (channels == 1) 0 else index))
        return RgbImage(plane(0), plane(1), plane(2))
    }
}

fun readPnm(input: InputStream): PnmImage = PnmImage(input.use { it.readBytes() })

fun readPnm(file: File): PnmImage = readPnm(file.inputStream())

fun resource(path: String): InputStream =
    object {}.javaClass.getResourceAsStream(path) ?: error("Missing test resource $path")

/** The weights the app ships, read from the module's assets. */
fun shippedWeights(): LogisticWeights = LogisticWeights.parse(File("src/main/assets/nxd4s_weights.json").readText())
