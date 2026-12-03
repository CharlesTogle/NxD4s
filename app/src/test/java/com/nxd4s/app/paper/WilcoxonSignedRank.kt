package com.nxd4s.app.paper

import kotlin.math.abs
import kotlin.math.min

/** Exact two-sided Wilcoxon signed-rank test, as used for the paper's paired comparisons. */
object WilcoxonSignedRank {

    /** p-value for paired differences; zero differences are dropped, tied ranks averaged. */
    fun twoSidedP(differences: List<Double>): Double {
        val nonZero = differences.filter { it != 0.0 }
        val n = nonZero.size
        if (n == 0) return 1.0
        val order = nonZero.indices.sortedBy { abs(nonZero[it]) }
        val ranks = DoubleArray(n)
        var i = 0
        while (i < n) {
            var j = i
            while (j + 1 < n && abs(nonZero[order[j + 1]]) == abs(nonZero[order[i]])) j++
            for (k in i..j) ranks[order[k]] = (i + j) / 2.0 + 1
            i = j + 1
        }
        val observed = nonZero.indices.filter { nonZero[it] > 0 }.sumOf { ranks[it] }
        val totalRank = ranks.sum()
        val extreme = min(observed, totalRank - observed)
        // Enumerate all 2^n sign patterns: the exact null distribution.
        var asExtreme = 0
        for (pattern in 0 until (1 shl n)) {
            var positive = 0.0
            for (k in 0 until n) if (pattern shr k and 1 == 1) positive += ranks[k]
            if (min(positive, totalRank - positive) <= extreme + 1e-9) asExtreme++
        }
        return asExtreme.toDouble() / (1 shl n)
    }
}
