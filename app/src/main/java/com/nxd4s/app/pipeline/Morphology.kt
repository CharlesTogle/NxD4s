package com.nxd4s.app.pipeline

/** Binary clean-up steps matching MATLAB bwareaopen and imfill(..., 'holes'). */
object Morphology {

    /** bwareaopen(mask, minPixels): drop 8-connected regions smaller than minPixels. */
    fun removeSmallRegions(mask: Mask, minPixels: Int): Mask {
        val w = mask.width
        val h = mask.height
        val result = mask.data.copyOf()
        val visited = BooleanArray(result.size)
        val queue = IntArray(result.size)
        for (start in result.indices) {
            if (!result[start] || visited[start]) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            visited[start] = true
            while (head < tail) {
                val index = queue[head++]
                val x = index % w
                val y = index / w
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = x + dx
                    val ny = y + dy
                    if (nx !in 0 until w || ny !in 0 until h) continue
                    val next = ny * w + nx
                    if (result[next] && !visited[next]) {
                        visited[next] = true
                        queue[tail++] = next
                    }
                }
            }
            if (tail < minPixels) for (i in 0 until tail) result[queue[i]] = false
        }
        return Mask(w, h, result)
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
