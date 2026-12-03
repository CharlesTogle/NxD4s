package com.nxd4s.app.scan

import android.graphics.Bitmap

/** A processed photo: one image per [Stage] plus the numbers shown on the result screen. */
class ScanOutput(
    val images: Map<Stage, Bitmap>,
    /** Share of the 256 x 256 image marked as lesion, 0..1. */
    val lesionFraction: Double,
    val lesionPixels: Int,
    /** The paper's differential-regularization term of the probability map before smoothing. */
    val rDiffRaw: Double,
    /** The same term after smoothing: the regularized map the mask is taken from. */
    val rDiff: Double,
)
