package com.suin.seoulcarpoolmeter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import com.suin.seoulcarpoolmeter.meter.formatWon

private val masks = intArrayOf(63, 6, 91, 79, 102, 109, 125, 7, 127, 111)

@Composable
fun SevenSegmentNumber(
    value: Long, modifier: Modifier, digitHeight: Dp,
    onColor: Color = Color(0xFFFF3B30), offColor: Color = Color(0xFF2A0D0B)
) {
    val digits = value.coerceAtLeast(0L).toString().padStart(6)
    Canvas(modifier.height(digitHeight).semantics { contentDescription = formatWon(value) }) {
        val n = digits.length
        val h = minOf(size.height, size.width / (n * .63f + (n - 1) / 3 * .15f))
        val top = (size.height - h) / 2
        var left = size.width
        for ((i, c) in digits.reversed().withIndex()) {
            if (i > 0 && i % 3 == 0) {
                repeat(2) { k ->
                    drawCircle(if (i < digits.trim().length) onColor else offColor, h * .035f,
                        Offset(left - .075f * h, top + (.72f + k * .14f) * h))
                }
                left -= h * .15f
            }
            left -= h * .63f
            val mask = c.digitToIntOrNull()?.let { masks[it] } ?: 0
            fun bar(bit: Int, x: Float, y: Float, u: Float, v: Float) {
                val lit = (mask and (1 shl bit)) != 0
                val a = Offset(left + x * h, top + y * h)
                val b = Offset(left + u * h, top + v * h)
                if (lit) drawLine(onColor.copy(alpha = .13f), a, b, h * .14f, StrokeCap.Round)
                drawLine(if (lit) onColor else offColor, a, b, h * .084f, StrokeCap.Round)
            }
            bar(0, .16f, .06f, .47f, .06f)
            bar(1, .54f, .14f, .54f, .42f)
            bar(2, .54f, .58f, .54f, .86f)
            bar(3, .16f, .94f, .47f, .94f)
            bar(4, .09f, .58f, .09f, .86f)
            bar(5, .09f, .14f, .09f, .42f)
            bar(6, .16f, .50f, .47f, .50f)
        }
    }
}
