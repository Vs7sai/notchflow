package com.example.notchtouch.engine

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import com.example.notchtouch.domain.GestureType
import kotlin.math.abs

/**
 * Pro-Grade Gesture Engine
 * Uses Velocity Tracking and state-locking for 100% reliable swipes and taps.
 */
class TopGestureDetector(
    context: Context,
    private val sensitivity: Float,
    private val longPressMs: Long = 450L,
    private val doubleTapSpeedMs: Long = 250L,
    private val swipeThresholdDp: Float = 20f,
    private val enabledGestures: Set<GestureType> = GestureType.entries.toSet(),
    private val onGesture: (GestureType) -> Unit,
    private val onDebugInfo: ((String) -> Unit)? = null
) {
    private val handler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    
    private var velocityTracker: VelocityTracker? = null
    private var startX = 0f
    private var startY = 0f
    private var lastTapTime = 0L
    private var isGestureConsumed = false
    private var isMaybeSwipe = false
    
    private val singleTapRunnable = Runnable { emit(GestureType.SingleTap); lastTapTime = 0 }
    private val longPressRunnable = Runnable { 
        if (!isMaybeSwipe && !isGestureConsumed) {
            isGestureConsumed = true
            emit(GestureType.LongPress)
        }
    }

    fun onTouch(event: MotionEvent): Boolean {
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain()
        velocityTracker?.addMovement(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                isGestureConsumed = false
                isMaybeSwipe = false
                
                handler.removeCallbacks(longPressRunnable)
                handler.postDelayed(longPressRunnable, longPressMs)
            }

            MotionEvent.ACTION_MOVE -> {
                if (isGestureConsumed) return true
                
                val dx = event.x - startX
                val dy = event.y - startY
                
                if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                    isMaybeSwipe = true
                    handler.removeCallbacks(longPressRunnable) // Cancel long press if finger moves
                }

                // Instant Swipe Detection
                val threshold = (swipeThresholdDp * density) / sensitivity
                if (abs(dx) > threshold && abs(dx) > abs(dy) * 0.8f) { // More relaxed direction check
                    velocityTracker?.computeCurrentVelocity(1000)
                    val velX = velocityTracker?.xVelocity ?: 0f
                    
                    if (abs(velX) > 400 * density) { // Must have some speed
                        isGestureConsumed = true
                        handler.removeCallbacks(longPressRunnable)
                        handler.removeCallbacks(singleTapRunnable)
                        emit(if (dx > 0) GestureType.SwipeRight else GestureType.SwipeLeft)
                        return true
                    }
                }
            }

            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                
                if (!isGestureConsumed) {
                    val dx = event.x - startX
                    val dy = event.y - startY
                    val duration = event.eventTime - event.downTime
                    
                    // Final Swipe Check on release (Fling)
                    val threshold = (swipeThresholdDp * density) / sensitivity
                    if (abs(dx) > threshold && abs(dx) > abs(dy)) {
                        emit(if (dx > 0) GestureType.SwipeRight else GestureType.SwipeLeft)
                    } else if (abs(dx) < touchSlop && abs(dy) < touchSlop && duration < longPressMs) {
                        // It's a Tap
                        handleTap()
                    }
                }
                
                velocityTracker?.recycle()
                velocityTracker = null
            }

            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(singleTapRunnable)
                velocityTracker?.recycle()
                velocityTracker = null
            }
        }
        return true
    }

    private fun handleTap() {
        val now = SystemClock.elapsedRealtime()
        
        if (GestureType.DoubleTap !in enabledGestures) {
            emit(GestureType.SingleTap)
            return
        }

        if (now - lastTapTime < doubleTapSpeedMs) {
            handler.removeCallbacks(singleTapRunnable)
            lastTapTime = 0
            emit(GestureType.DoubleTap)
        } else {
            lastTapTime = now
            handler.removeCallbacks(singleTapRunnable)
            handler.postDelayed(singleTapRunnable, doubleTapSpeedMs)
        }
    }

    private fun emit(type: GestureType) {
        if (type in enabledGestures) onGesture(type)
    }

    fun destroy() {
        handler.removeCallbacksAndMessages(null)
        velocityTracker?.recycle()
        velocityTracker = null
    }
}
