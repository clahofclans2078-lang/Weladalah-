package com.example.engine

import android.graphics.Bitmap
import com.example.data.model.BotConfig
import com.example.data.model.BotPhase
import com.example.data.model.GameButtonTemplate
import com.example.logging.FileLogger
import com.example.service.BotAccessibilityService
import com.example.vision.LootOcrReader
import com.example.vision.TemplateMatcher
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FarmingBotEngine(
  private val stateHolder: BotStateHolder,
  private val configFlow: StateFlow<BotConfig>,
  private val templateMatcher: TemplateMatcher,
  private val lootOcrReader: LootOcrReader,
  private val fileLogger: FileLogger,
  private val captureScreenFrame: suspend () -> Bitmap?,
  private val onSafetyAutoStop: (reason: String) -> Unit,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var loopJob: Job? = null

  @Volatile private var lastRecognizedTimeMs: Long = 0L

  fun start() {
    if (loopJob?.isActive == true) {
      resume()
      return
    }

    val battery = stateHolder.state.value.batteryPercent
    if (battery < MIN_BATTERY_PERCENT) {
      val reason = "Battery too low ($battery%). Minimum 15% required."
      fileLogger.error(reason)
      stateHolder.update { it.copy(phase = BotPhase.ERROR, isBotActive = false, stopReason = reason) }
      onSafetyAutoStop(reason)
      return
    }

    if (BotAccessibilityService.instance == null) {
      val reason = "AccessibilityService is not enabled."
      fileLogger.error(reason)
      stateHolder.update { it.copy(phase = BotPhase.ERROR, isBotActive = false, stopReason = reason) }
      onSafetyAutoStop(reason)
      return
    }

    templateMatcher.initialize()
    lastRecognizedTimeMs = System.currentTimeMillis()
    stateHolder.update {
      it.copy(
        phase = BotPhase.DETECTING_HOME,
        isBotActive = true,
        isPaused = false,
        cyclesCompleted = 0,
        basesSkipped = 0,
        attacksLaunched = 0,
        stopReason = null,
      )
    }
    fileLogger.info("Bot started. Target: Gold>=${configFlow.value.minGold}, Elixir>=${configFlow.value.minElixir}")

    loopJob = scope.launch { runLoop() }
  }

  fun pause() {
    if (!stateHolder.state.value.isBotActive) return
    stateHolder.update { it.copy(isPaused = true, phase = BotPhase.PAUSED) }
    fileLogger.info("Bot paused by user.")
  }

  fun resume() {
    if (!stateHolder.state.value.isBotActive) return
    lastRecognizedTimeMs = System.currentTimeMillis()
    stateHolder.update { it.copy(isPaused = false, phase = BotPhase.DETECTING_HOME) }
    fileLogger.info("Bot resumed.")
  }

  fun stop(reason: String? = null) {
    loopJob?.cancel()
    loopJob = null
    stateHolder.update {
      it.copy(
        isBotActive = false,
        isPaused = false,
        battleCountdownSec = 0,
        phase = if (reason != null) BotPhase.ERROR else BotPhase.STOPPED,
        stopReason = reason,
      )
    }
    if (reason != null) {
      fileLogger.error("Bot auto-stopped: $reason")
    } else {
      fileLogger.info("Bot stopped.")
    }
  }

  private suspend fun runLoop() {
    while (scope.isActive && stateHolder.state.value.isBotActive) {
      val config = configFlow.value

      // 1. Check Pause
      if (stateHolder.state.value.isPaused) {
        delay(400L)
        lastRecognizedTimeMs = System.currentTimeMillis()
        continue
      }

      // 2. Check Battery < 15%
      val battery = stateHolder.state.value.batteryPercent
      if (battery < MIN_BATTERY_PERCENT) {
        val reason = "Auto-stop: Battery dropped below 15% ($battery%)."
        stop(reason)
        onSafetyAutoStop(reason)
        break
      }

      // 3. Check Max Cycles
      if (stateHolder.state.value.cyclesCompleted >= config.maxCycles) {
        fileLogger.info("Completed all ${config.maxCycles} farming cycles.")
        stop(null)
        break
      }

      // 4. Check Accessibility Service
      val accessibility = BotAccessibilityService.instance
      if (accessibility == null) {
        val reason = "Auto-stop: AccessibilityService disconnected."
        stop(reason)
        onSafetyAutoStop(reason)
        break
      }

      // 5. Capture Frame
      val frame = captureScreenFrame()
      if (frame == null) {
        checkWatchdogAndDelay(config)
        continue
      }

      try {
        val detected =
          templateMatcher.detectAnyScreenTemplate(
            screenBitmap = frame,
            threshold = config.matchThreshold,
            referenceWidth = config.referenceWidth,
            referenceHeight = config.referenceHeight,
          )

        if (detected == null) {
          stateHolder.update { it.copy(lastMatchInfo = "Unrecognized screen") }
          checkWatchdogAndDelay(config)
          continue
        }

        lastRecognizedTimeMs = System.currentTimeMillis()
        stateHolder.update {
          it.copy(
            lastMatchInfo = "${detected.template.displayName} (${(detected.confidence * 100).roundToInt()}%)"
          )
        }

        val jitterPx = if (config.enableJitter) config.jitterPositionPx else 0

        when (detected.template) {
          GameButtonTemplate.ATTACK -> {
            stateHolder.setPhase(BotPhase.OPENING_ATTACK)
            fileLogger.info("Home detected -> Tapping Attack")
            accessibility.performTap(detected.centerX, detected.centerY, jitterPx)
            waitWithJitter(config)
          }

          GameButtonTemplate.FIND_MATCH -> {
            stateHolder.setPhase(BotPhase.SEARCHING_MATCH)
            fileLogger.info("Matchmaking menu -> Tapping Find a Match")
            accessibility.performTap(detected.centerX, detected.centerY, jitterPx)
            delay(3000L)
          }

          GameButtonTemplate.NEXT -> {
            stateHolder.setPhase(BotPhase.CHECKING_LOOT)
            val loot = lootOcrReader.readLoot(frame)
            stateHolder.updateLoot(loot)
            val gold = loot.gold ?: 0L
            val elixir = loot.elixir ?: 0L
            fileLogger.info("Loot read -> Gold: $gold | Elixir: $elixir")

            if (gold >= config.minGold && elixir >= config.minElixir) {
              fileLogger.info("Loot meets threshold! Deploying ${config.troopCount} troops...")
              executeAttackSequence(accessibility, frame.width, frame.height, config)
            } else {
              stateHolder.update { it.copy(basesSkipped = it.basesSkipped + 1) }
              fileLogger.info("Loot too low -> Skipping base (Next)")
              accessibility.performTap(detected.centerX, detected.centerY, jitterPx)
              delay(2200L)
            }
          }

          GameButtonTemplate.END_BATTLE -> {
            stateHolder.setPhase(BotPhase.ENDING_BATTLE)
            fileLogger.info("Tapping End Battle")
            accessibility.performTap(detected.centerX, detected.centerY, jitterPx)
            waitWithJitter(config)
          }

          GameButtonTemplate.OKAY_CONFIRM -> {
            stateHolder.setPhase(BotPhase.ENDING_BATTLE)
            fileLogger.info("Confirming End Battle (Okay)")
            accessibility.performTap(detected.centerX, detected.centerY, jitterPx)
            waitWithJitter(config)
          }

          GameButtonTemplate.RETURN_HOME -> {
            stateHolder.setPhase(BotPhase.RETURNING_HOME)
            val newCycles = stateHolder.state.value.cyclesCompleted + 1
            stateHolder.update { it.copy(cyclesCompleted = newCycles) }
            fileLogger.info("Battle finished. Returning Home (Cycle $newCycles/${config.maxCycles})")
            accessibility.performTap(detected.centerX, detected.centerY, jitterPx)
            delay(3200L)
            stateHolder.setPhase(BotPhase.DETECTING_HOME)
          }
        }
      } finally {
        frame.recycle()
      }
    }
  }

  private suspend fun executeAttackSequence(
    accessibility: BotAccessibilityService,
    screenWidth: Int,
    screenHeight: Int,
    config: BotConfig,
  ) {
    stateHolder.setPhase(BotPhase.DEPLOYING_TROOPS)
    val jitterPx = if (config.enableJitter) config.jitterPositionPx else 0

    // Select troop slot on bottom bar
    val slotX = screenWidth * config.troopSlotXRatio
    val slotY = screenHeight * config.troopSlotYRatio
    accessibility.performTap(slotX, slotY, jitterPx)
    delay(250L)

    val points = config.deployPoints
    if (points.isEmpty()) {
      fileLogger.warn("No deploy points configured! Dropping at center.")
      accessibility.performTap(screenWidth * 0.5f, screenHeight * 0.5f, jitterPx)
    } else {
      for (i in 0 until config.troopCount) {
        if (!scope.isActive || !stateHolder.state.value.isBotActive || stateHolder.state.value.isPaused) break
        val pt = points[i % points.size]
        val tapX = screenWidth * pt.xRatio
        val tapY = screenHeight * pt.yRatio
        accessibility.performTap(tapX, tapY, jitterPx, durationMs = 40L)
        val dropDelay = if (config.enableJitter) Random.nextLong(65L, 145L) else 95L
        delay(dropDelay)
      }
    }

    stateHolder.update { it.copy(attacksLaunched = it.attacksLaunched + 1, phase = BotPhase.WAITING_BATTLE) }
    fileLogger.info("All troops deployed. Waiting ${config.battleWaitSeconds}s...")

    for (sec in config.battleWaitSeconds downTo 1) {
      if (!scope.isActive || !stateHolder.state.value.isBotActive) return
      while (stateHolder.state.value.isPaused) delay(300L)
      stateHolder.update { it.copy(battleCountdownSec = sec) }
      delay(1000L)
    }
    stateHolder.update { it.copy(battleCountdownSec = 0) }
    lastRecognizedTimeMs = System.currentTimeMillis()

    // Try tapping End Battle directly after countdown
    val frame = captureScreenFrame()
    if (frame != null) {
      try {
        val endBtn =
          templateMatcher.findTemplate(
            frame,
            GameButtonTemplate.END_BATTLE,
            config.matchThreshold,
            config.referenceWidth,
            config.referenceHeight,
          )
        if (endBtn != null) {
          stateHolder.setPhase(BotPhase.ENDING_BATTLE)
          accessibility.performTap(endBtn.centerX, endBtn.centerY, jitterPx)
          waitWithJitter(config)
        }
      } finally {
        frame.recycle()
      }
    }
  }

  private suspend fun checkWatchdogAndDelay(config: BotConfig) {
    val elapsed = System.currentTimeMillis() - lastRecognizedTimeMs
    if (elapsed >= UNRECOGNIZED_TIMEOUT_MS) {
      val reason = "Screen unrecognized for 30 seconds. Bot stopped for safety."
      stop(reason)
      onSafetyAutoStop(reason)
      return
    }
    delay(1000L)
  }

  private suspend fun waitWithJitter(config: BotConfig) {
    val jitter =
      if (config.enableJitter && config.jitterDelayMs > 0L) {
        Random.nextLong(-config.jitterDelayMs, config.jitterDelayMs + 1L)
      } else {
        0L
      }
    val waitMs = (config.actionDelayMs + jitter).coerceAtLeast(350L)
    delay(waitMs)
  }

  companion object {
    private const val UNRECOGNIZED_TIMEOUT_MS = 30_000L
    private const val MIN_BATTERY_PERCENT = 15
  }
}
