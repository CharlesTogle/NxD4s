package com.nxd4s.app.pipeline

import org.json.JSONObject
import kotlin.math.exp

/**
 * Fitted coefficients of the pixel-level logistic predictor (paper eq. 2.5-2.6). The seven
 * weights are in feature order: R, G, B, Y, smoothed Y, gradient magnitude, local contrast.
 */
class LogisticWeights(val weights: DoubleArray, val intercept: Double) {
    init {
        require(weights.size == FEATURE_COUNT) { "Expected $FEATURE_COUNT weights, got ${weights.size}" }
    }

    /** P = sigmoid(w . features + b) for every pixel. */
    fun predict(features: List<Plane>): Plane {
        require(features.size == FEATURE_COUNT) { "Expected $FEATURE_COUNT feature planes" }
        val first = features.first()
        return Plane(first.width, first.height, DoubleArray(first.data.size) { i ->
            var z = intercept
            for (f in 0 until FEATURE_COUNT) z += weights[f] * features[f].data[i]
            1.0 / (1.0 + exp(-z))
        })
    }

    companion object {
        const val FEATURE_COUNT = 7

        /** Parses {"weights": [7 numbers], "intercept": number}, as reference/nxd4s_reference.py writes. */
        fun parse(json: JSONObject): LogisticWeights {
            val values = json.getJSONArray("weights")
            return LogisticWeights(DoubleArray(values.length()) { values.getDouble(it) }, json.getDouble("intercept"))
        }

        fun parse(json: String): LogisticWeights = parse(JSONObject(json))
    }
}
