package com.buildbox.desktop

/**
 * Pure-Kotlin QR Code generator (Byte mode, Error Correction Level L, Versions 1..8, up to 192 UTF-8 bytes).
 * Zero external dependencies — renders scannable QR matrices for APK / Release / Pages URLs.
 */
object QrCodeGenerator {

    data class QrMatrix(val size: Int, val modules: BooleanArray) {
        fun get(x: Int, y: Int): Boolean = modules[y * size + x]
    }

    // Version 1..8 EC-L capacity (total codewords, data codewords, ec codewords per block)
    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val dataCodewords: Int,
        val ecPerBlock: Int,
        val blocks: Int,
        val alignCoords: IntArray
    )

    private val specs = listOf(
        VersionSpec(1, 26, 19, 7, 1, intArrayOf()),
        VersionSpec(2, 44, 34, 10, 1, intArrayOf(6, 18)),
        VersionSpec(3, 70, 55, 15, 1, intArrayOf(6, 22)),
        VersionSpec(4, 100, 80, 20, 1, intArrayOf(6, 26)),
        VersionSpec(5, 134, 108, 26, 1, intArrayOf(6, 30)),
        VersionSpec(6, 172, 136, 18, 2, intArrayOf(6, 34)),
        VersionSpec(7, 196, 156, 20, 2, intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 194, 24, 2, intArrayOf(6, 24, 42))
    )

    fun encode(text: String): QrMatrix? {
        val bytes = text.toByteArray(Charsets.UTF_8)
        // Byte mode header: 4 bits mode (0100) + 8 bits length = 12 bits -> 2 bytes overhead
        val spec = specs.firstOrNull { bytes.size + 2 <= it.dataCodewords } ?: return null
        val version = spec.version
        val size = version * 4 + 17

        val dataBits = mutableListOf<Boolean>()
        fun pushBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                dataBits.add(((value ushr i) and 1) == 1)
            }
        }

        // Mode 0100 (Byte)
        pushBits(0b0100, 4)
        pushBits(bytes.size, 8)
        for (b in bytes) pushBits(b.toInt() and 0xFF, 8)

        val maxBits = spec.dataCodewords * 8
        val termLen = minOf(4, maxBits - dataBits.size)
        repeat(termLen) { dataBits.add(false) }
        while (dataBits.size % 8 != 0) dataBits.add(false)

        val dataBytes = IntArray(spec.dataCodewords)
        for (i in 0 until dataBits.size / 8) {
            var v = 0
            for (b in 0 until 8) {
                if (dataBits[i * 8 + b]) v = v or (1 shl (7 - b))
            }
            dataBytes[i] = v
        }
        var padIdx = 0
        for (i in dataBits.size / 8 until spec.dataCodewords) {
            dataBytes[i] = if (padIdx % 2 == 0) 0xEC else 0x11
            padIdx++
        }

        // Split into blocks & compute Reed-Solomon EC
        val blockSize = spec.dataCodewords / spec.blocks
        val dataBlocks = Array(spec.blocks) { blk ->
            dataBytes.copyOfRange(blk * blockSize, (blk + 1) * blockSize)
        }
        val ecBlocks = Array(spec.blocks) { blk ->
            rsEncode(dataBlocks[blk], spec.ecPerBlock)
        }

        val finalCodewords = mutableListOf<Int>()
        for (i in 0 until blockSize) {
            for (blk in 0 until spec.blocks) finalCodewords.add(dataBlocks[blk][i])
        }
        for (i in 0 until spec.ecPerBlock) {
            for (blk in 0 until spec.blocks) finalCodewords.add(ecBlocks[blk][i])
        }

        val grid = Array(size) { BooleanArray(size) }
        val reserved = Array(size) { BooleanArray(size) }

        fun setModule(x: Int, y: Int, dark: Boolean, lock: Boolean = true) {
            if (x in 0 until size && y in 0 until size) {
                grid[y][x] = dark
                if (lock) reserved[y][x] = true
            }
        }

        fun drawFinder(ox: Int, oy: Int) {
            for (dy in -1..7) {
                for (dx in -1..7) {
                    val x = ox + dx
                    val y = oy + dy
                    if (x !in 0 until size || y !in 0 until size) continue
                    val dark = dx in 0..6 && dy in 0..6 && (
                        dx == 0 || dx == 6 || dy == 0 || dy == 6 || (dx in 2..4 && dy in 2..4)
                        )
                    setModule(x, y, dark)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(size - 7, 0)
        drawFinder(0, size - 7)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = i % 2 == 0
            setModule(i, 6, dark)
            setModule(6, i, dark)
        }

        // Alignment patterns
        val coords = spec.alignCoords
        for (ay in coords) {
            for (ax in coords) {
                if (reserved[ay][ax]) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dark = kotlin.math.max(kotlin.math.abs(dx), kotlin.math.abs(dy)) != 1
                        setModule(ax + dx, ay + dy, dark)
                    }
                }
            }
        }

        // Reserve format info & dark module
        for (i in 0..8) {
            if (i != 6) {
                reserved[8][i] = true
                reserved[i][8] = true
            }
        }
        for (i in size - 8 until size) {
            reserved[8][i] = true
            reserved[i][8] = true
        }
        setModule(8, 4 * version + 9, true)

        // Reserve version info for v >= 7
        if (version >= 7) {
            val verInfo = versionInfoBits(version)
            for (i in 0 until 18) {
                val bit = ((verInfo ushr i) and 1) == 1
                val a = size - 11 + (i % 3)
                val b = i / 3
                setModule(a, b, bit)
                setModule(b, a, bit)
            }
        }

        // Place data bits in zigzag
        val bitStream = BooleanArray(finalCodewords.size * 8)
        for (i in finalCodewords.indices) {
            val cw = finalCodewords[i]
            for (b in 0 until 8) {
                bitStream[i * 8 + b] = ((cw ushr (7 - b)) and 1) == 1
            }
        }

        var bitIdx = 0
        var right = size - 1
        var upward = true
        while (right >= 1) {
            if (right == 6) right--
            for (step in 0 until size) {
                val y = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val x = right - dx
                    if (!reserved[y][x]) {
                        val bit = if (bitIdx < bitStream.size) bitStream[bitIdx++] else false
                        // Apply Mask 0: (x + y) % 2 == 0
                        grid[y][x] = bit xor ((x + y) % 2 == 0)
                    }
                }
            }
            right -= 2
            upward = !upward
        }

        // Format info for EC-L (01) + Mask 0 (000) -> 0b01000
        val fmt = formatInfoBits(0b01000)
        for (i in 0..5) setModule(8, i, ((fmt ushr i) and 1) == 1)
        setModule(8, 7, ((fmt ushr 6) and 1) == 1)
        setModule(8, 8, ((fmt ushr 7) and 1) == 1)
        setModule(7, 8, ((fmt ushr 8) and 1) == 1)
        for (i in 9..14) setModule(14 - i, 8, ((fmt ushr i) and 1) == 1)

        for (i in 0..7) setModule(size - 1 - i, 8, ((fmt ushr i) and 1) == 1)
        for (i in 8..14) setModule(8, size - 15 + i, ((fmt ushr i) and 1) == 1)

        val flat = BooleanArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) flat[y * size + x] = grid[y][x]
        }
        return QrMatrix(size, flat)
    }

    private fun formatInfoBits(data5: Int): Int {
        var d = data5 shl 10
        val poly = 0b10100110111
        for (i in 14 downTo 10) {
            if (((d ushr i) and 1) == 1) d = d xor (poly shl (i - 10))
        }
        return ((data5 shl 10) or d) xor 0b101010000010010
    }

    private fun versionInfoBits(ver: Int): Int {
        var d = ver shl 12
        val poly = 0b1111100100101
        for (i in 17 downTo 12) {
            if (((d ushr i) and 1) == 1) d = d xor (poly shl (i - 12))
        }
        return (ver shl 12) or d
    }

    private val gfExp = IntArray(512).also { exp ->
        var x = 1
        for (i in 0 until 255) {
            exp[i] = x
            exp[i + 255] = x
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11D
        }
    }
    private val gfLog = IntArray(256).also { log ->
        for (i in 0 until 255) log[gfExp[i]] = i
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return gfExp[gfLog[a] + gfLog[b]]
    }

    private fun rsEncode(data: IntArray, ecLen: Int): IntArray {
        var gen = intArrayOf(1)
        for (i in 0 until ecLen) {
            val next = IntArray(gen.size + 1)
            val factor = gfExp[i]
            for (j in gen.indices) {
                next[j] = next[j] xor gen[j]
                next[j + 1] = next[j + 1] xor gfMul(gen[j], factor)
            }
            gen = next
        }
        val rem = IntArray(data.size + ecLen)
        System.arraycopy(data, 0, rem, 0, data.size)
        for (i in data.indices) {
            val coef = rem[i]
            if (coef != 0) {
                for (j in 1 until gen.size) {
                    rem[i + j] = rem[i + j] xor gfMul(gen[j], coef)
                }
            }
        }
        return rem.copyOfRange(data.size, data.size + ecLen)
    }
}
