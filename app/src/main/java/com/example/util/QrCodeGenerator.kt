package com.example.util

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pure Kotlin QR Code Version 1 (21x21, Error Correction Level L, Byte Mode) encoder.
 * Supports up to 17 ASCII bytes (ideal for Bhindla invite codes like "BHINDLA:ABC123").
 */
object SimpleQrEncoder {
    private const val SIZE = 21

    fun encode(content: String): Array<BooleanArray> {
        val bytes = content.take(17).toByteArray(Charsets.UTF_8)
        val bits = ArrayList<Int>(152)

        // Mode indicator: Byte (0100)
        appendBits(bits, 0b0100, 4)
        // Character count (8 bits for V1 byte mode)
        appendBits(bits, bytes.size, 8)
        for (b in bytes) {
            appendBits(bits, b.toInt() and 0xFF, 8)
        }
        // Terminator up to 4 zero bits
        val maxDataBits = 19 * 8 // 152 bits for V1-L
        val term = minOf(4, maxDataBits - bits.size)
        repeat(term) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)
        // Pad codewords 0xEC, 0x11
        var padToggle = true
        while (bits.size < maxDataBits) {
            appendBits(bits, if (padToggle) 0xEC else 0x11, 8)
            padToggle = !padToggle
        }

        val dataCodewords = IntArray(19) { idx ->
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or bits[idx * 8 + b]
            }
            v
        }

        // Reed-Solomon 7 EC codewords for V1-L
        val ecCodewords = computeRsEc(dataCodewords, 7)
        val allBits = ArrayList<Int>((19 + 7) * 8)
        for (cw in dataCodewords) appendBits(allBits, cw, 8)
        for (cw in ecCodewords) appendBits(allBits, cw, 8)

        val modules = Array(SIZE) { BooleanArray(SIZE) }
        val isFunction = Array(SIZE) { BooleanArray(SIZE) }

        drawFinder(modules, isFunction, 0, 0)
        drawFinder(modules, isFunction, SIZE - 7, 0)
        drawFinder(modules, isFunction, 0, SIZE - 7)

        // Separators
        for (i in 0 until 8) {
            setFunc(modules, isFunction, 7, i, false)
            setFunc(modules, isFunction, i, 7, false)
            setFunc(modules, isFunction, SIZE - 8, i, false)
            setFunc(modules, isFunction, SIZE - 1 - i, 7, false)
            setFunc(modules, isFunction, 7, SIZE - 1 - i, false)
            setFunc(modules, isFunction, i, SIZE - 8, false)
        }

        // Timing patterns
        for (i in 8 until SIZE - 8) {
            val dark = i % 2 == 0
            setFunc(modules, isFunction, i, 6, dark)
            setFunc(modules, isFunction, 6, i, dark)
        }

        // Dark module
        setFunc(modules, isFunction, 8, SIZE - 8, true)

        // Reserve format info areas
        for (i in 0..8) {
            if (i != 6) {
                isFunction[8][i] = true
                isFunction[i][8] = true
            }
        }
        for (i in SIZE - 8 until SIZE) {
            isFunction[8][i] = true
            isFunction[i][8] = true
        }

        // Place data bits with mask 0 ((row + col) % 2 == 0)
        var bitIdx = 0
        var col = SIZE - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until SIZE) {
                val row = if (upward) SIZE - 1 - step else step
                for (dx in 0..1) {
                    val x = col - dx
                    if (!isFunction[row][x]) {
                        val bit = if (bitIdx < allBits.size) allBits[bitIdx++] == 1 else false
                        val mask = (row + x) % 2 == 0
                        modules[row][x] = bit xor mask
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Format info for EC level L (01) and Mask 0 (000) -> 111011111000100
        val formatBits = 0b111011111000100
        for (i in 0..5) {
            val bit = ((formatBits shr (14 - i)) and 1) == 1
            modules[8][i] = bit
            modules[SIZE - 1 - i][8] = bit
        }
        modules[8][7] = ((formatBits shr 8) and 1) == 1
        modules[8][8] = ((formatBits shr 7) and 1) == 1
        modules[7][8] = ((formatBits shr 6) and 1) == 1
        for (i in 0..5) {
            val bit = ((formatBits shr (5 - i)) and 1) == 1
            modules[5 - i][8] = bit
        }
        for (i in 0..7) {
            val bit = ((formatBits shr (7 - i)) and 1) == 1
            modules[8][SIZE - 8 + i] = bit
        }

        return modules
    }

    private fun drawFinder(m: Array<BooleanArray>, f: Array<BooleanArray>, left: Int, top: Int) {
        for (dy in 0 until 7) {
            for (dx in 0 until 7) {
                val dark = dx == 0 || dx == 6 || dy == 0 || dy == 6 || (dx in 2..4 && dy in 2..4)
                setFunc(m, f, left + dx, top + dy, dark)
            }
        }
    }

    private fun setFunc(m: Array<BooleanArray>, f: Array<BooleanArray>, x: Int, y: Int, dark: Boolean) {
        if (y in 0 until SIZE && x in 0 until SIZE) {
            m[y][x] = dark
            f[y][x] = true
        }
    }

    private fun appendBits(out: MutableList<Int>, value: Int, count: Int) {
        for (i in count - 1 downTo 0) {
            out.add((value shr i) and 1)
        }
    }

    private fun computeRsEc(data: IntArray, ecCount: Int): IntArray {
        val gen = rsGenerator(ecCount)
        val res = IntArray(ecCount)
        for (b in data) {
            val factor = b xor res[0]
            System.arraycopy(res, 1, res, 0, ecCount - 1)
            res[ecCount - 1] = 0
            for (i in 0 until ecCount) {
                res[i] = res[i] xor gfMul(gen[i], factor)
            }
        }
        return res
    }

    private fun rsGenerator(degree: Int): IntArray {
        var poly = intArrayOf(1)
        var root = 1
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
            root = gfMul(root, 2)
        }
        return poly.copyOfRange(1, poly.size)
    }

    private fun gfMul(a: Int, b: Int): Int {
        var x = a
        var y = b
        var r = 0
        repeat(8) {
            if ((y and 1) != 0) r = r xor x
            val hi = (x and 0x80) != 0
            x = (x shl 1) and 0xFF
            if (hi) x = x xor 0x1D
            y = y ushr 1
        }
        return r
    }
}

@Composable
fun InviteQrCodeCard(
    inviteCode: String,
    size: Dp = 180.dp,
    darkColor: Color = Color(0xFF2D1B5E),
    lightColor: Color = Color.White
) {
    val matrix = remember(inviteCode) { SimpleQrEncoder.encode("BHINDLA:$inviteCode") }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(lightColor)
            .padding(14.dp)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val n = matrix.size
            val cellW = this.size.width / n
            val cellH = this.size.height / n
            for (r in 0 until n) {
                for (c in 0 until n) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = darkColor,
                            topLeft = Offset(c * cellW, r * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                    }
                }
            }
        }
    }
}
