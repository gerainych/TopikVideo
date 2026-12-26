package com.topikvideo.app.ui.components

import kotlin.math.abs

/** Уровень коррекции ошибок QR-кода; [formatBits] — двухбитное поле формата. */
enum class QrEcLevel(val formatBits: Int) { L(1), M(0), Q(3), H(2) }

/** Готовая матрица QR-кода: [size]×[size], true — тёмный модуль. */
class QrMatrix(val size: Int, private val modules: Array<BooleanArray>) {
    fun isDark(row: Int, col: Int): Boolean = modules[row][col]
}

/**
 * Компактный генератор QR-кода (byte mode, версии 1..10, все уровни коррекции).
 * Реализация по ISO/IEC 18004 без внешних зависимостей: матрица строится полностью
 * в памяти, что позволяет нарисовать код на Compose Canvas.
 */
object QrEncoder {

    private const val MAX_VERSION = 10
    private const val FORMAT_GEN = 0x537
    private const val FORMAT_MASK = 0x5412
    private const val VERSION_GEN = 0x1F25

    private val PAT1 = booleanArrayOf(true, false, true, true, true, false, true, false, false, false, false)
    private val PAT2 = booleanArrayOf(false, false, false, false, true, false, true, true, true, false, true)

    fun encode(text: String, level: QrEcLevel = QrEcLevel.L): QrMatrix {
        val data = text.toByteArray(Charsets.UTF_8)
        val version = pickVersion(data.size, level)
        val codewords = codewords(data, version, level)
        val size = 17 + 4 * version
        var best: Array<BooleanArray>? = null
        var bestPenalty = Int.MAX_VALUE
        for (mask in 0 until 8) {
            val matrix = placeModules(size, version, level, mask, codewords)
            val penalty = penalty(matrix, size)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                best = matrix
            }
        }
        return QrMatrix(size, best ?: error("Не удалось построить QR-код"))
    }

    /** Матрица с принудительной маской — для тестов корректности (без выбора по штрафу). */
    internal fun encodeWithMask(text: String, level: QrEcLevel, mask: Int): QrMatrix {
        val data = text.toByteArray(Charsets.UTF_8)
        val version = pickVersion(data.size, level)
        val size = 17 + 4 * version
        return QrMatrix(size, placeModules(size, version, level, mask, codewords(data, version, level)))
    }

    // ------------------------------------------------------------------ данные

    private fun pickVersion(byteCount: Int, level: QrEcLevel): Int {
        for (v in 1..MAX_VERSION) {
            val capacityBits = dataCodewords(v, level) * 8
            val countBits = if (v < 10) 8 else 16
            if (4 + countBits + byteCount * 8 <= capacityBits) return v
        }
        error("Текст слишком длинный для QR-кода")
    }

    private fun dataCodewords(version: Int, level: QrEcLevel): Int {
        val spec = QrTables.blocks(version, level)
        return spec[1] * spec[2] + spec[3] * spec[4]
    }

    /** Байты данных + коррекция, с чередованием блоков — готовый поток кодеков. */
    private fun codewords(data: ByteArray, version: Int, level: QrEcLevel): IntArray {
        val capacity = dataCodewords(version, level)
        val bits = ArrayList<Int>(capacity * 8)
        fun push(value: Int, length: Int) {
            for (i in length - 1 downTo 0) bits.add((value ushr i) and 1)
        }
        push(0b0100, 4) // byte mode
        push(data.size, if (version < 10) 8 else 16)
        for (byte in data) push(byte.toInt() and 0xFF, 8)
        val capacityBits = capacity * 8
        var terminator = 0
        while (terminator < 4 && bits.size < capacityBits) {
            bits.add(0)
            terminator++
        }
        while (bits.size % 8 != 0) bits.add(0)

        val words = IntArray(capacity)
        var wordIndex = 0
        var bitIndex = 0
        while (bitIndex + 8 <= bits.size) {
            var value = 0
            for (j in 0 until 8) value = (value shl 1) or bits[bitIndex + j]
            words[wordIndex++] = value
            bitIndex += 8
        }
        var padIndex = 0
        while (wordIndex < capacity) words[wordIndex++] = if (padIndex++ % 2 == 0) 0xEC else 0x11

        val spec = QrTables.blocks(version, level)
        val ecLength = spec[0]
        val blocks = ArrayList<IntArray>()
        var pos = 0
        repeat(spec[1]) { blocks.add(words.copyOfRange(pos, pos + spec[2])); pos += spec[2] }
        repeat(spec[3]) { blocks.add(words.copyOfRange(pos, pos + spec[4])); pos += spec[4] }
        val ecBlocks = blocks.map { rsEncode(it, ecLength) }
        val maxData = blocks.maxOf { it.size }
        val out = ArrayList<Int>(capacity + ecLength * blocks.size)
        for (i in 0 until maxData) for (block in blocks) if (i < block.size) out.add(block[i])
        for (i in 0 until ecLength) for (ec in ecBlocks) out.add(ec[i])
        return out.toIntArray()
    }

    // ----------------------------------------------------------- матрица модулей

    private fun placeModules(
        size: Int,
        version: Int,
        level: QrEcLevel,
        mask: Int,
        codewords: IntArray,
    ): Array<BooleanArray> {
        val modules = Array(size) { arrayOfNulls<Boolean>(size) }
        fun set(r: Int, c: Int, value: Boolean) {
            if (r in 0 until size && c in 0 until size) modules[r][c] = value
        }
        fun finder(row: Int, col: Int) {
            for (dr in -1..7) for (dc in -1..7) {
                val inside = dr in 0..6 && dc in 0..6
                val dark = inside && (dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4))
                set(row + dr, col + dc, dark)
            }
        }
        finder(0, 0)
        finder(size - 7, 0)
        finder(0, size - 7)
        for (i in 8 until size - 8) {
            val value = i % 2 == 0
            set(i, 6, value)
            set(6, i, value)
        }
        val centers = QrTables.alignment(version)
        for (r in centers) for (c in centers) {
            if ((r == 6 && c == 6) || (r == 6 && c == size - 7) || (r == size - 7 && c == 6)) continue
            for (dr in -2..2) for (dc in -2..2) set(r + dr, c + dc, maxOf(abs(dr), abs(dc)) != 1)
        }
        set(size - 8, 8, true)

        val format = formatBits(level, mask)
        for (i in 0 until 15) {
            val bit = (format ushr i) and 1 == 1
            when {
                i < 6 -> set(i, 8, bit)
                i < 8 -> set(i + 1, 8, bit)
                else -> set(size - 15 + i, 8, bit)
            }
        }
        for (i in 0 until 15) {
            val bit = (format ushr i) and 1 == 1
            when {
                i < 8 -> set(8, size - i - 1, bit)
                i < 9 -> set(8, 7, bit)
                else -> set(8, 14 - i, bit)
            }
        }
        set(size - 8, 8, true)
        if (version >= 7) {
            val versionBits = versionBits(version)
            for (i in 0 until 18) {
                val bit = (versionBits ushr i) and 1 == 1
                set(i / 3, i % 3 + size - 11, bit)
                set(i % 3 + size - 11, i / 3, bit)
            }
        }

        var increment = -1
        var row = size - 1
        var bitIndex = 7
        var byteIndex = 0
        var col = size - 1
        while (col > 0) {
            if (col == 6) col--
            while (true) {
                for (c in 0 until 2) {
                    val cc = col - c
                    if (modules[row][cc] == null) {
                        var dark = byteIndex < codewords.size &&
                            (codewords[byteIndex] ushr bitIndex) and 1 == 1
                        if (maskBit(mask, row, cc)) dark = !dark
                        modules[row][cc] = dark
                        bitIndex--
                        if (bitIndex == -1) {
                            byteIndex++
                            bitIndex = 7
                        }
                    }
                }
                row += increment
                if (row < 0 || row >= size) {
                    row -= increment
                    increment = -increment
                    break
                }
            }
            col -= 2
        }
        return Array(size) { r -> BooleanArray(size) { c -> modules[r][c] ?: false } }
    }

    private fun maskBit(mask: Int, i: Int, j: Int): Boolean = when (mask) {
        0 -> (i + j) % 2 == 0
        1 -> i % 2 == 0
        2 -> j % 3 == 0
        3 -> (i + j) % 3 == 0
        4 -> (i / 2 + j / 3) % 2 == 0
        5 -> (i * j) % 2 + (i * j) % 3 == 0
        6 -> ((i * j) % 2 + (i * j) % 3) % 2 == 0
        else -> ((i * j) % 2 + (i + j) % 3) % 2 == 0
    }

    // ------------------------------------------------------------------ штрафы

    private fun penalty(matrix: Array<BooleanArray>, size: Int): Int {
        var penalty = 0
        for (i in 0 until size) {
            var run = 1
            for (j in 1 until size) {
                if (matrix[i][j] == matrix[i][j - 1]) run++ else {
                    if (run >= 5) penalty += 3 + (run - 5)
                    run = 1
                }
            }
            if (run >= 5) penalty += 3 + (run - 5)
        }
        for (j in 0 until size) {
            var run = 1
            for (i in 1 until size) {
                if (matrix[i][j] == matrix[i - 1][j]) run++ else {
                    if (run >= 5) penalty += 3 + (run - 5)
                    run = 1
                }
            }
            if (run >= 5) penalty += 3 + (run - 5)
        }
        for (i in 0 until size - 1) for (j in 0 until size - 1) {
            val value = matrix[i][j]
            if (value == matrix[i][j + 1] && value == matrix[i + 1][j] && value == matrix[i + 1][j + 1]) {
                penalty += 3
            }
        }
        for (i in 0 until size) for (j in 0..size - 11) {
            if (matches(matrix[i], PAT1, j) || matches(matrix[i], PAT2, j)) penalty += 40
        }
        for (j in 0 until size) for (i in 0..size - 11) {
            if (matchesColumn(matrix, j, PAT1, i) || matchesColumn(matrix, j, PAT2, i)) penalty += 40
        }
        var dark = 0
        for (i in 0 until size) for (j in 0 until size) if (matrix[i][j]) dark++
        val percent = dark * 100.0 / (size * size)
        penalty += (abs(percent - 50) / 5).toInt() * 10
        return penalty
    }

    private fun matches(row: BooleanArray, pattern: BooleanArray, start: Int): Boolean {
        for (k in pattern.indices) if (row[start + k] != pattern[k]) return false
        return true
    }

    private fun matchesColumn(matrix: Array<BooleanArray>, col: Int, pattern: BooleanArray, start: Int): Boolean {
        for (k in pattern.indices) if (matrix[start + k][col] != pattern[k]) return false
        return true
    }

    // ------------------------------------------------------------ код Рида-Соломона

    private fun rsEncode(data: IntArray, ecLength: Int): IntArray {
        val generator = rsGenPoly(ecLength)
        val remainder = IntArray(ecLength)
        for (value in data) {
            val factor = value xor remainder[0]
            for (i in 0 until ecLength - 1) remainder[i] = remainder[i + 1]
            remainder[ecLength - 1] = 0
            if (factor != 0) {
                for (i in 0 until ecLength) remainder[i] = remainder[i] xor mul(generator[i + 1], factor)
            }
        }
        return remainder
    }

    private fun rsGenPoly(length: Int): IntArray {
        var generator = intArrayOf(1)
        for (i in 0 until length) {
            val next = IntArray(generator.size + 1)
            for (j in generator.indices) {
                next[j] = next[j] xor generator[j]
                next[j + 1] = next[j + 1] xor mul(generator[j], EXP[i])
            }
            generator = next
        }
        return generator
    }

    private fun mul(a: Int, b: Int): Int = if (a == 0 || b == 0) 0 else EXP[LOG[a] + LOG[b]]

    private val EXP = IntArray(512)
    private val LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            EXP[i] = x
            LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) EXP[i] = EXP[i - 255]
    }

    // ------------------------------------------------------- поля формата и версии

    private fun formatBits(level: QrEcLevel, mask: Int): Int {
        val data = (level.formatBits shl 3) or mask
        var remainder = data shl 10
        while (bitLength(remainder) - bitLength(FORMAT_GEN) >= 0) {
            remainder = remainder xor (FORMAT_GEN shl (bitLength(remainder) - bitLength(FORMAT_GEN)))
        }
        return ((data shl 10) or remainder) xor FORMAT_MASK
    }

    private fun versionBits(version: Int): Int {
        var remainder = version shl 12
        while (bitLength(remainder) - bitLength(VERSION_GEN) >= 0) {
            remainder = remainder xor (VERSION_GEN shl (bitLength(remainder) - bitLength(VERSION_GEN)))
        }
        return (version shl 12) or remainder
    }

    private fun bitLength(value: Int): Int {
        var v = value
        var length = 0
        while (v != 0) {
            length++
            v = v ushr 1
        }
        return length
    }
}
