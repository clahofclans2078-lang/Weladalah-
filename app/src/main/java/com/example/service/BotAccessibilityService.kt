package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import com.example.ClashFarmerApp
import kotlin.coroutines.resume
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine

class BotAccessibilityService : AccessibilityService() {

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
    _isConnected.value = true
    (application as? ClashFarmerApp)?.container?.fileLogger?.info("AccessibilityService connected.")
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    // Gesture-only service; screen reading is handled via MediaProjection + OpenCV/ML Kit.
  }

  override fun onInterrupt() {
    (application as? ClashFarmerApp)?.container?.fileLogger?.warn("AccessibilityService interrupted.")
  }

  override fun onDestroy() {
    super.onDestroy()
    if (instance === this) {
      instance = null
    }
    _isConnected.value = false
  }

  suspend fun performTap(
    x: Float,
    y: Float,
    jitterPx: Int = 0,
    durationMs: Long = 55L,
  ): Boolean {
    val offsetX = if (jitterPx > 0) Random.nextInt(-jitterPx, jitterPx + 1).toFloat() else 0f
    val offsetY = if (jitterPx > 0) Random.nextInt(-jitterPx, jitterPx + 1).toFloat() else 0f
    val finalX = (x + offsetX).coerceAtLeast(1f)
    val finalY = (y + offsetY).coerceAtLeast(1f)

    val path = Path().apply { moveTo(finalX, finalY) }
    val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceAtLeast(25L))
    val gesture = GestureDescription.Builder().addStroke(stroke).build()

    return dispatchGestureAsync(gesture)
  }

  suspend fun performSwipe(
    startX: Float,
    startY: Float,
    endX: Float,
    endY: Float,
    durationMs: Long = 320L,
  ): Boolean {
    val path =
      Path().apply {
        moveTo(startX.coerceAtLeast(1f), startY.coerceAtLeast(1f))
        lineTo(endX.coerceAtLeast(1f), endY.coerceAtLeast(1f))
      }
    val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceAtLeast(80L))
    val gesture = GestureDescription.Builder().addStroke(stroke).build()
    return dispatchGestureAsync(gesture)
  }

  private suspend fun dispatchGestureAsync(gesture: GestureDescription): Boolean =
    suspendCancellableCoroutine { continuation ->
      val dispatched =
        dispatchGesture(
          gesture,
          object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
              if (continuation.isActive) continuation.resume(true)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
              if (continuation.isActive) continuation.resume(false)
            }
          },
          null,
        )
      if (!dispatched && continuation.isActive) {
        continuation.resume(false)
      }
    }

  companion object {
    @Volatile var instance: BotAccessibilityService? = null
      private set

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
  }
}
