package com.nxd4s.app.pipeline

/**
 * Region clean-up after thresholding. Not part of the paper's method: see
 * [NxD4sPipeline.MIN_REGION_FRACTION].
 */
object Morphology {

    /**
     * Drops 8-connected regions that touch the image border or are smaller than [minFraction]
     * of the largest remaining region, then fills holes.
     */
    fun cleanUp(mask: Mask, minFraction: Double): Mask {
        val w = mask.width
        val h = mask.height
        val labels = IntArray(mask.data.size)
        val sizes = ArrayList<Int>()
        val touchesBorder = ArrayList<Boolean>()
        val queue = IntArray(mask.data.size)
        for (start in mask.data.indices) {
            if (!mask.data[start] || labels[start] != 0) continue
            val label = sizes.size + 1
            var head = 0
            var tail = 0
            var border = false
            queue[tail++] = start
            labels[start] = label
            while (head < tail) {
                val index = queue[head++]
                val x = index % w
                val y = index / w
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) border = true
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = x + dx
                    val ny = y + dy
                    if (nx !in 0 until w || ny !in 0 until h) continue
                    val next = ny * w + nx
                    if (mask.data[next] && labels[next] == 0) {
                        labels[next] = label
                        queue[tail++] = next
                    }
                }
            }
            sizes.add(tail)
            touchesBorder.add(border)
        }
        val largest = sizes.indices.filter { !touchesBorder[it] }.maxOfOrNull { sizes[it] } ?: return Mask(w, h)
        val keep = BooleanArray(sizes.size) { !touchesBorder[it] && sizes[it] >= minFraction * largest }
        return fillHoles(Mask(w, h, BooleanArray(mask.data.size) { labels[it] != 0 && keep[labels[it] - 1] }))
    }

    /** imfill(mask, 'holes'): fill background not 4-connected to the image border. */
    fun fillHoles(mask: Mask): Mask {
        val w = mask.width
        val h = mask.height
        val outside = BooleanArray(mask.data.size)
        val queue = IntArray(mask.data.size)
        var tail = 0
        fun visit(index: Int) {
            if (!mask.data[index] && !outside[index]) {
                outside[index] = true
                queue[tail++] = index
            }
        }
        for (x in 0 until w) { visit(x); visit((h - 1) * w + x) }
        for (y in 0 until h) { visit(y * w); visit(y * w + w - 1) }
        var head = 0
        while (head < tail) {
            val index = queue[head++]
            val x = index % w
            val y = index / w
            if (x > 0) visit(index - 1)
            if (x < w - 1) visit(index + 1)
            if (y > 0) visit(index - w)
            if (y < h - 1) visit(index + w)
        }
        return Mask(w, h, BooleanArray(mask.data.size) { !outside[it] })
    }
}
