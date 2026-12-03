package com.nxd4s.app.scan

import android.graphics.Bitmap
import android.graphics.Color
import com.nxd4s.app.pipeline.LogisticWeights
import com.nxd4s.app.pipeline.NxD4sPipeline
import com.nxd4s.app.pipeline.Plane
import com.nxd4s.app.pipeline.RgbImage

/** Runs the NxD4S method on a photo and renders every stage. CPU-bound: call off the main thread. */
object ScanProcessor {

    fun process(photo: Bitmap, weights: LogisticWeights): ScanOutput {
        val result = NxD4sPipeline.segment(toWorkingSize(photo), weights)
        val resized = StageRenderer.rgb(result.rgb)
        val images = mapOf(
            Stage.ORIGINAL to resized,
            Stage.GRAYSCALE to StageRenderer.gray(result.gray),
            Stage.SMOOTHED to StageRenderer.gray(result.smoothed),
            Stage.GRADIENT to StageRenderer.gray(result.gradient, stretch = true),
            Stage.CONTRAST to StageRenderer.gray(result.contrast, stretch = true),
            Stage.PROBABILITY to StageRenderer.heatMap(result.probability),
            Stage.REGULARIZED to StageRenderer.heatMap(result.regularized),
            Stage.MASK to StageRenderer.mask(result.thresholded),
            Stage.CLEANED to StageRenderer.mask(result.mask),
            Stage.OVERLAY to StageRenderer.overlay(resized, result.mask),
        )
        return ScanOutput(images, result.lesionFraction, result.mask.count(), result.rDiffRaw, result.rDiff)
    }

    /**
     * im2double, then imresize to 256 x 256 without cropping. Each colour channel is resized
     * before the next is read, so a large photo is never held as three full-size planes.
     */
    private fun toWorkingSize(photo: Bitmap): RgbImage {
        val pixels = IntArray(photo.width * photo.height)
        photo.getPixels(pixels, 0, photo.width, 0, 0, photo.width, photo.height)
        fun channel(value: (Int) -> Int): Plane = NxD4sPipeline.resizeChannel(
            Plane(photo.width, photo.height, DoubleArray(pixels.size) { value(pixels[it]) / 255.0 }),
        )
        return RgbImage(channel(Color::red), channel(Color::green), channel(Color::blue))
    }
}
