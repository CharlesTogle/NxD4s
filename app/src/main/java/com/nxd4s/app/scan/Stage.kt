package com.nxd4s.app.scan

import androidx.annotation.StringRes
import com.nxd4s.app.R

/** Pipeline stages shown to the user, in order; the file name is used when saving a scan. */
enum class Stage(@StringRes val title: Int, @StringRes val description: Int, val fileName: String) {
    ORIGINAL(R.string.stage_original_title, R.string.stage_original_desc, "00-original.png"),
    GRAYSCALE(R.string.stage_gray_title, R.string.stage_gray_desc, "01-grayscale.png"),
    SMOOTHED(R.string.stage_smoothed_title, R.string.stage_smoothed_desc, "02-smoothed.png"),
    BACKGROUND(R.string.stage_background_title, R.string.stage_background_desc, "03-background.png"),
    PROBABILITY(R.string.stage_probability_title, R.string.stage_probability_desc, "04-probability.png"),
    EDGES(R.string.stage_edges_title, R.string.stage_edges_desc, "05-edges.png"),
    REGULARIZED(R.string.stage_regularized_title, R.string.stage_regularized_desc, "06-regularized.png"),
    THRESHOLDED(R.string.stage_thresholded_title, R.string.stage_thresholded_desc, "07-thresholded.png"),
    MASK(R.string.stage_mask_title, R.string.stage_mask_desc, "08-mask.png"),
    OVERLAY(R.string.stage_overlay_title, R.string.stage_overlay_desc, "09-overlay.png"),
}
