package com.nxd4s.app.pipeline

import java.io.File
import java.io.InputStream

/**
 * Reads a binary 8-bit PGM (P5) image as a plane with values in [0, 1].
 * Unit tests use PGM because Android's unit-test classpath has no PNG/JPEG decoder.
 */
fun readPgm(input: InputStream): Plane {
    val bytes = input.use { it.readBytes() }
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
    require(token() == "P5") { "Only binary PGM (P5) is supported" }
    val width = token().toInt()
    val height = token().toInt()
    val maxValue = token().toInt()
    require(maxValue == 255) { "Only 8-bit PGM is supported" }
    position++ // single whitespace before the pixel data
    require(bytes.size - position >= width * height) { "PGM pixel data is truncated" }
    return Plane(width, height, DoubleArray(width * height) { (bytes[position + it].toInt() and 0xFF) / 255.0 })
}

fun readPgm(file: File): Plane = readPgm(file.inputStream())

fun resource(path: String): InputStream =
    object {}.javaClass.getResourceAsStream(path) ?: error("Missing test resource $path")
