package com.nxd4s.app.pipeline

/**
 * The NxD4S lesion-delineation method of the paper's method section (eq. 2.1-2.10), with
 * the feature code of its MATLAB Appendix B.7: a pixel-level logistic predictor, thresholded
 * at 0.50, with differential regularization applied to the probability map.
 *
 * Two departures from B.7, because the method as written finds no lesion: the weights are
 * fitted with lesion and skin pixels weighted equally (reference/nxd4s_reference.py), and
 * local contrast uses a sigma 30 background instead of sigma 5 ([CONTRAST_SIGMA]). After
 * thresholding, regions are cleaned up ([MIN_REGION_FRACTION]).
 */
object NxD4sPipeline {
    const val IMAGE_SIZE = 256
    const val SMOOTH_SIGMA = 1.2
    /** B.7 uses 5, which only reacts at a lesion's edge; 30 covers a whole lesion. */
    const val CONTRAST_SIGMA = 30.0
    /** The paper says "fixed probability-map smoothing" without a kernel; sigma 1.2 is assumed. */
    const val REGULARIZATION_SIGMA = 1.2
    const val THRESHOLD = 0.50
    /**
     * Not in the paper. Thresholded regions touching the border are dropped (lips, shadows and
     * dressing edges reach it; a photographed lesion sits inside the frame), then regions under
     * this fraction of the largest, then holes are filled.
     */
    const val MIN_REGION_FRACTION = 0.2

    // MATLAB rgb2gray coefficients (eq. 2.1 rounds them to 0.2989, 0.5870, 0.1140).
    private const val GRAY_R = 0.298936021293775
    private const val GRAY_G = 0.587043074451121
    private const val GRAY_B = 0.114020904255103

    /** Full method from a photo of any size: [prepare], then [segment]. */
    fun run(photo: RgbImage, weights: LogisticWeights): NxD4sResult = segment(prepare(photo), weights)

    /** imresize(photo, [256 256]): the whole photo is stretched to the working size, not cropped. */
    fun prepare(photo: RgbImage): RgbImage =
        RgbImage(resizeChannel(photo.r), resizeChannel(photo.g), resizeChannel(photo.b))

    /** One channel of [prepare], for callers that hold a large photo one channel at a time. */
    fun resizeChannel(channel: Plane): Plane = Resize.bicubic(channel, IMAGE_SIZE, IMAGE_SIZE)

    /** The method on an image that is already the working size. */
    fun segment(rgb: RgbImage, weights: LogisticWeights): NxD4sResult {
        val gray = Plane(rgb.width, rgb.height, DoubleArray(rgb.r.data.size) {
            GRAY_R * rgb.r.data[it] + GRAY_G * rgb.g.data[it] + GRAY_B * rgb.b.data[it]
        })
        val smoothed = Filters.gaussianBlur(gray, SMOOTH_SIGMA)
        val gradient = Filters.centralGradientMagnitude(smoothed)
        val contrast = gray.zip(Filters.gaussianBlur(gray, CONTRAST_SIGMA)) { y, background -> y - background }
        val probability = weights.predict(listOf(rgb.r, rgb.g, rgb.b, gray, smoothed, gradient, contrast))
        val regularized = Filters.gaussianBlur(probability, REGULARIZATION_SIGMA)
        val thresholded = threshold(regularized)
        return NxD4sResult(
            rgb = rgb,
            gray = gray,
            smoothed = smoothed,
            gradient = gradient,
            contrast = contrast,
            probability = probability,
            regularized = regularized,
            thresholded = thresholded,
            ablationMask = Morphology.cleanUp(threshold(probability), MIN_REGION_FRACTION),
            mask = Morphology.cleanUp(thresholded, MIN_REGION_FRACTION),
            rDiffRaw = Filters.sobelEnergy(probability),
            rDiff = Filters.sobelEnergy(regularized),
        )
    }

    private fun threshold(plane: Plane) =
        Mask(plane.width, plane.height, BooleanArray(plane.data.size) { plane.data[it] >= THRESHOLD })
}

/** Every intermediate step, so the app can show the method stage by stage. */
class NxD4sResult(
    val rgb: RgbImage,
    val gray: Plane,
    val smoothed: Plane,
    val gradient: Plane,
    val contrast: Plane,
    /** Logistic probability map: the lambda = 0 output. */
    val probability: Plane,
    /** Smoothed probability map: the lambda = 0.5 output. */
    val regularized: Plane,
    /** [regularized] thresholded, before clean-up. */
    val thresholded: Mask,
    /** [probability] thresholded and cleaned up: the paper's lambda = 0 ablation mask. */
    val ablationMask: Mask,
    /** [thresholded] cleaned up: the final lesion mask. */
    val mask: Mask,
    /** Differential-regularization term (eq. 2.8) of [probability]. */
    val rDiffRaw: Double,
    /** Differential-regularization term (eq. 2.8) of [regularized]. */
    val rDiff: Double,
) {
    val lesionFraction: Double get() = mask.count().toDouble() / mask.data.size
}
