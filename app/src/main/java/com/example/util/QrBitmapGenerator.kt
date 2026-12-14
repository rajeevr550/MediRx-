package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin offline QR Code encoder (ISO/IEC 18004, Byte mode, ECC Level L, Versions 1..10).
 * Supports payloads up to 271 UTF-8 bytes — plenty for UPI deep links (`upi://pay?...`).
 * Zero external dependencies.
 */
object QrBitmapGenerator {

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val dataCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val numBlocks: Int,
        val alignCenters: IntArray
    )

    // ISO/IEC 18004 Table 9 for ECC Level L (Versions 1..10)
    private val VERSION_SPECS = arrayOf(
        VersionSpec(1, 26, 19, 7, 1, intArrayOf()),
        VersionSpec(2, 44, 34, 10, 1, intArrayOf(6, 18)),
        VersionSpec(3, 70, 55, 15, 1, intArrayOf(6, 22)),
        VersionSpec(4, 100, 80, 20, 1, intArrayOf(6, 26)),
        VersionSpec(5, 134, 108, 26, 1, intArrayOf(6, 30)),
        VersionSpec(6, 172, 136, 18, 2, intArrayOf(6, 34)),
        VersionSpec(7, 196, 156, 20, 2, intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 194, 24, 2, intArrayOf(6, 24, 42)),
        VersionSpec(9, 292, 232, 30, 2, intArrayOf(6, 26, 46)),
        VersionSpec(10, 346, 274, 18, 4, intArrayOf(6, 28, 50))
    )

    // Precomputed GF(256) tables with primitive polynomial 0x11D
    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val factor = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun rsRemainder(data: ByteArray, ecLen: Int): ByteArray {
        val gen = rsGeneratorPoly(ecLen)
        val rem = IntArray(ecLen)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecLen - 1)
            rem[ecLen - 1] = 0
            if (factor != 0) {
                for (j in 0 until ecLen) {
                    rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
                }
            }
        }
        return ByteArray(ecLen) { rem[it].toByte() }
    }

    fun generateBitmap(
        text: String,
        sizePx: Int = 520,
        quietZoneModules: Int = 4,
        darkColor: Int = Color.parseColor("#0F172A"),
        lightColor: Int = Color.WHITE
    ): Bitmap? {
        val payload = text.toByteArray(StandardCharsets.UTF_8)
        val spec = VERSION_SPECS.firstOrNull { spec ->
            val charCountBits = if (spec.version <= 9) 8 else 16
            val neededBits = 4 + charCountBits + payload.size * 8
            neededBits <= spec.dataCodewords * 8
        } ?: return null

        val codewords = encodeCodewords(payload, spec)
        val modules = buildMatrix(spec, codewords)
        val dim = modules.size
        val totalModules = dim + quietZoneModules * 2
        val scale = (sizePx / totalModules).coerceAtLeast(4)
        val bmpSize = totalModules * scale

        val pixels = IntArray(bmpSize * bmpSize) { lightColor }
        for (y in 0 until dim) {
            for (x in 0 until dim) {
                if (modules[y][x]) {
                    val pxStart = (x + quietZoneModules) * scale
                    val pyStart = (y + quietZoneModules) * scale
                    for (dy in 0 until scale) {
                        val rowOffset = (pyStart + dy) * bmpSize + pxStart
                        for (dx in 0 until scale) {
                            pixels[rowOffset + dx] = darkColor
                        }
                    }
                }
            }
        }
        return Bitmap.createBitmap(pixels, bmpSize, bmpSize, Bitmap.Config.ARGB_8888)
    }

    private fun encodeCodewords(payload: ByteArray, spec: VersionSpec): ByteArray {
        val bits = ArrayList<Int>(spec.dataCodewords * 8)
        fun appendBits(value: Int, length: Int) {
            for (i in length - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }

        // Byte mode indicator (0100)
        appendBits(0b0100, 4)
        val charCountBits = if (spec.version <= 9) 8 else 16
        appendBits(payload.size, charCountBits)
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        val maxBits = spec.dataCodewords * 8
        val terminator = minOf(4, maxBits - bits.size)
        appendBits(0, terminator)
        while (bits.size % 8 != 0) bits.add(0)

        val dataBytes = ByteArray(spec.dataCodewords)
        var byteIdx = 0
        var i = 0
        while (i < bits.size) {
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or bits[i + b]
            }
            dataBytes[byteIdx++] = v.toByte()
            i += 8
        }
        var padToggle = true
        while (byteIdx < spec.dataCodewords) {
            dataBytes[byteIdx++] = if (padToggle) 0xEC.toByte() else 0x11.toByte()
            padToggle = !padToggle
        }

        // Split into RS blocks (all ECC-L Versions 1..10 have equal-sized blocks!)
        val numBlocks = spec.numBlocks
        val blockDataLen = spec.dataCodewords / numBlocks
        val dataBlocks = Array(numBlocks) { b ->
            dataBytes.copyOfRange(b * blockDataLen, (b + 1) * blockDataLen)
        }
        val ecBlocks = Array(numBlocks) { b ->
            rsRemainder(dataBlocks[b], spec.ecCodewordsPerBlock)
        }

        val interleaved = ByteArray(spec.totalCodewords)
        var out = 0
        for (k in 0 until blockDataLen) {
            for (b in 0 until numBlocks) {
                interleaved[out++] = dataBlocks[b][k]
            }
        }
        for (k in 0 until spec.ecCodewordsPerBlock) {
            for (b in 0 until numBlocks) {
                interleaved[out++] = ecBlocks[b][k]
            }
        }
        return interleaved
    }

    private fun buildMatrix(spec: VersionSpec, codewords: ByteArray): Array<BooleanArray> {
        val dim = 17 + spec.version * 4
        val modules = Array(dim) { BooleanArray(dim) }
        val isFunc = Array(dim) { BooleanArray(dim) }

        fun setFunc(x: Int, y: Int, black: Boolean) {
            if (x in 0 until dim && y in 0 until dim) {
                modules[y][x] = black
                isFunc[y][x] = true
            }
        }

        // Finder patterns + separators
        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    val x = cx + dx
                    val y = cy + dy
                    if (x in 0 until dim && y in 0 until dim) {
                        val black = dist != 2 && dist != 4
                        setFunc(x, y, black)
                    }
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(dim - 4, 3)
        drawFinder(3, dim - 4)

        // Timing patterns
        for (i in 0 until dim) {
            if (!isFunc[6][i]) setFunc(i, 6, i % 2 == 0)
            if (!isFunc[i][6]) setFunc(6, i, i % 2 == 0)
        }

        // Alignment patterns
        val centers = spec.alignCenters
        for (i in centers.indices) {
            for (j in centers.indices) {
                val skip = (i == 0 && j == 0) ||
                    (i == 0 && j == centers.lastIndex) ||
                    (i == centers.lastIndex && j == 0)
                if (!skip) {
                    val cx = centers[i]
                    val cy = centers[j]
                    for (dy in -2..2) {
                        for (dx in -2..2) {
                            val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                            setFunc(cx + dx, cy + dy, dist != 1)
                        }
                    }
                }
            }
        }

        // Reserve format info areas + dark module
        for (i in 0..8) {
            if (i != 6) {
                setFunc(8, i, false)
                setFunc(i, 8, false)
            }
        }
        for (i in 0..7) {
            setFunc(dim - 1 - i, 8, false)
            setFunc(8, dim - 1 - i, false)
        }
        setFunc(8, dim - 8, true) // dark module

        // Version info (Versions 7..10)
        if (spec.version >= 7) {
            var rem = spec.version
            for (i in 0 until 12) {
                rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
            }
            val bits = (spec.version shl 12) or rem
            for (i in 0 until 18) {
                val black = ((bits ushr i) and 1) != 0
                val a = dim - 11 + (i % 3)
                val b = i / 3
                setFunc(a, b, black)
                setFunc(b, a, black)
            }
        }

        // Place data bits in zig-zag columns
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var x = dim - 1
        var upward = true
        while (x >= 1) {
            if (x == 6) x--
            for (step in 0 until dim) {
                val y = if (upward) dim - 1 - step else step
                for (dx in 0..1) {
                    val col = x - dx
                    if (!isFunc[y][col]) {
                        val bit = if (bitIndex < totalBits) {
                            ((codewords[bitIndex ushr 3].toInt() ushr (7 - (bitIndex and 7))) and 1) != 0
                        } else {
                            false
                        }
                        bitIndex++
                        modules[y][col] = bit
                    }
                }
            }
            upward = !upward
            x -= 2
        }

        // Pick best mask pattern (0..7) using penalty score
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestGrid = modules
        for (mask in 0..7) {
            val cand = Array(dim) { y ->
                BooleanArray(dim) { col ->
                    val invert = !isFunc[y][col] && shouldInvert(mask, col, y)
                    modules[y][col] xor invert
                }
            }
            writeFormatBits(cand, dim, mask)
            val penalty = computePenalty(cand)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestGrid = cand
            }
        }
        writeFormatBits(bestGrid, dim, bestMask)
        return bestGrid
    }

    private fun shouldInvert(mask: Int, x: Int, y: Int): Boolean = when (mask) {
        0 -> (x + y) % 2 == 0
        1 -> y % 2 == 0
        2 -> x % 3 == 0
        3 -> (x + y) % 3 == 0
        4 -> (y / 2 + x / 3) % 2 == 0
        5 -> ((x * y) % 2) + ((x * y) % 3) == 0
        6 -> (((x * y) % 2) + ((x * y) % 3)) % 2 == 0
        else -> (((x + y) % 2) + ((x * y) % 3)) % 2 == 0
    }

    private fun writeFormatBits(grid: Array<BooleanArray>, dim: Int, mask: Int) {
        // ECC Level L = 01
        val data = (0b01 shl 3) or mask
        var rem = data
        for (i in 0 until 10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        for (i in 0..5) grid[i][8] = ((bits ushr i) and 1) != 0
        grid[7][8] = ((bits ushr 6) and 1) != 0
        grid[8][8] = ((bits ushr 7) and 1) != 0
        grid[8][7] = ((bits ushr 8) and 1) != 0
        for (i in 9..14) grid[8][14 - i] = ((bits ushr i) and 1) != 0

        for (i in 0..7) grid[8][dim - 1 - i] = ((bits ushr i) and 1) != 0
        for (i in 8..14) grid[dim - 15 + i][8] = ((bits ushr i) and 1) != 0
        grid[dim - 8][8] = true
    }

    private fun computePenalty(grid: Array<BooleanArray>): Int {
        val dim = grid.size
        var penalty = 0
        // Horizontal & vertical runs
        for (y in 0 until dim) {
            var runColor = grid[y][0]
            var runLen = 1
            for (x in 1 until dim) {
                if (grid[y][x] == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = grid[y][x]
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        for (x in 0 until dim) {
            var runColor = grid[0][x]
            var runLen = 1
            for (y in 1 until dim) {
                if (grid[y][x] == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = grid[y][x]
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        // 2x2 blocks
        for (y in 0 until dim - 1) {
            for (x in 0 until dim - 1) {
                val c = grid[y][x]
                if (grid[y][x + 1] == c && grid[y + 1][x] == c && grid[y + 1][x + 1] == c) {
                    penalty += 3
                }
            }
        }
        return penalty
    }
}
