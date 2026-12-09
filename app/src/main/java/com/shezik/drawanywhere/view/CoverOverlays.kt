package com.shezik.drawanywhere.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.compose.ui.graphics.toArgb
import com.shezik.drawanywhere.drawing.FrostedGlass
import com.shezik.drawanywhere.model.PenType
import com.shezik.drawanywhere.model.Stroke
import com.shezik.drawanywhere.view.canvas.CanvasViewport
import kotlin.math.ceil
import kotlin.math.floor

/**
 * In passthrough mode the full-screen canvas is not touchable, and Android 12+ does not
 * let such an overlay be fully opaque. Each cover rectangle therefore gets its own small
 * touchable window, which stays opaque. Touches outside the rectangles still pass through.
 */
class CoverOverlays(
    private val context: Context,
    private val windowManager: WindowManager,
) {
    private val views = mutableListOf<View>()

    /** Replaces all cover windows. @return true if any window was added. */
    fun show(strokes: List<Stroke>, viewport: CanvasViewport): Boolean {
        val old = views.toList()
        views.clear()
        // Add the new windows before removing the old ones, so nothing is exposed in between.
        for (stroke in strokes) {
            val frosted = stroke.penType == PenType.Blur
            if ((!frosted && stroke.penType != PenType.Cover) || stroke.points.size < 2) continue
            val (a, b) = stroke.points[0] to stroke.points[1]
            val left = floor((minOf(a.x, b.x) - viewport.panX) * viewport.zoom).toInt()
            val top = floor((minOf(a.y, b.y) - viewport.panY) * viewport.zoom).toInt()
            val right = ceil((maxOf(a.x, b.x) - viewport.panX) * viewport.zoom).toInt()
            val bottom = ceil((maxOf(a.y, b.y) - viewport.panY) * viewport.zoom).toInt()
            if (right <= left || bottom <= top) continue

            val view = if (frosted) FrostedView(context)
                else View(context).apply { setBackgroundColor(stroke.color.toArgb() or OPAQUE) }
            // Same flags as the canvas window, so both share one coordinate space.
            val params = LayoutParams(
                right - left, bottom - top,
                LayoutParams.TYPE_APPLICATION_OVERLAY,
                LayoutParams.FLAG_NOT_FOCUSABLE or
                        LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.OPAQUE
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = left
                y = top
                windowAnimations = 0
            }
            windowManager.addView(view, params)
            views.add(view)
        }
        old.forEach { windowManager.removeView(it) }
        return views.isNotEmpty()
    }

    fun clear() {
        views.forEach { windowManager.removeView(it) }
        views.clear()
    }

    private class FrostedView(context: Context) : View(context) {
        override fun onDraw(canvas: Canvas) {
            canvas.drawPaint(FrostedGlass.paint)
        }
    }

    private companion object {
        const val OPAQUE = 0xFF000000.toInt()
    }
}
