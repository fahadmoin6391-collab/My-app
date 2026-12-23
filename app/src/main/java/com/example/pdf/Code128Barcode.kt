package com.example.pdf

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

/**
 * Pure-Kotlin Code 128 (Subset B) encoder and vector renderer for crisp,
 * dependency-free barcode sticker PDFs.
 */
object Code128Barcode {
    // Module width patterns for Code 128 symbols 0..106 (bar, space, bar, space, bar, space...)
    private val PATTERNS = arrayOf(
        "212222", "222122", "222221", "121223", "121322", "131222", "122213", "122312",
        "132212", "221213", "221312", "231212", "112232", "122132", "122231", "113222",
        "123122", "123221", "223211", "221132", "221231", "213212", "223112", "312131",
        "311222", "321122", "321221", "312212", "322112", "322211", "212123", "212321",
        "232121", "111323", "131123", "131321", "112313", "132113", "132311", "211313",
        "231113", "231311", "112133", "112331", "132131", "113123", "113321", "133121",
        "313121", "211331", "231131", "213113", "213311", "213131", "311123", "311321",
        "331121", "312113", "312311", "332111", "314111", "221411", "431111", "111224",
        "111422", "121124", "121421", "141122", "141221", "112214", "112412", "122114",
        "122411", "142112", "142211", "241211", "221114", "413111", "241112", "134111",
        "111242", "121142", "121241", "114212", "124112", "124211", "411212", "421112",
        "421211", "212141", "214121", "412121", "111143", "111341", "131141", "114113",
        "114311", "411113", "411311", "113141", "114131", "311141", "411131", "211412",
        "211214", "211232", "2331112",
    )

    private const val START_B = 104
    private const val STOP = 106

    fun encodeToModules(rawText: String): BooleanArray {
        val sanitized = rawText.trim().filter { it.code in 32..126 }.ifEmpty { "000000" }
        val symbols = mutableListOf(START_B)
        var checksum = START_B
        sanitized.forEachIndexed { idx, ch ->
            val value = ch.code - 32
            symbols.add(value)
            checksum += value * (idx + 1)
        }
        symbols.add(checksum % 103)
        symbols.add(STOP)

        val quietZone = 8
        val bars = mutableListOf<Boolean>()
        repeat(quietZone) { bars.add(false) }
        for (sym in symbols) {
            val pattern = PATTERNS[sym]
            var isBar = true
            for (digit in pattern) {
                val width = digit.digitToInt()
                repeat(width) { bars.add(isBar) }
                isBar = !isBar
            }
        }
        repeat(quietZone) { bars.add(false) }
        return bars.toBooleanArray()
    }

    fun drawBarcode(
        canvas: Canvas,
        text: String,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        color: Int = Color.BLACK,
    ) {
        val modules = encodeToModules(text)
        if (modules.isEmpty() || width <= 0f || height <= 0f) return
        val moduleWidth = width / modules.size.toFloat()
        val paint = Paint().apply {
            this.color = color
            style = Paint.Style.FILL
            isAntiAlias = false
        }
        var i = 0
        while (i < modules.size) {
            if (modules[i]) {
                var end = i + 1
                while (end < modules.size && modules[end]) end++
                canvas.drawRect(
                    left + i * moduleWidth,
                    top,
                    left + end * moduleWidth,
                    top + height,
                    paint,
                )
                i = end
            } else {
                i++
            }
        }
    }
}
