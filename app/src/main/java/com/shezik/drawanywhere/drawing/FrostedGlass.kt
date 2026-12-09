package com.shezik.drawanywhere.drawing

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.Shader
import kotlin.random.Random

/**
 * A fully opaque texture that looks like frosted glass. It is generated, not derived from
 * the screen content, so nothing underneath can show through or be recovered from it.
 */
object FrostedGlass {
    private const val SIZE = 256
    private const val CELL = 32
    private const val CELLS = SIZE / CELL

    /** Created on first draw, so merely referencing renderers needs no Android runtime. */
    val paint: Paint by lazy {
        Paint().apply {
            shader = BitmapShader(texture(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
    }

    private fun texture(): Bitmap {
        val random = Random(7)
        // Soft light and dark patches (wrapping, so tiles join seamlessly) plus fine grain
        val patches = FloatArray(CELLS * CELLS) { random.nextFloat() * 36f - 18f }
        fun patch(cx: Int, cy: Int) = patches[(cy % CELLS) * CELLS + (cx % CELLS)]

        val pixels = IntArray(SIZE * SIZE) { i ->
            val x = i % SIZE
            val y = i / SIZE
            val cx = x / CELL
            val cy = y / CELL
            val fx = (x % CELL) / CELL.toFloat()
            val fy = (y % CELL) / CELL.toFloat()
            val top = patch(cx, cy) * (1 - fx) + patch(cx + 1, cy) * fx
            val bottom = patch(cx, cy + 1) * (1 - fx) + patch(cx + 1, cy + 1) * fx
            val shade = (top * (1 - fy) + bottom * fy + random.nextInt(-9, 10)).toInt()

            val r = (196 + shade).coerceIn(0, 255)
            val g = (201 + shade).coerceIn(0, 255)
            val b = (212 + shade).coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return Bitmap.createBitmap(pixels, SIZE, SIZE, Bitmap.Config.ARGB_8888)
    }
}
