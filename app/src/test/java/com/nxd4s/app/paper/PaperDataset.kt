package com.nxd4s.app.paper

import com.nxd4s.app.pipeline.Mask
import com.nxd4s.app.pipeline.NxD4sPipeline
import com.nxd4s.app.pipeline.Plane
import com.nxd4s.app.pipeline.Resize
import com.nxd4s.app.pipeline.readPgm
import org.junit.Assume.assumeTrue
import java.io.File

/**
 * The paper's five skin images and reference masks, as written by
 * reference/nxd4s_reference.py into reference/data/gray/. The photos belong to study
 * participants and are git-ignored, so tests using them are skipped when they are absent.
 */
object PaperDataset {
    const val IMAGE_COUNT = 5
    private val directory = File("../reference/data/gray")

    class Sample(val image: Plane, val truth: Mask)

    /** Loads the dataset at the 256 x 256 working size, or skips the calling test. */
    fun loadOrSkip(): List<Sample> {
        val files = (1..IMAGE_COUNT).flatMap { listOf(File(directory, "skin$it.pgm"), File(directory, "mask$it.pgm")) }
        assumeTrue(
            "Paper dataset not found in ${directory.absolutePath}; run reference/nxd4s_reference.py first",
            files.all { it.isFile },
        )
        return (1..IMAGE_COUNT).map { k ->
            Sample(
                image = NxD4sPipeline.prepare(readPgm(File(directory, "skin$k.pgm"))),
                truth = nearestMask(readPgm(File(directory, "mask$k.pgm"))),
            )
        }
    }

    /** imresize(mask, [256 256], 'nearest') > 0, after the same centre crop as the photo. */
    private fun nearestMask(plane: Plane): Mask {
        val square = Resize.centerSquare(plane)
        val size = NxD4sPipeline.IMAGE_SIZE
        val scale = square.width.toDouble() / size
        return Mask(size, size, BooleanArray(size * size) {
            val x = ((it % size + 0.5) * scale).toInt().coerceAtMost(square.width - 1)
            val y = ((it / size + 0.5) * scale).toInt().coerceAtMost(square.height - 1)
            square[x, y] > 0.0
        })
    }

    /** Mean of a per-image metric for the NxD4S mask of each (possibly noisy) image. */
    fun meanOver(samples: List<Sample>, transform: (Plane) -> Plane = { it }, metric: (ConfusionCounts) -> Double) =
        samples.map { metric(ConfusionCounts.of(NxD4sPipeline.segment(transform(it.image)).mask, it.truth)) }.average()
}
