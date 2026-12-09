package com.example.data.model

enum class BotPhase(val label: String) {
  IDLE("Idle"),
  READY("Overlay Ready"),
  DETECTING_HOME("Scanning Home"),
  OPENING_ATTACK("Opening Attack"),
  SEARCHING_MATCH("Finding Match"),
  CHECKING_LOOT("Reading Loot"),
  DEPLOYING_TROOPS("Deploying Troops"),
  WAITING_BATTLE("Battle Active"),
  ENDING_BATTLE("Ending Battle"),
  RETURNING_HOME("Returning Home"),
  PAUSED("Paused"),
  STOPPED("Stopped"),
  ERROR("Auto-Stopped"),
}

data class LootReading(
  val gold: Long? = null,
  val elixir: Long? = null,
  val rawText: String = "",
  val timestampMs: Long = 0L,
)

enum class LogLevel {
  INFO,
  WARN,
  ERROR,
}

data class LogEntry(
  val id: Long,
  val timestamp: String,
  val level: LogLevel,
  val message: String,
)

data class PermissionHealth(
  val accessibilityEnabled: Boolean = false,
  val overlayEnabled: Boolean = false,
  val notificationEnabled: Boolean = false,
  val mediaProjectionActive: Boolean = false,
) {
  val isCoreReady: Boolean
    get() = accessibilityEnabled && overlayEnabled
}

data class TemplateAssetInfo(
  val template: GameButtonTemplate,
  val isLoaded: Boolean,
  val widthPx: Int,
  val heightPx: Int,
)

data class BotRuntimeState(
  val phase: BotPhase = BotPhase.IDLE,
  val isServiceRunning: Boolean = false,
  val isOverlayVisible: Boolean = false,
  val isBotActive: Boolean = false,
  val isPaused: Boolean = false,
  val cyclesCompleted: Int = 0,
  val basesSkipped: Int = 0,
  val attacksLaunched: Int = 0,
  val battleCountdownSec: Int = 0,
  val lastLoot: LootReading? = null,
  val batteryPercent: Int = 100,
  val stopReason: String? = null,
  val lastMatchInfo: String = "No frame scanned yet",
)
