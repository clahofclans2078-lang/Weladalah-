package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BotConfig
import com.example.data.model.ResolutionPreset
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  config: BotConfig,
  onUpdateConfig: ((BotConfig) -> BotConfig) -> Unit,
  onOpenInAppCalibrator: () -> Unit,
  onLaunchOverlayPicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var goldInput by remember(config.minGold) { mutableStateOf(config.minGold.toString()) }
  var elixirInput by remember(config.minElixir) { mutableStateOf(config.minElixir.toString()) }

  Box(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Text(
          text = "Farming Configuration",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "Persisted automatically via Jetpack DataStore",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // 1. Loot Thresholds
      item {
        SettingsSectionCard(icon = Icons.Filled.Visibility, title = "Loot Thresholds") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedTextField(
              value = goldInput,
              onValueChange = { value ->
                val clean = value.filter { it.isDigit() }
                goldInput = clean
                clean.toLongOrNull()?.let { parsed ->
                  onUpdateConfig { it.copy(minGold = parsed) }
                }
              },
              label = { Text("Min Gold") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("settings_min_gold_input"),
            )
            OutlinedTextField(
              value = elixirInput,
              onValueChange = { value ->
                val clean = value.filter { it.isDigit() }
                elixirInput = clean
                clean.toLongOrNull()?.let { parsed ->
                  onUpdateConfig { it.copy(minElixir = parsed) }
                }
              },
              label = { Text("Min Elixir") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("settings_min_elixir_input"),
            )
          }
          Spacer(Modifier.height(10.dp))
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(150_000L, 300_000L, 500_000L, 800_000L).forEach { preset ->
              FilterChip(
                selected = config.minGold == preset && config.minElixir == preset,
                onClick = {
                  onUpdateConfig { it.copy(minGold = preset, minElixir = preset) }
                },
                label = { Text("${preset / 1000}k") },
              )
            }
          }
        }
      }

      // 2. Troop & Deploy Points
      item {
        SettingsSectionCard(icon = Icons.Filled.GpsFixed, title = "Troops & Deploy Points") {
          SliderSettingRow(
            label = "Troop Count per Raid",
            valueLabel = "${config.troopCount} troops",
            value = config.troopCount.toFloat(),
            range = 5f..120f,
            testTag = "settings_troop_count_slider",
            onValueChange = { v -> onUpdateConfig { it.copy(troopCount = v.roundToInt()) } },
          )

          SliderSettingRow(
            label = "Wait Before End Battle",
            valueLabel = "${config.battleWaitSeconds}s",
            value = config.battleWaitSeconds.toFloat(),
            range = 5f..90f,
            testTag = "settings_battle_wait_slider",
            onValueChange = { v -> onUpdateConfig { it.copy(battleWaitSeconds = v.roundToInt()) } },
          )

          Spacer(Modifier.height(6.dp))
          Text(
            text = "Configured Drop Points: ${config.deployPoints.size}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = onOpenInAppCalibrator,
              modifier = Modifier.weight(1f).testTag("settings_inapp_picker_button"),
            ) {
              Text("Tap Canvas")
            }
            OutlinedButton(
              onClick = onLaunchOverlayPicker,
              modifier = Modifier.weight(1f).testTag("settings_overlay_picker_button"),
            ) {
              Icon(Icons.Filled.Layers, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("Over Game")
            }
          }
        }
      }

      // 3. Timing & Cycles
      item {
        SettingsSectionCard(icon = Icons.Filled.Timer, title = "Timing & Cycles") {
          SliderSettingRow(
            label = "Action Delay",
            valueLabel = "${config.actionDelayMs} ms",
            value = config.actionDelayMs.toFloat(),
            range = 500f..4000f,
            testTag = "settings_action_delay_slider",
            onValueChange = { v ->
              val rounded = ((v / 100f).roundToInt() * 100L)
              onUpdateConfig { it.copy(actionDelayMs = rounded) }
            },
          )
          SliderSettingRow(
            label = "Max Cycles",
            valueLabel = "${config.maxCycles} cycles",
            value = config.maxCycles.toFloat(),
            range = 1f..50f,
            testTag = "settings_max_cycles_slider",
            onValueChange = { v -> onUpdateConfig { it.copy(maxCycles = v.roundToInt()) } },
          )
        }
      }

      // 4. Random Jitter
      item {
        SettingsSectionCard(icon = Icons.Filled.Shuffle, title = "Humanized Random Jitter") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Enable Random Jitter",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "Randomizes tap coordinates & action timing",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = config.enableJitter,
              onCheckedChange = { enabled -> onUpdateConfig { it.copy(enableJitter = enabled) } },
              modifier = Modifier.testTag("settings_jitter_switch"),
            )
          }

          if (config.enableJitter) {
            Spacer(Modifier.height(10.dp))
            SliderSettingRow(
              label = "Delay Variance",
              valueLabel = "±${config.jitterDelayMs} ms",
              value = config.jitterDelayMs.toFloat(),
              range = 50f..1000f,
              testTag = "settings_jitter_delay_slider",
              onValueChange = { v ->
                onUpdateConfig { it.copy(jitterDelayMs = (v / 50f).roundToInt() * 50L) }
              },
            )
            SliderSettingRow(
              label = "Position Radius",
              valueLabel = "±${config.jitterPositionPx} px",
              value = config.jitterPositionPx.toFloat(),
              range = 2f..36f,
              testTag = "settings_jitter_pos_slider",
              onValueChange = { v -> onUpdateConfig { it.copy(jitterPositionPx = v.roundToInt()) } },
            )
          }
        }
      }

      // 5. OpenCV Vision Scaling
      item {
        SettingsSectionCard(icon = Icons.Filled.Visibility, title = "OpenCV Vision Calibration") {
          SliderSettingRow(
            label = "Match Confidence Threshold",
            valueLabel = "${(config.matchThreshold * 100).roundToInt()}%",
            value = config.matchThreshold,
            range = 0.60f..0.92f,
            testTag = "settings_match_threshold_slider",
            onValueChange = { v -> onUpdateConfig { it.copy(matchThreshold = v) } },
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text = "Template Reference Resolution",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(6.dp))
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ResolutionPreset.PRESETS.forEach { preset ->
              FilterChip(
                selected =
                  config.referenceWidth == preset.width && config.referenceHeight == preset.height,
                onClick = {
                  onUpdateConfig {
                    it.copy(referenceWidth = preset.width, referenceHeight = preset.height)
                  }
                },
                label = { Text("${preset.width}x${preset.height}") },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsSectionCard(
  icon: ImageVector,
  title: String,
  content: @Composable () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Spacer(Modifier.height(12.dp))
      content()
    }
  }
}

@Composable
private fun SliderSettingRow(
  label: String,
  valueLabel: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  testTag: String,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(text = label, style = MaterialTheme.typography.bodyMedium)
      Text(
        text = valueLabel,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      modifier = Modifier.testTag(testTag),
    )
  }
}
