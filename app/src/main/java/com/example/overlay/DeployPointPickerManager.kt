package com.example.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.model.DeployPoint

class DeployPointPickerManager(
  private val context: Context,
  private val onPointsSaved: (List<DeployPoint>) -> Unit,
) {
  private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
  private var rootLayout: FrameLayout? = null
  private val workingPoints = mutableListOf<DeployPoint>()

  fun show(initialPoints: List<DeployPoint>) {
    if (rootLayout != null) return
    workingPoints.clear()
    workingPoints.addAll(initialPoints)

    val density = context.resources.displayMetrics.density
    fun dp(v: Int): Int = (v * density).toInt()

    val root = FrameLayout(context)
    val canvasView =
      PickerCanvasView(context, workingPoints) { normX, normY ->
        val nextId = (workingPoints.maxOfOrNull { it.id } ?: 0) + 1
        workingPoints.add(DeployPoint(id = nextId, xRatio = normX, yRatio = normY, label = "Point #$nextId"))
      }

    // Top instruction + control bar
    val barBg =
      GradientDrawable().apply {
        setColor(Color.parseColor("#E612161F"))
        cornerRadius = dp(14).toFloat()
        setStroke(dp(1), Color.parseColor("#FFF5B041"))
      }

    val topBar =
      LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = barBg
        setPadding(dp(12), dp(8), dp(12), dp(8))
      }

    val hintText =
      TextView(context).apply {
        text = "Tap screen to place troop drop points"
        setTextColor(Color.WHITE)
        textSize = 12f
        typeface = Typeface.DEFAULT_BOLD
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
      }

    fun barBtn(label: String, colorHex: String, onClick: () -> Unit): Button {
      val bg =
        GradientDrawable().apply {
          setColor(Color.parseColor(colorHex))
          cornerRadius = dp(8).toFloat()
        }
      return Button(context).apply {
        text = label
        setTextColor(Color.WHITE)
        textSize = 11f
        isAllCaps = false
        background = bg
        minHeight = dp(34)
        minimumHeight = dp(34)
        setPadding(dp(10), dp(2), dp(10), dp(2))
        setOnClickListener { onClick() }
      }
    }

    val btnParams =
      LinearLayout.LayoutParams(
          LinearLayout.LayoutParams.WRAP_CONTENT,
          LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        .apply { marginStart = dp(6) }

    val undoBtn =
      barBtn("Undo", "#374151") {
        if (workingPoints.isNotEmpty()) {
          workingPoints.removeAt(workingPoints.lastIndex)
          canvasView.invalidate()
        }
      }

    val clearBtn =
      barBtn("Clear", "#B91C1C") {
        workingPoints.clear()
        canvasView.invalidate()
      }

    val saveBtn =
      barBtn("Save", "#10B981") {
        onPointsSaved(workingPoints.toList())
        dismiss()
      }

    val cancelBtn =
      barBtn("Cancel", "#4B5563") {
        dismiss()
      }

    topBar.addView(hintText)
    topBar.addView(undoBtn, btnParams)
    topBar.addView(clearBtn, btnParams)
    topBar.addView(saveBtn, btnParams)
    topBar.addView(cancelBtn, btnParams)

    val topBarParams =
      FrameLayout.LayoutParams(
          FrameLayout.LayoutParams.MATCH_PARENT,
          FrameLayout.LayoutParams.WRAP_CONTENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
          setMargins(dp(16), dp(24), dp(16), 0)
        }

    root.addView(canvasView, FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
    root.addView(topBar, topBarParams)

    val params =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
      )

    rootLayout = root
    runCatching { windowManager.addView(root, params) }
  }

  fun dismiss() {
    rootLayout?.let { runCatching { windowManager.removeView(it) } }
    rootLayout = null
  }

  @SuppressLint("ViewConstructor")
  private class PickerCanvasView(
    context: Context,
    private val points: List<DeployPoint>,
    private val onTapNormalized: (Float, Float) -> Unit,
  ) : View(context) {

    private val ringPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E056FD")
        style = Paint.Style.STROKE
        strokeWidth = 5f
      }
    private val fillPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#99F5B041")
        style = Paint.Style.FILL
      }
    private val labelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 32f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
      }

    override fun onDraw(canvas: Canvas) {
      super.onDraw(canvas)
      canvas.drawColor(Color.parseColor("#550E1117"))
      points.forEachIndexed { index, pt ->
        val cx = width * pt.xRatio
        val cy = height * pt.yRatio
        canvas.drawCircle(cx, cy, 30f, fillPaint)
        canvas.drawCircle(cx, cy, 34f, ringPaint)
        canvas.drawText("#${index + 1}", cx, cy + 11f, labelPaint)
      }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
      if (event.action == MotionEvent.ACTION_DOWN && width > 0 && height > 0) {
        val nx = (event.x / width.toFloat()).coerceIn(0.02f, 0.98f)
        val ny = (event.y / height.toFloat()).coerceIn(0.05f, 0.95f)
        onTapNormalized(nx, ny)
        invalidate()
        return true
      }
      return super.onTouchEvent(event)
    }
  }
}
