package com.nxd4s.app.paper

import com.nxd4s.app.pipeline.LogisticWeights
import com.nxd4s.app.pipeline.Mask
import com.nxd4s.app.pipeline.NxD4sPipeline
import com.nxd4s.app.pipeline.NxD4sResult
import com.nxd4s.app.pipeline.readPnm
import com.nxd4s.app.pipeline.resource
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.math.roundToInt

/**
 * The paper's five skin images and reference masks, as written by
 * reference/nxd4s_reference.py into reference/data/rgb/. The photos belong to study
 * participants and are git-ignored, so tests using them are skipped when they are absent.
 */
object PaperDataset {
    const val IMAGE_COUNT = 5
    private val directory = File("../reference/data/rgb")

    /** One held-out image: the method's output with the weights fitted on the other four. */
    class Sample(val result: NxD4sResult, val truth: Mask)

    /** Pixel counts the numpy reference got on the same images with the same weights. */
    class Expected(val truthPixels: List<Int>, val maskPixels: List<Int>, val ablationMaskPixels: List<Int>)

    /** Runs the leave-one-image-out evaluation on the clean images, or skips the calling test. */
    fun evaluateOrSkip(): List<Sample> {
        val files = (1..IMAGE_COUNT).flatMap { listOf(File(directory, "skin$it.ppm"), File(directory, "mask$it.pgm")) }
        assumeTrue(
            "Paper dataset not found in ${directory.absolutePath}; run reference/nxd4s_reference.py first",
            files.all { it.isFile },
        )
        val weights = JSONArray(resource("/paper/loo_weights.json").bufferedReader().readText())
        return (1..IMAGE_COUNT).map { k ->
            val image = readPnm(File(directory, "skin$k.ppm")).toRgb(NxD4sPipeline::resizeChannel)
            Sample(
                result = NxD4sPipeline.segment(image, LogisticWeights.parse(weights.getJSONObject(k - 1))),
                truth = referenceMask(File(directory, "mask$k.pgm")),
            )
        }
    }

    fun expected(): Expected {
        val json = JSONObject(File(directory, "expected.json").readText())
        fun counts(name: String) = json.getJSONArray(name).let { values -> List(values.length()) { values.getInt(it) } }
        return Expected(counts("truth_pixels"), counts("mask_pixels"), counts("ablation_mask_pixels"))
    }

    /** imresize(mask, [256 256]) > 0.5 on the 8-bit mask, as Appendix B.7 does. */
    private fun referenceMask(file: File): Mask {
        val resized = NxD4sPipeline.resizeChannel(readPnm(file).channel(0))
        return Mask(resized.width, resized.height, BooleanArray(resized.data.size) {
            (resized.data[it] * 255).roundToInt() >= 1
        })
    }
}
