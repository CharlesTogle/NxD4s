package com.nxd4s.app.pipeline

/**
 * The NxD4S lesion-delineation pipeline, as run for the paper's published results
 * (MATLAB Appendix B.12/B.13).
 */
object NxD4sPipeline {
    const val IMAGE_SIZE = 256
    const val SMOOTH_SIGMA = 1.2
    const val BACKGROUND_SIGMA = 8.0
    const val EDGE_WEIGHT = 2.0
    const val THRESHOLD = 0.52
    const val MIN_REGION_PIXELS = 10

    /** Full pipeline from a grayscale photo of any size: [prepare], then [segment]. */
    fun run(photoGray: Plane): NxD4sResult = segment(prepare(photoGray))

    /** Centre square crop and resize to the working size, values kept in [0, 1]. */
    fun prepare(photoGray: Plane): Plane {
        val square = Resize.centerSquare(photoGray)
        return Resize.bicubic(square, IMAGE_SIZE, IMAGE_SIZE).map { it.coerceIn(0.0, 1.0) }
    }

    /** Pipeline steps on an image that is already the working size, values in [0, 1]. */
    fun segment(gray: Plane): NxD4sResult {
        val smoothed = Filters.normalize(Filters.gaussianBlur(gray, SMOOTH_SIGMA))
        val background = Filters.gaussianBlur(smoothed, BACKGROUND_SIGMA)
        val probability = Filters.normalize(background.zip(smoothed) { b, s -> b - s })
        val edges = Filters.gradientMagnitude(smoothed)
        val regularized = Filters.normalize(probability.zip(edges) { p, g -> p / (1 + EDGE_WEIGHT * g) })
        val thresholded = Mask(gray.width, gray.height, BooleanArray(regularized.data.size) {
            regularized.data[it] >= THRESHOLD
        })
        val mask = Morphology.fillHoles(Morphology.removeSmallRegions(thresholded, MIN_REGION_PIXELS))
        return NxD4sResult(
            gray = gray,
            smoothed = smoothed,
            background = background,
            probability = probability,
            edges = edges,
            regularized = regularized,
            thresholded = thresholded,
            mask = mask,
            rDiff = Filters.sobelEnergy(regularized),
        )
    }
}

/** Every intermediate step, so the app can show the pipeline stage by stage. */
class NxD4sResult(
    val gray: Plane,
    val smoothed: Plane,
    val background: Plane,
    val probability: Plane,
    val edges: Plane,
    val regularized: Plane,
    val thresholded: Mask,
    val mask: Mask,
    /** Differential-regularization term: mean squared Sobel gradient of [regularized]. */
    val rDiff: Double,
) {
    val lesionFraction: Double get() = mask.count().toDouble() / mask.data.size
}
