package com.nxd4s.app.paper

import com.nxd4s.app.pipeline.Mask

/** Pixel counts against a reference mask, and the paper's metric equations (2.32-2.37). */
data class ConfusionCounts(val tp: Long, val tn: Long, val fp: Long, val fn: Long) {
    val total: Long get() = tp + tn + fp + fn
    val dice: Double get() = 2.0 * tp / (2 * tp + fp + fn)
    val iou: Double get() = tp.toDouble() / (tp + fp + fn)
    val precision: Double get() = if (tp + fp == 0L) 0.0 else tp.toDouble() / (tp + fp)
    val recall: Double get() = tp.toDouble() / (tp + fn)
    val f1: Double get() = 2 * precision * recall / (precision + recall)
    val accuracy: Double get() = (tp + tn).toDouble() / total

    companion object {
        fun of(predicted: Mask, truth: Mask): ConfusionCounts {
            require(predicted.data.size == truth.data.size) { "Mask sizes differ" }
            var tp = 0L; var tn = 0L; var fp = 0L; var fn = 0L
            for (i in predicted.data.indices) {
                when {
                    predicted.data[i] && truth.data[i] -> tp++
                    predicted.data[i] -> fp++
                    truth.data[i] -> fn++
                    else -> tn++
                }
            }
            return ConfusionCounts(tp, tn, fp, fn)
        }
    }
}

/** Robustness measures from the paper (Table 4), relative to the clean-condition Dice. */
object Robustness {
    fun degradation(clean: Double, noisy: Double) = clean - noisy
    fun relativeDegradationPercent(clean: Double, noisy: Double) = 100 * (clean - noisy) / clean
    fun retentionPercent(clean: Double, noisy: Double) = 100 * noisy / clean
}
