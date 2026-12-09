package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BotConfig
import com.example.data.model.DeployPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.botDataStore: DataStore<Preferences> by preferencesDataStore(name = "clash_farmer_settings")

class SettingsRepository(private val context: Context) {

  private val json = Json { ignoreUnknownKeys = true }

  private object Keys {
    val MIN_GOLD = longPreferencesKey("min_gold")
    val MIN_ELIXIR = longPreferencesKey("min_elixir")
    val TROOP_COUNT = intPreferencesKey("troop_count")
    val TROOP_SLOT_X = floatPreferencesKey("troop_slot_x")
    val TROOP_SLOT_Y = floatPreferencesKey("troop_slot_y")
    val DEPLOY_POINTS_JSON = stringPreferencesKey("deploy_points_json")
    val ACTION_DELAY_MS = longPreferencesKey("action_delay_ms")
    val BATTLE_WAIT_SEC = intPreferencesKey("battle_wait_sec")
    val MAX_CYCLES = intPreferencesKey("max_cycles")
    val ENABLE_JITTER = booleanPreferencesKey("enable_jitter")
    val JITTER_DELAY_MS = longPreferencesKey("jitter_delay_ms")
    val JITTER_POSITION_PX = intPreferencesKey("jitter_position_px")
    val MATCH_THRESHOLD = floatPreferencesKey("match_threshold")
    val REF_WIDTH = intPreferencesKey("ref_width")
    val REF_HEIGHT = intPreferencesKey("ref_height")
    val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
  }

  val configFlow: Flow<BotConfig> =
    context.botDataStore.data.map { prefs ->
      val defaults = BotConfig()
      val deployJson = prefs[Keys.DEPLOY_POINTS_JSON]
      val parsedPoints =
        if (!deployJson.isNullOrBlank()) {
          runCatching { json.decodeFromString<List<DeployPoint>>(deployJson) }
            .getOrDefault(defaults.deployPoints)
        } else {
          defaults.deployPoints
        }

      BotConfig(
        minGold = prefs[Keys.MIN_GOLD] ?: defaults.minGold,
        minElixir = prefs[Keys.MIN_ELIXIR] ?: defaults.minElixir,
        troopCount = prefs[Keys.TROOP_COUNT] ?: defaults.troopCount,
        troopSlotXRatio = prefs[Keys.TROOP_SLOT_X] ?: defaults.troopSlotXRatio,
        troopSlotYRatio = prefs[Keys.TROOP_SLOT_Y] ?: defaults.troopSlotYRatio,
        deployPoints = parsedPoints,
        actionDelayMs = prefs[Keys.ACTION_DELAY_MS] ?: defaults.actionDelayMs,
        battleWaitSeconds = prefs[Keys.BATTLE_WAIT_SEC] ?: defaults.battleWaitSeconds,
        maxCycles = prefs[Keys.MAX_CYCLES] ?: defaults.maxCycles,
        enableJitter = prefs[Keys.ENABLE_JITTER] ?: defaults.enableJitter,
        jitterDelayMs = prefs[Keys.JITTER_DELAY_MS] ?: defaults.jitterDelayMs,
        jitterPositionPx = prefs[Keys.JITTER_POSITION_PX] ?: defaults.jitterPositionPx,
        matchThreshold = prefs[Keys.MATCH_THRESHOLD] ?: defaults.matchThreshold,
        referenceWidth = prefs[Keys.REF_WIDTH] ?: defaults.referenceWidth,
        referenceHeight = prefs[Keys.REF_HEIGHT] ?: defaults.referenceHeight,
        onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: defaults.onboardingCompleted,
      )
    }

  suspend fun updateConfig(transform: (BotConfig) -> BotConfig) {
    context.botDataStore.edit { prefs ->
      val defaults = BotConfig()
      val current =
        BotConfig(
          minGold = prefs[Keys.MIN_GOLD] ?: defaults.minGold,
          minElixir = prefs[Keys.MIN_ELIXIR] ?: defaults.minElixir,
          troopCount = prefs[Keys.TROOP_COUNT] ?: defaults.troopCount,
          troopSlotXRatio = prefs[Keys.TROOP_SLOT_X] ?: defaults.troopSlotXRatio,
          troopSlotYRatio = prefs[Keys.TROOP_SLOT_Y] ?: defaults.troopSlotYRatio,
          deployPoints =
            prefs[Keys.DEPLOY_POINTS_JSON]?.let {
              runCatching { json.decodeFromString<List<DeployPoint>>(it) }
                .getOrDefault(defaults.deployPoints)
            } ?: defaults.deployPoints,
          actionDelayMs = prefs[Keys.ACTION_DELAY_MS] ?: defaults.actionDelayMs,
          battleWaitSeconds = prefs[Keys.BATTLE_WAIT_SEC] ?: defaults.battleWaitSeconds,
          maxCycles = prefs[Keys.MAX_CYCLES] ?: defaults.maxCycles,
          enableJitter = prefs[Keys.ENABLE_JITTER] ?: defaults.enableJitter,
          jitterDelayMs = prefs[Keys.JITTER_DELAY_MS] ?: defaults.jitterDelayMs,
          jitterPositionPx = prefs[Keys.JITTER_POSITION_PX] ?: defaults.jitterPositionPx,
          matchThreshold = prefs[Keys.MATCH_THRESHOLD] ?: defaults.matchThreshold,
          referenceWidth = prefs[Keys.REF_WIDTH] ?: defaults.referenceWidth,
          referenceHeight = prefs[Keys.REF_HEIGHT] ?: defaults.referenceHeight,
          onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: defaults.onboardingCompleted,
        )
      val updated = transform(current)
      prefs[Keys.MIN_GOLD] = updated.minGold
      prefs[Keys.MIN_ELIXIR] = updated.minElixir
      prefs[Keys.TROOP_COUNT] = updated.troopCount
      prefs[Keys.TROOP_SLOT_X] = updated.troopSlotXRatio
      prefs[Keys.TROOP_SLOT_Y] = updated.troopSlotYRatio
      prefs[Keys.DEPLOY_POINTS_JSON] = json.encodeToString(updated.deployPoints)
      prefs[Keys.ACTION_DELAY_MS] = updated.actionDelayMs
      prefs[Keys.BATTLE_WAIT_SEC] = updated.battleWaitSeconds
      prefs[Keys.MAX_CYCLES] = updated.maxCycles
      prefs[Keys.ENABLE_JITTER] = updated.enableJitter
      prefs[Keys.JITTER_DELAY_MS] = updated.jitterDelayMs
      prefs[Keys.JITTER_POSITION_PX] = updated.jitterPositionPx
      prefs[Keys.MATCH_THRESHOLD] = updated.matchThreshold
      prefs[Keys.REF_WIDTH] = updated.referenceWidth
      prefs[Keys.REF_HEIGHT] = updated.referenceHeight
      prefs[Keys.ONBOARDING_DONE] = updated.onboardingCompleted
    }
  }

  suspend fun saveDeployPoints(points: List<DeployPoint>) {
    updateConfig { it.copy(deployPoints = points) }
  }

  suspend fun setOnboardingCompleted(completed: Boolean) {
    updateConfig { it.copy(onboardingCompleted = completed) }
  }
}
