package com.example.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.ClashFarmerApp
import com.example.MainActivity
import com.example.R
import com.example.data.model.BotPhase
import com.example.engine.FarmingBotEngine
import com.example.overlay.FloatingOverlayManager
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BotForegroundService : Service() {

  private var mediaProjection: MediaProjection? = null
  private var virtualDisplay: VirtualDisplay? = null
  private var imageReader: ImageReader? = null
  private var captureThread: HandlerThread? = null
  private var captureHandler: Handler? = null
  private var currentWidth = 0
  private var currentHeight = 0
  private var currentDensityDpi = 320

  private lateinit var botEngine: FarmingBotEngine
  private lateinit var overlayManager: FloatingOverlayManager

  private val batteryReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (level >= 0 && scale > 0) {
          val pct = (level * 100) / scale
          appContainer.stateHolder.setBattery(pct)
          if (pct < 15 && appContainer.stateHolder.state.value.isBotActive) {
            val reason = "Auto-stop: Battery dropped below 15% ($pct%)."
            botEngine.stop(reason)
            postAlertNotification(reason)
          }
        }
      }
    }

  private val appContainer
    get() = (application as ClashFarmerApp).container

  override fun onCreate() {
    super.onCreate()
    createNotificationChannels()
    registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    readInitialBattery()

    captureThread = HandlerThread("ClashCaptureThread").apply { start() }
    captureHandler = Handler(captureThread!!.looper)

    botEngine =
      FarmingBotEngine(
        stateHolder = appContainer.stateHolder,
        configFlow = appContainer.configStateFlow,
        templateMatcher = appContainer.templateMatcher,
        lootOcrReader = appContainer.lootOcrReader,
        fileLogger = appContainer.fileLogger,
        captureScreenFrame = { captureLatestBitmap() },
        onSafetyAutoStop = { reason -> postAlertNotification(reason) },
      )

    overlayManager =
      FloatingOverlayManager(
        context = this,
        stateHolder = appContainer.stateHolder,
        fileLogger = appContainer.fileLogger,
        onStartClick = {
          botEngine.start()
          updateServiceNotification()
        },
        onPauseResumeClick = {
          if (appContainer.stateHolder.state.value.isPaused) {
            botEngine.resume()
          } else {
            botEngine.pause()
          }
          updateServiceNotification()
        },
        onStopClick = {
          botEngine.stop(null)
          updateServiceNotification()
        },
        onCloseOverlayClick = { stopSelfAndCleanup() },
      )
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_START_PROJECTION -> {
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val resultData: Intent? =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
          } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
          }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
          appContainer.fileLogger.error("MediaProjection permission denied or missing.")
          stopSelf()
          return START_NOT_STICKY
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          startForeground(
            NOTIFICATION_ID,
            buildServiceNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
          )
        } else {
          startForeground(NOTIFICATION_ID, buildServiceNotification())
        }

        setupMediaProjection(resultCode, resultData)
        appContainer.stateHolder.update {
          it.copy(isServiceRunning = true, phase = BotPhase.READY, stopReason = null)
        }
        overlayManager.show()
        appContainer.fileLogger.info("Foreground capture service & floating overlay active.")
      }

      ACTION_PAUSE_RESUME -> {
        if (appContainer.stateHolder.state.value.isPaused) {
          botEngine.resume()
        } else {
          botEngine.pause()
        }
        updateServiceNotification()
      }

      ACTION_STOP_SERVICE -> {
        stopSelfAndCleanup()
      }
    }
    return START_NOT_STICKY
  }

  private fun setupMediaProjection(resultCode: Int, data: Intent) {
    releaseProjection()
    val projectionMgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    val projection = projectionMgr.getMediaProjection(resultCode, data) ?: return

    projection.registerCallback(
      object : MediaProjection.Callback() {
        override fun onStop() {
          appContainer.fileLogger.warn("MediaProjection session stopped by system.")
          botEngine.stop("Screen capture session ended.")
          stopSelfAndCleanup()
        }
      },
      captureHandler,
    )

    mediaProjection = projection
    ensureVirtualDisplayMatchesCurrentScreen()
  }

  private fun getScreenDimensions(): Triple<Int, Int, Int> {
    val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    val densityDpi = resources.displayMetrics.densityDpi
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val bounds = wm.currentWindowMetrics.bounds
      Triple(bounds.width().coerceAtLeast(320), bounds.height().coerceAtLeast(320), densityDpi)
    } else {
      val dm = android.util.DisplayMetrics()
      @Suppress("DEPRECATION")
      wm.defaultDisplay.getRealMetrics(dm)
      Triple(dm.widthPixels.coerceAtLeast(320), dm.heightPixels.coerceAtLeast(320), dm.densityDpi)
    }
  }

  private fun ensureVirtualDisplayMatchesCurrentScreen() {
    val projection = mediaProjection ?: return
    val (width, height, dpi) = getScreenDimensions()
    if (width == currentWidth && height == currentHeight && imageReader != null) return

    virtualDisplay?.release()
    imageReader?.close()

    currentWidth = width
    currentHeight = height
    currentDensityDpi = dpi

    val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
    imageReader = reader
    virtualDisplay =
      projection.createVirtualDisplay(
        "ClashFarmerDisplay",
        width,
        height,
        dpi,
        DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
        reader.surface,
        null,
        captureHandler,
      )
  }

  private suspend fun captureLatestBitmap(): Bitmap? =
    withContext(Dispatchers.Default) {
      ensureVirtualDisplayMatchesCurrentScreen()
      val reader = imageReader ?: return@withContext null
      val image = reader.acquireLatestImage() ?: return@withContext null
      try {
        val plane = image.planes.firstOrNull() ?: return@withContext null
        val buffer: ByteBuffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width

        val rawBitmap =
          Bitmap.createBitmap(
            image.width + rowPadding / pixelStride,
            image.height,
            Bitmap.Config.ARGB_8888,
          )
        rawBitmap.copyPixelsFromBuffer(buffer)
        if (rowPadding == 0) {
          rawBitmap
        } else {
          val cropped = Bitmap.createBitmap(rawBitmap, 0, 0, image.width, image.height)
          rawBitmap.recycle()
          cropped
        }
      } catch (e: Exception) {
        appContainer.fileLogger.warn("Frame capture error: ${e.message}")
        null
      } finally {
        image.close()
      }
    }

  private fun readInitialBattery() {
    val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    if (pct in 0..100) {
      appContainer.stateHolder.setBattery(pct)
    }
  }

  private fun createNotificationChannels() {
    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val serviceChannel =
      NotificationChannel(
        CHANNEL_SERVICE,
        getString(R.string.notification_channel_service),
        NotificationManager.IMPORTANCE_LOW,
      )
    val alertChannel =
      NotificationChannel(
        CHANNEL_ALERTS,
        getString(R.string.notification_channel_alerts),
        NotificationManager.IMPORTANCE_HIGH,
      )
    nm.createNotificationChannel(serviceChannel)
    nm.createNotificationChannel(alertChannel)
  }

  private fun buildServiceNotification(): Notification {
    val openAppIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val pauseResumeIntent =
      PendingIntent.getService(
        this,
        1,
        Intent(this, BotForegroundService::class.java).apply { action = ACTION_PAUSE_RESUME },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val stopIntent =
      PendingIntent.getService(
        this,
        2,
        Intent(this, BotForegroundService::class.java).apply { action = ACTION_STOP_SERVICE },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )

    val state = appContainer.stateHolder.state.value
    val pauseLabel =
      if (state.isPaused) getString(R.string.action_resume) else getString(R.string.action_pause)

    return NotificationCompat.Builder(this, CHANNEL_SERVICE)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(getString(R.string.notification_running_title))
      .setContentText("State: ${state.phase.label} | Cycle ${state.cyclesCompleted}")
      .setContentIntent(openAppIntent)
      .setOngoing(true)
      .addAction(0, pauseLabel, pauseResumeIntent)
      .addAction(0, getString(R.string.action_stop), stopIntent)
      .build()
  }

  private fun updateServiceNotification() {
    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.notify(NOTIFICATION_ID, buildServiceNotification())
  }

  private fun postAlertNotification(reason: String) {
    val openIntent =
      PendingIntent.getActivity(
        this,
        10,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val notification =
      NotificationCompat.Builder(this, CHANNEL_ALERTS)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle("ClashFarmer Auto-Stopped")
        .setContentText(reason)
        .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(openIntent)
        .build()

    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.notify(ALERT_NOTIFICATION_ID, notification)
  }

  private fun releaseProjection() {
    virtualDisplay?.release()
    virtualDisplay = null
    imageReader?.close()
    imageReader = null
    mediaProjection?.stop()
    mediaProjection = null
    currentWidth = 0
    currentHeight = 0
  }

  private fun stopSelfAndCleanup() {
    botEngine.stop(null)
    overlayManager.hide()
    releaseProjection()
    appContainer.stateHolder.update {
      it.copy(isServiceRunning = false, isOverlayVisible = false, phase = BotPhase.IDLE)
    }
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  override fun onDestroy() {
    super.onDestroy()
    runCatching { unregisterReceiver(batteryReceiver) }
    botEngine.stop(null)
    overlayManager.hide()
    releaseProjection()
    captureThread?.quitSafely()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  companion object {
    const val ACTION_START_PROJECTION = "com.example.action.START_PROJECTION"
    const val ACTION_PAUSE_RESUME = "com.example.action.PAUSE_RESUME"
    const val ACTION_STOP_SERVICE = "com.example.action.STOP_SERVICE"
    const val EXTRA_RESULT_CODE = "extra_result_code"
    const val EXTRA_RESULT_DATA = "extra_result_data"

    private const val CHANNEL_SERVICE = "clash_farmer_service"
    private const val CHANNEL_ALERTS = "clash_farmer_alerts"
    private const val NOTIFICATION_ID = 1001
    private const val ALERT_NOTIFICATION_ID = 1002
  }
}
