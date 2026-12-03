package com.nxd4s.app.pipeline

/** Builds a Mask from rows of '#' (foreground) and '.' (background). */
fun maskOf(vararg rows: String): Mask {
    val width = rows.first().length
    require(rows.all { it.length == width }) { "Rows must have equal length" }
    return Mask(width, rows.size, BooleanArray(width * rows.size) { rows[it / width][it % width] == '#' })
}

fun Mask.rows(): List<String> =
    (0 until height).map { y -> String(CharArray(width) { x -> if (data[y * width + x]) '#' else '.' }) }
