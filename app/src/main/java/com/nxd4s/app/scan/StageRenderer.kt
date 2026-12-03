package com.nxd4s.app.scan

import android.graphics.Bitmap
import android.graphics.Color
import com.nxd4s.app.pipeline.Filters
import com.nxd4s.app.pipeline.Mask
import com.nxd4s.app.pipeline.Plane
import com.nxd4s.app.pipeline.RgbImage
import kotlin.math.roundToInt

/** Turns pipeline planes and masks into bitmaps for display and saving. */
object StageRenderer {
    private const val LESION_COLOR = 0xFFE53935.toInt()
    private const val FILL_ALPHA = 0.45f

    /** Colour image; values outside [0, 1], which bicubic resizing can produce, are clipped. */
    fun rgb(image: RgbImage): Bitmap = bitmap(image.width, image.height) { i ->
        fun level(plane: Plane) = (plane.data[i].coerceIn(0.0, 1.0) * 255).roundToInt()
        Color.rgb(level(image.r), level(image.g), level(image.b))
    }

    /** Grayscale image; [stretch] rescales to the full range so faint stages stay visible. */
    fun gray(plane: Plane, stretch: Boolean = false): Bitmap {
        val source = if (stretch) Filters.normalize(plane) else plane
        return bitmap(plane.width, plane.height) { i ->
            val level = (source.data[i].coerceIn(0.0, 1.0) * 255).toInt()
            Color.rgb(level, level, level)
        }
    }

    /** Probability as a heat map: blue (unlikely) through cyan and yellow to red (likely). */
    fun heatMap(plane: Plane): Bitmap = bitmap(plane.width, plane.height) { i -> heatColor(plane.data[i]) }

    fun mask(mask: Mask): Bitmap =
        bitmap(mask.width, mask.height) { i -> if (mask.data[i]) Color.WHITE else Color.BLACK }

    /** The photo with the lesion tinted and its boundary drawn solid. */
    fun overlay(photo: Bitmap, mask: Mask): Bitmap {
        val w = mask.width
        val pixels = IntArray(w * mask.height)
        photo.getPixels(pixels, 0, w, 0, 0, w, mask.height)
        for (i in pixels.indices) {
            if (!mask.data[i]) continue
            val x = i % w
            val y = i / w
            val onEdge = x == 0 || y == 0 || x == w - 1 || y == mask.height - 1 ||
                !mask.data[i - 1] || !mask.data[i + 1] || !mask.data[i - w] || !mask.data[i + w]
            pixels[i] = if (onEdge) LESION_COLOR else blend(pixels[i], LESION_COLOR, FILL_ALPHA)
        }
        return Bitmap.createBitmap(pixels, w, mask.height, Bitmap.Config.ARGB_8888)
    }

    private inline fun bitmap(width: Int, height: Int, color: (Int) -> Int): Bitmap =
        Bitmap.createBitmap(IntArray(width * height) { color(it) }, width, height, Bitmap.Config.ARGB_8888)

    private val heatStops = intArrayOf(
        Color.rgb(0, 0, 131), Color.rgb(0, 128, 255), Color.rgb(0, 255, 255),
        Color.rgb(255, 255, 0), Color.rgb(255, 64, 0), Color.rgb(128, 0, 0),
    )

    private fun heatColor(value: Double): Int {
        val position = value.coerceIn(0.0, 1.0) * (heatStops.size - 1)
        val index = position.toInt().coerceAtMost(heatStops.size - 2)
        return blend(heatStops[index], heatStops[index + 1], (position - index).toFloat())
    }

    private fun blend(from: Int, to: Int, amount: Float): Int {
        fun channel(a: Int, b: Int) = (a + (b - a) * amount).toInt()
        return Color.rgb(
            channel(Color.red(from), Color.red(to)),
            channel(Color.green(from), Color.green(to)),
            channel(Color.blue(from), Color.blue(to)),
        )
    }
}
