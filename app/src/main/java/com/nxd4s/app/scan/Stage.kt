package com.nxd4s.app.scan

import androidx.annotation.StringRes
import com.nxd4s.app.R

/** Method stages shown to the user, in order; the file name is used when saving a scan. */
enum class Stage(@StringRes val title: Int, @StringRes val description: Int, val fileName: String) {
    ORIGINAL(R.string.stage_original_title, R.string.stage_original_desc, "00-photo.png"),
    GRAYSCALE(R.string.stage_gray_title, R.string.stage_gray_desc, "01-grayscale.png"),
    SMOOTHED(R.string.stage_smoothed_title, R.string.stage_smoothed_desc, "02-smoothed.png"),
    GRADIENT(R.string.stage_gradient_title, R.string.stage_gradient_desc, "03-gradient.png"),
    CONTRAST(R.string.stage_contrast_title, R.string.stage_contrast_desc, "04-local-contrast.png"),
    PROBABILITY(R.string.stage_probability_title, R.string.stage_probability_desc, "05-probability.png"),
    REGULARIZED(R.string.stage_regularized_title, R.string.stage_regularized_desc, "06-regularized.png"),
    MASK(R.string.stage_mask_title, R.string.stage_mask_desc, "07-mask.png"),
    CLEANED(R.string.stage_cleaned_title, R.string.stage_cleaned_desc, "09-clean-up.png"),
    OVERLAY(R.string.stage_overlay_title, R.string.stage_overlay_desc, "08-overlay.png"),
}
