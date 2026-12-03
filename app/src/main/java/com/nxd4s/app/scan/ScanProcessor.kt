package com.nxd4s.app.scan

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.scale
import com.nxd4s.app.pipeline.NxD4sPipeline
import com.nxd4s.app.pipeline.Plane
import kotlin.math.roundToInt

/** Runs the NxD4S pipeline on a square photo and renders every stage. CPU-bound: call off the main thread. */
object ScanProcessor {

    fun process(squarePhoto: Bitmap): ScanOutput {
        val result = NxD4sPipeline.run(toGray(squarePhoto))
        val size = NxD4sPipeline.IMAGE_SIZE
        val photo = squarePhoto.scale(size, size)
        val images = mapOf(
            Stage.ORIGINAL to photo,
            Stage.GRAYSCALE to StageRenderer.gray(result.gray),
            Stage.SMOOTHED to StageRenderer.gray(result.smoothed),
            Stage.BACKGROUND to StageRenderer.gray(result.background),
            Stage.PROBABILITY to StageRenderer.heatMap(result.probability),
            Stage.EDGES to StageRenderer.gray(result.edges, stretch = true),
            Stage.REGULARIZED to StageRenderer.heatMap(result.regularized),
            Stage.THRESHOLDED to StageRenderer.mask(result.thresholded),
            Stage.MASK to StageRenderer.mask(result.mask),
            Stage.OVERLAY to StageRenderer.overlay(photo, result.mask),
        )
        return ScanOutput(images, result.lesionFraction, result.mask.count(), result.rDiff)
    }

    /** rgb2gray with MATLAB's weights, rounded to 8 bits as MATLAB does for uint8 input. */
    private fun toGray(bitmap: Bitmap): Plane {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return Plane(bitmap.width, bitmap.height, DoubleArray(pixels.size) {
            val c = pixels[it]
            val gray = 0.298936021293775 * Color.red(c) + 0.587043074451121 * Color.green(c) +
                0.114020904255103 * Color.blue(c)
            gray.roundToInt() / 255.0
        })
    }
}
