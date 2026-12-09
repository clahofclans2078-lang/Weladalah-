package com.example.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.model.BotPhase
import com.example.data.model.BotRuntimeState
import com.example.data.model.LogEntry
import com.example.engine.BotStateHolder
import com.example.logging.FileLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class FloatingOverlayManager(
  private val context: Context,
  private val stateHolder: BotStateHolder,
  private val fileLogger: FileLogger,
  private val onStartClick: () -> Unit,
  private val onPauseResumeClick: () -> Unit,
  private val onStopClick: () -> Unit,
  private val onCloseOverlayClick: () -> Unit,
) {
  private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
  private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private var rootView: LinearLayout? = null
  private var layoutParams: WindowManager.LayoutParams? = null
  private var observeJob: Job? = null

  private var statusTitleView: TextView? = null
  private var metricsView: TextView? = null
  private var logsContainer: LinearLayout? = null
  private var btnStartPause: Button? = null
  private var btnStop: Button? = null
  private var btnToggleLogs: Button? = null
  private var isLogsExpanded = true

  @SuppressLint("ClickableViewAccessibility")
  fun show() {
    if (rootView != null) return

    val density = context.resources.displayMetrics.density
    fun dp(v: Int): Int = (v * density).toInt()

    val cardBg =
      GradientDrawable().apply {
        setColor(Color.parseColor("#E612161F"))
        cornerRadius = dp(16).toFloat()
        setStroke(dp(1), Color.parseColor("#FFF5B041"))
      }

    val container =
      LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = cardBg
        setPadding(dp(12), dp(10), dp(12), dp(10))
      }

    // Header / Drag bar
    val headerRow =
      LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
      }

    val titleTxt =
      TextView(context).apply {
        text = "CLASHFARMER"
        setTextColor(Color.parseColor("#F5B041"))
        textSize = 12f
        typeface = Typeface.DEFAULT_BOLD
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
      }

    val closeBtn =
      TextView(context).apply {
        text = "✕"
        setTextColor(Color.parseColor("#9CA3AF"))
        textSize = 14f
        setPadding(dp(8), dp(2), dp(4), dp(2))
        setOnClickListener { onCloseOverlayClick() }
      }

    headerRow.addView(titleTxt)
    headerRow.addView(closeBtn)

    val statusTxt =
      TextView(context).apply {
        text = "Status: Ready"
        setTextColor(Color.WHITE)
        textSize = 12f
        typeface = Typeface.MONOSPACE
        setPadding(0, dp(4), 0, dp(2))
      }

    val metricsTxt =
      TextView(context).apply {
        text = "Cycle 0 | Bat 100%"
        setTextColor(Color.parseColor("#9CA3AF"))
        textSize = 11f
        typeface = Typeface.MONOSPACE
        setPadding(0, 0, 0, dp(6))
      }

    // Action Buttons Row
    val controlsRow =
      LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
      }

    fun makeActionButton(label: String, bgHex: String, textHex: String): Button {
      val btnBg =
        GradientDrawable().apply {
          setColor(Color.parseColor(bgHex))
          cornerRadius = dp(8).toFloat()
        }
      return Button(context).apply {
        text = label
        setTextColor(Color.parseColor(textHex))
        textSize = 11f
        isAllCaps = false
        background = btnBg
        minHeight = dp(34)
        minimumHeight = dp(34)
        minWidth = dp(56)
        setPadding(dp(10), dp(2), dp(10), dp(2))
      }
    }

    val startPauseButton = makeActionButton("Start", "#10B981", "#FFFFFF").apply {
      setOnClickListener {
        val state = stateHolder.state.value
        if (!state.isBotActive) onStartClick() else onPauseResumeClick()
      }
    }
    val stopButton = makeActionButton("Stop", "#EF4444", "#FFFFFF").apply {
      setOnClickListener { onStopClick() }
    }
    val logsToggleButton = makeActionButton("Logs", "#2B3447", "#E5E7EB").apply {
      setOnClickListener {
        isLogsExpanded = !isLogsExpanded
        logsContainer?.visibility = if (isLogsExpanded) View.VISIBLE else View.GONE
      }
    }

    val btnParams =
      LinearLayout.LayoutParams(
          LinearLayout.LayoutParams.WRAP_CONTENT,
          LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        .apply { marginEnd = dp(6) }
    controlsRow.addView(startPauseButton, btnParams)
    controlsRow.addView(stopButton, btnParams)
    controlsRow.addView(logsToggleButton)

    val logsBox =
      LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, dp(8), 0, 0)
      }

    container.addView(headerRow)
    container.addView(statusTxt)
    container.addView(metricsTxt)
    container.addView(controlsRow)
    container.addView(logsBox)

    val params =
      WindowManager.LayoutParams(
        dp(264),
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = dp(16)
        y = dp(90)
      }

    // Drag gesture on header
    var initialX = 0
    var initialY = 0
    var initialTouchX = 0f
    var initialTouchY = 0f
    headerRow.setOnTouchListener { _, event ->
      when (event.action) {
        MotionEvent.ACTION_DOWN -> {
          initialX = params.x
          initialY = params.y
          initialTouchX = event.rawX
          initialTouchY = event.rawY
          true
        }
        MotionEvent.ACTION_MOVE -> {
          params.x = initialX + (event.rawX - initialTouchX).toInt()
          params.y = initialY + (event.rawY - initialTouchY).toInt()
          runCatching { windowManager.updateViewLayout(container, params) }
          true
        }
        else -> false
      }
    }

    rootView = container
    layoutParams = params
    statusTitleView = statusTxt
    metricsView = metricsTxt
    logsContainer = logsBox
    btnStartPause = startPauseButton
    btnStop = stopButton
    btnToggleLogs = logsToggleButton

    runCatching {
      windowManager.addView(container, params)
      stateHolder.update { it.copy(isOverlayVisible = true) }
      startObserving()
    }.onFailure { err ->
      fileLogger.error("Overlay addView failed: ${err.message}")
    }
  }

  private fun startObserving() {
    observeJob?.cancel()
    observeJob =
      uiScope.launch {
        combine(stateHolder.state, fileLogger.logs) { state, logs -> state to logs }
          .collect { (state, logs) -> renderState(state, logs) }
      }
  }

  private fun renderState(state: BotRuntimeState, logs: List<LogEntry>) {
    val countdownSuffix = if (state.battleCountdownSec > 0) " (${state.battleCountdownSec}s)" else ""
    statusTitleView?.text = "${state.phase.label}$countdownSuffix"

    val goldStr = state.lastLoot?.gold?.toString() ?: "-"
    val elixirStr = state.lastLoot?.elixir?.toString() ?: "-"
    metricsView?.text =
      "Cyc:${state.cyclesCompleted} Skip:${state.basesSkipped} | G:$goldStr E:$elixirStr | ${state.batteryPercent}%"

    btnStartPause?.apply {
      when {
        !state.isBotActive -> {
          text = "Start"
          (background as? GradientDrawable)?.setColor(Color.parseColor("#10B981"))
        }
        state.isPaused -> {
          text = "Resume"
          (background as? GradientDrawable)?.setColor(Color.parseColor("#F59E0B"))
        }
        else -> {
          text = "Pause"
          (background as? GradientDrawable)?.setColor(Color.parseColor("#3B82F6"))
        }
      }
    }

    btnStop?.isEnabled = state.isBotActive || state.phase == BotPhase.PAUSED

    logsContainer?.let { box ->
      box.removeAllViews()
      logs.takeLast(4).forEach { entry ->
        val lineView =
          TextView(context).apply {
            text = "[${entry.timestamp}] ${entry.message}"
            textSize = 10f
            typeface = Typeface.MONOSPACE
            maxLines = 2
            setTextColor(
              when (entry.level) {
                com.example.data.model.LogLevel.ERROR -> Color.parseColor("#FCA5A5")
                com.example.data.model.LogLevel.WARN -> Color.parseColor("#FCD34D")
                com.example.data.model.LogLevel.INFO -> Color.parseColor("#D1D5DB")
              }
            )
          }
        box.addView(lineView)
      }
    }
  }

  fun hide() {
    observeJob?.cancel()
    observeJob = null
    rootView?.let { view ->
      runCatching { windowManager.removeView(view) }
    }
    rootView = null
    layoutParams = null
    stateHolder.update { it.copy(isOverlayVisible = false) }
  }
}
