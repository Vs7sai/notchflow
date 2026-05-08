package com.example.notchtouch.overlay

import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.view.DisplayCutout
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.example.notchtouch.domain.GestureAreaConfig
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToInt

data class TopGestureArea(
    val widthPx: Int,
    val heightPx: Int,
    val xOffsetPx: Int,
    val gravity: Int = Gravity.TOP or Gravity.START
)

class TopAreaResolver @Inject constructor() {
    fun resolve(context: Context, anchor: View?, config: GestureAreaConfig): TopGestureArea {
        val density = context.resources.displayMetrics.density
        val fallbackWidth = (config.widthDp * density).roundToInt()
        val fallbackHeight = (config.heightDp * density).roundToInt()
        val offset = (config.horizontalOffsetDp * density).roundToInt()
        val statusBarHeight = context.statusBarHeight()
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        val cutout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            anchor?.rootWindowInsets?.displayCutout
        } else {
            null
        }

        val displayWidth = context.displayWidthPx()
        val safeHorizontalPadding = (12 * density).roundToInt()

        // In landscape, the cutout may be on the side — use only top cutout
        val topCutout = if (isLandscape) {
            // In landscape, some devices report the cutout on the left/right
            cutout?.topBoundingRect()
        } else {
            cutout?.topBoundingRect()
        }

        val width = if (topCutout != null) {
            val cutoutWidth = topCutout.width()
            if (cutoutWidth <= 72 * density) {
                max(fallbackWidth, (144 * density).roundToInt())
            } else {
                max(fallbackWidth, cutoutWidth + (24 * density).roundToInt())
            }
        } else {
            fallbackWidth
        }.coerceAtMost(displayWidth - safeHorizontalPadding * 2)

        val height = if (isLandscape && topCutout == null) {
            // In landscape without top cutout, use a slightly larger default height for easier hitting
            max((config.heightDp * density * 0.9f).roundToInt(), (32 * density).roundToInt())
        } else {
            // Add a 4dp hit buffer to the calculated height
            max(fallbackHeight, (topCutout?.height() ?: statusBarHeight)) + (4 * density).roundToInt()
        }

        val centerX = topCutout?.centerX() ?: displayWidth / 2
        val desiredLeft = centerX - width / 2 + offset
        val left = desiredLeft.coerceIn(
            safeHorizontalPadding,
            max(safeHorizontalPadding, displayWidth - width - safeHorizontalPadding)
        )
        return TopGestureArea(widthPx = width, heightPx = height, xOffsetPx = left)
    }

    private fun DisplayCutout.topBoundingRect(): Rect? =
        boundingRects
            .filter { it.top <= max(safeInsetTop, 1) && it.centerY() < safeInsetTop + 120 }
            .maxByOrNull { it.width() * it.height() }

    private fun Context.statusBarHeight(): Int {
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else (24 * resources.displayMetrics.density).roundToInt()
    }

    private fun Context.displayWidthPx(): Int {
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.width()
        } else {
            @Suppress("DEPRECATION")
            val display = windowManager.defaultDisplay
            @Suppress("DEPRECATION")
            val metrics = android.util.DisplayMetrics().also(display::getRealMetrics)
            metrics.widthPixels
        }
    }
}
