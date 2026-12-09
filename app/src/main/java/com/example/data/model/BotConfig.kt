package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
data class DeployPoint(
  val id: Int,
  val xRatio: Float,
  val yRatio: Float,
  val label: String = "Drop #$id",
)

enum class GameButtonTemplate(val assetFileName: String, val displayName: String, val description: String) {
  ATTACK("btn_attack.png", "Attack", "Bottom-left Attack button on home village"),
  FIND_MATCH("btn_find_match.png", "Find a Match", "Find a Match button in multiplayer menu"),
  NEXT("btn_next.png", "Next (Skip)", "Next button while scouting enemy base"),
  END_BATTLE("btn_end_battle.png", "End Battle", "End Battle / Surrender button during raid"),
  OKAY_CONFIRM("btn_okay_confirm.png", "Confirm Okay", "Okay confirmation dialog when ending battle"),
  RETURN_HOME("btn_return_home.png", "Return Home", "Return Home button on post-battle summary"),
}

data class ResolutionPreset(val label: String, val width: Int, val height: Int) {
  companion object {
    val PRESETS =
      listOf(
        ResolutionPreset("1080p Landscape (1920x1080)", 1920, 1080),
        ResolutionPreset("720p Landscape (1280x720)", 1280, 720),
        ResolutionPreset("1600x720 Wide (20:9)", 1600, 720),
        ResolutionPreset("1440p Landscape (2560x1440)", 2560, 1440),
        ResolutionPreset("2400x1080 Wide (20:9)", 2400, 1080),
      )
  }
}

data class BotConfig(
  val minGold: Long = 350_000L,
  val minElixir: Long = 350_000L,
  val troopCount: Int = 40,
  val troopSlotXRatio: Float = 0.14f,
  val troopSlotYRatio: Float = 0.89f,
  val deployPoints: List<DeployPoint> =
    listOf(
      DeployPoint(1, 0.28f, 0.34f, "North-West"),
      DeployPoint(2, 0.72f, 0.34f, "North-East"),
      DeployPoint(3, 0.25f, 0.68f, "South-West"),
      DeployPoint(4, 0.75f, 0.68f, "South-East"),
    ),
  val actionDelayMs: Long = 1500L,
  val battleWaitSeconds: Int = 25,
  val maxCycles: Int = 10,
  val enableJitter: Boolean = true,
  val jitterDelayMs: Long = 350L,
  val jitterPositionPx: Int = 14,
  val matchThreshold: Float = 0.76f,
  val referenceWidth: Int = 1920,
  val referenceHeight: Int = 1080,
  val onboardingCompleted: Boolean = false,
)
