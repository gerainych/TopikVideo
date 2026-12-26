package com.topikvideo.app.ui.components

/**
 * Таблицы размеров блоков QR-кода (ISO/IEC 18004, таблица 9) и координат
 * выравнивающих узоров для версий 1..10. Формат строки:
 * [кодеков на блок, блоков в группе 1, данных в блоке 1, блоков в группе 2, данных в блоке 2].
 */
internal object QrTables {

    fun blocks(version: Int, level: QrEcLevel): IntArray = when (level) {
        QrEcLevel.L -> L[version]
        QrEcLevel.M -> M[version]
        QrEcLevel.Q -> Q[version]
        QrEcLevel.H -> H[version]
    }

    fun alignment(version: Int): IntArray = ALIGN[version]

    private val L = arrayOf(
        IntArray(5),
        intArrayOf(7, 1, 19, 0, 0), intArrayOf(10, 1, 34, 0, 0), intArrayOf(15, 1, 55, 0, 0),
        intArrayOf(20, 1, 80, 0, 0), intArrayOf(26, 1, 108, 0, 0), intArrayOf(18, 2, 68, 0, 0),
        intArrayOf(20, 2, 78, 0, 0), intArrayOf(24, 2, 97, 0, 0), intArrayOf(30, 2, 116, 0, 0),
        intArrayOf(18, 2, 68, 2, 69),
    )

    private val M = arrayOf(
        IntArray(5),
        intArrayOf(10, 1, 16, 0, 0), intArrayOf(16, 1, 28, 0, 0), intArrayOf(26, 1, 44, 0, 0),
        intArrayOf(18, 2, 32, 0, 0), intArrayOf(24, 2, 43, 0, 0), intArrayOf(16, 4, 27, 0, 0),
        intArrayOf(18, 4, 31, 0, 0), intArrayOf(22, 2, 38, 2, 39), intArrayOf(22, 3, 36, 2, 37),
        intArrayOf(26, 4, 43, 1, 44),
    )

    private val Q = arrayOf(
        IntArray(5),
        intArrayOf(13, 1, 13, 0, 0), intArrayOf(22, 1, 22, 0, 0), intArrayOf(18, 2, 17, 0, 0),
        intArrayOf(26, 2, 24, 0, 0), intArrayOf(18, 2, 15, 2, 16), intArrayOf(24, 4, 19, 0, 0),
        intArrayOf(18, 2, 14, 4, 15), intArrayOf(22, 4, 18, 2, 19), intArrayOf(20, 4, 16, 4, 17),
        intArrayOf(24, 6, 19, 2, 20),
    )

    private val H = arrayOf(
        IntArray(5),
        intArrayOf(17, 1, 9, 0, 0), intArrayOf(28, 1, 16, 0, 0), intArrayOf(22, 2, 13, 0, 0),
        intArrayOf(16, 4, 9, 0, 0), intArrayOf(22, 2, 11, 2, 12), intArrayOf(28, 4, 15, 0, 0),
        intArrayOf(26, 4, 13, 1, 14), intArrayOf(26, 4, 14, 2, 15), intArrayOf(24, 4, 12, 4, 13),
        intArrayOf(28, 6, 15, 2, 16),
    )

    private val ALIGN = arrayOf(
        intArrayOf(),
        intArrayOf(),
        intArrayOf(6, 18), intArrayOf(6, 22), intArrayOf(6, 26), intArrayOf(6, 30),
        intArrayOf(6, 34), intArrayOf(6, 22, 38), intArrayOf(6, 24, 42), intArrayOf(6, 26, 46),
        intArrayOf(6, 28, 50),
    )
}
