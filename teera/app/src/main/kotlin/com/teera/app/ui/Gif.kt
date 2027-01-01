package com.teera.app.ui

/*
 * A small animated GIF writer for the cup's moving picture (item 29, extra 4), in plain Kotlin
 * so every platform makes the same file: one palette for all the frames (the card's colours
 * barely change), LZW as the format asks, and the loop forever.
 */
internal object Gif {
    /** [pixels] (ARGB, [width] across) shrunk by [step] each way, each new pixel the mean of its square. */
    fun shrink(pixels: IntArray, width: Int, height: Int, step: Int): IntArray {
        val w = width / step
        val h = height / step
        val out = IntArray(w * h)
        val n = step * step
        for (y in 0 until h) for (x in 0 until w) {
            var r = 0; var g = 0; var b = 0
            for (dy in 0 until step) {
                val row = (y * step + dy) * width + x * step
                for (dx in 0 until step) {
                    val p = pixels[row + dx]
                    r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF
                }
            }
            out[y * w + x] = (0xFF shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
        }
        return out
    }

    /** The frames (ARGB, [width] by [height]) as one looping GIF; [delays] in hundredths of a second. */
    fun encode(frames: List<IntArray>, width: Int, height: Int, delays: List<Int>): ByteArray {
        val palette = palette(frames)
        val lookup = IntArray(1 shl 15) { -1 }
        fun index(argb: Int): Int {
            val key = (((argb shr 19) and 0x1F) shl 10) or (((argb shr 11) and 0x1F) shl 5) or ((argb shr 3) and 0x1F)
            val known = lookup[key]
            if (known >= 0) return known
            val r = (argb shr 16) and 0xFF; val g = (argb shr 8) and 0xFF; val b = argb and 0xFF
            var best = 0
            var bestD = Int.MAX_VALUE
            for (i in palette.indices) {
                val c = palette[i]
                val dr = r - ((c shr 16) and 0xFF); val dg = g - ((c shr 8) and 0xFF); val db = b - (c and 0xFF)
                val d = 3 * dr * dr + 4 * dg * dg + 2 * db * db
                if (d < bestD) { bestD = d; best = i }
            }
            lookup[key] = best
            return best
        }
        val out = Bytes()
        out.text("GIF89a")
        out.short(width); out.short(height)
        out.byte(0xF7) // a global table of 256 colours
        out.byte(0); out.byte(0)
        for (i in 0 until 256) {
            val c = palette.getOrElse(i) { 0 }
            out.byte((c shr 16) and 0xFF); out.byte((c shr 8) and 0xFF); out.byte(c and 0xFF)
        }
        // Loop for ever.
        out.byte(0x21); out.byte(0xFF); out.byte(11); out.text("NETSCAPE2.0"); out.byte(3); out.byte(1); out.short(0); out.byte(0)
        frames.forEachIndexed { f, pixels ->
            out.byte(0x21); out.byte(0xF9); out.byte(4); out.byte(0x04); out.short(delays.getOrElse(f) { 10 }); out.byte(0); out.byte(0)
            out.byte(0x2C); out.short(0); out.short(0); out.short(width); out.short(height); out.byte(0)
            val indices = ByteArray(pixels.size) { index(pixels[it]).toByte() }
            lzw(indices, out)
        }
        out.byte(0x3B)
        return out.toByteArray()
    }

    /** Up to 256 colours: the busiest boxes of a 5-bit grid over the frames, each its mean. */
    private fun palette(frames: List<IntArray>): IntArray {
        val count = IntArray(1 shl 15)
        val r = LongArray(1 shl 15); val g = LongArray(1 shl 15); val b = LongArray(1 shl 15)
        for (pixels in frames) {
            var i = 0
            while (i < pixels.size) {
                val p = pixels[i]
                val key = (((p shr 19) and 0x1F) shl 10) or (((p shr 11) and 0x1F) shl 5) or ((p shr 3) and 0x1F)
                count[key]++; r[key] += ((p shr 16) and 0xFF).toLong(); g[key] += ((p shr 8) and 0xFF).toLong(); b[key] += (p and 0xFF).toLong()
                i += 2
            }
        }
        val keys = count.indices.filter { count[it] > 0 }.sortedByDescending { count[it] }.take(256)
        return IntArray(keys.size) { i ->
            val k = keys[i]; val n = count[k].toLong()
            (0xFF shl 24) or ((r[k] / n).toInt() shl 16) or ((g[k] / n).toInt() shl 8) or (b[k] / n).toInt()
        }
    }

    /** The image's colour indices, LZW-packed in sub-blocks, with 8-bit codes to start. */
    private fun lzw(indices: ByteArray, out: Bytes) {
        val minSize = 8
        out.byte(minSize)
        val clear = 1 shl minSize
        val end = clear + 1
        val block = ByteArray(255)
        var blockLen = 0
        var bits = 0L
        var bitCount = 0
        var codeSize = minSize + 1
        fun flushBlock() { if (blockLen > 0) { out.byte(blockLen); for (i in 0 until blockLen) out.byte(block[i].toInt() and 0xFF); blockLen = 0 } }
        fun emit(code: Int) {
            bits = bits or (code.toLong() shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                block[blockLen++] = (bits and 0xFF).toByte()
                if (blockLen == 255) flushBlock()
                bits = bits ushr 8
                bitCount -= 8
            }
        }
        // The table: (prefix code shl 8 | next index) -> code.
        val table = HashMap<Int, Int>(8192)
        var next = end + 1
        emit(clear)
        var prefix = indices[0].toInt() and 0xFF
        for (i in 1 until indices.size) {
            val k = indices[i].toInt() and 0xFF
            val key = (prefix shl 8) or k
            val found = table[key]
            if (found != null) { prefix = found; continue }
            emit(prefix)
            if (next < 4096) {
                table[key] = next++
                if (next > (1 shl codeSize) && codeSize < 12) codeSize++
            } else {
                emit(clear)
                table.clear()
                next = end + 1
                codeSize = minSize + 1
            }
            prefix = k
        }
        emit(prefix)
        emit(end)
        if (bitCount > 0) { block[blockLen++] = (bits and 0xFF).toByte(); if (blockLen == 255) flushBlock() }
        flushBlock()
        out.byte(0)
    }

    private class Bytes {
        private var data = ByteArray(1 shl 16)
        private var size = 0
        fun byte(v: Int) { if (size == data.size) data = data.copyOf(size * 2); data[size++] = v.toByte() }
        fun short(v: Int) { byte(v and 0xFF); byte((v shr 8) and 0xFF) }
        fun text(s: String) { for (ch in s) byte(ch.code) }
        fun toByteArray(): ByteArray = data.copyOf(size)
    }
}
