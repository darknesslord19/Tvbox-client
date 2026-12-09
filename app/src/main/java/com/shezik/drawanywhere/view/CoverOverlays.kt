package com.shezik.drawanywhere.view

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.toArgb
import com.shezik.drawanywhere.model.PenType
import com.shezik.drawanywhere.model.Stroke
import com.shezik.drawanywhere.view.canvas.CanvasViewport
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.random.Random

/**
 * In passthrough mode the full-screen canvas is not touchable, and Android 12+ does not
 * let such an overlay be fully opaque. Each cover rectangle therefore gets its own small
 * touchable window, which stays opaque. Touches outside the rectangles still pass through.
 *
 * Blur areas use a live background blur (Android 12+). Where that is unsupported or
 * switched off (e.g. battery saver) they fall back to solid black.
 */
class CoverOverlays(
    private val context: Context,
    private val windowManager: WindowManager,
) {
    /** One entry per shown window; invoking it removes that window. */
    private val windows = mutableListOf<() -> Unit>()

    /** Replaces all cover windows. @return true if any window was added. */
    fun show(strokes: List<Stroke>, viewport: CanvasViewport): Boolean {
        val old = windows.toList()
        windows.clear()
        // Add the new windows before removing the old ones, so nothing is exposed in between.
        for (stroke in strokes) {
            val isBlur = stroke.penType == PenType.Blur
            if ((!isBlur && stroke.penType != PenType.Cover) || stroke.points.size < 2) continue
            val (a, b) = stroke.points[0] to stroke.points[1]
            val left = floor((minOf(a.x, b.x) - viewport.panX) * viewport.zoom).toInt()
            val top = floor((minOf(a.y, b.y) - viewport.panY) * viewport.zoom).toInt()
            val right = ceil((maxOf(a.x, b.x) - viewport.panX) * viewport.zoom).toInt()
            val bottom = ceil((maxOf(a.y, b.y) - viewport.panY) * viewport.zoom).toInt()
            if (right <= left || bottom <= top) continue

            if (isBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                windowManager.isCrossWindowBlurEnabled
            ) {
                windows.add(showBlur(left, top, right - left, bottom - top))
                continue
            }

            val fill = if (isBlur) Color.BLACK else stroke.color.toArgb() or OPAQUE
            val view = View(context).apply { setBackgroundColor(fill) }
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
            windows.add { windowManager.removeView(view) }
        }
        old.forEach { it() }
        return windows.isNotEmpty()
    }

    /** Background blur is only public API on a [Window], hence a Dialog. */
    @RequiresApi(Build.VERSION_CODES.S)
    private fun showBlur(left: Int, top: Int, width: Int, height: Int): () -> Unit {
        val dialog = Dialog(context, android.R.style.Theme_DeviceDefault_Dialog)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)
        dialog.setContentView(View(context).apply { background = frostGrain() })
        val window = dialog.window!!
        window.setType(LayoutParams.TYPE_APPLICATION_OVERLAY)
        window.clearFlags(LayoutParams.FLAG_DIM_BEHIND)
        window.addFlags(
            LayoutParams.FLAG_NOT_FOCUSABLE or
                    LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    LayoutParams.FLAG_LAYOUT_IN_SCREEN
        )
        window.setBackgroundDrawable(ColorDrawable(BLUR_TINT))
        window.setElevation(0f)
        window.decorView.setPadding(0, 0, 0, 0)
        window.attributes = window.attributes.apply {
            gravity = Gravity.TOP or Gravity.START
            x = left
            y = top
            this.width = width
            this.height = height
            windowAnimations = 0
        }
        window.setBackgroundBlurRadius(BLUR_RADIUS_PX)
        dialog.show()
        return { dialog.dismiss() }
    }

    /** Tiled light and dark speckles that give the blur a frosted-glass texture. */
    private fun frostGrain(): BitmapDrawable {
        val random = Random(GRAIN_SEED)
        val pixels = IntArray(GRAIN_SIZE_PX * GRAIN_SIZE_PX) {
            val shade = if (random.nextBoolean()) 0x00FFFFFF else 0x00000000
            (random.nextInt(GRAIN_MAX_ALPHA) shl 24) or shade
        }
        val bitmap = Bitmap.createBitmap(pixels, GRAIN_SIZE_PX, GRAIN_SIZE_PX, Bitmap.Config.ARGB_8888)
        return BitmapDrawable(context.resources, bitmap).apply {
            setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
    }

    fun clear() {
        windows.forEach { it() }
        windows.clear()
    }

    private companion object {
        const val OPAQUE = 0xFF000000.toInt()
        const val BLUR_RADIUS_PX = 120
        const val BLUR_TINT = 0x40FFFFFF
        const val GRAIN_SIZE_PX = 96
        const val GRAIN_MAX_ALPHA = 60
        const val GRAIN_SEED = 1
    }
}
