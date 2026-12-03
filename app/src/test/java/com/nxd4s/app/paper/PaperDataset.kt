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
 * The dataset's skin images and reference masks, as written by reference/nxd4s_reference.py
 * into reference/data/rgb/: the paper's five, then any added photos. The photos belong to
 * study participants and are git-ignored, so tests using them are skipped when they are absent.
 */
object PaperDataset {
    const val PAPER_IMAGE_COUNT = 5
    private val directory = File("../reference/data/rgb")

    /** One held-out image: the method's output with the weights fitted on the other four. */
    class Sample(val result: NxD4sResult, val truth: Mask)

    /** Pixel counts the numpy reference got on the same images with the same weights. */
    class Expected(
        val truthPixels: List<Int>,
        val maskPixels: List<Int>,
        val ablationMaskPixels: List<Int>,
        val meanDice: Double,
        val meanRecall: Double,
    )

    /** Runs the leave-one-image-out evaluation on the clean images, or skips the calling test. */
    fun evaluateOrSkip(): List<Sample> {
        val weights = JSONArray(resource("/paper/loo_weights.json").bufferedReader().readText())
        val count = weights.length()
        val files = (1..count).flatMap { listOf(File(directory, "skin$it.ppm"), File(directory, "mask$it.pgm")) }
        assumeTrue(
            "Dataset of $count images not found in ${directory.absolutePath}; run reference/nxd4s_reference.py first",
            files.all { it.isFile },
        )
        return (1..count).map { k ->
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
        return Expected(
            counts("truth_pixels"),
            counts("mask_pixels"),
            counts("ablation_mask_pixels"),
            json.getDouble("mean_dice"),
            json.getDouble("mean_recall"),
        )
    }

    /** imresize(mask, [256 256]) > 0.5 on the 8-bit mask, as Appendix B.7 does. */
    private fun referenceMask(file: File): Mask {
        val resized = NxD4sPipeline.resizeChannel(readPnm(file).channel(0))
        return Mask(resized.width, resized.height, BooleanArray(resized.data.size) {
            (resized.data[it] * 255).roundToInt() >= 1
        })
    }
}
