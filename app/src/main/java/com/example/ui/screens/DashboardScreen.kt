package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BotConfig
import com.example.data.model.BotRuntimeState
import com.example.data.model.LogEntry
import com.example.data.model.LogLevel
import com.example.data.model.PermissionHealth
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DashboardScreen(
  config: BotConfig,
  runtimeState: BotRuntimeState,
  permissions: PermissionHealth,
  recentLogs: List<LogEntry>,
  isOpenCvReady: Boolean,
  onLaunchOverlayAndCapture: () -> Unit,
  onStopService: () -> Unit,
  onOpenOnboarding: () -> Unit,
  onOpenCalibrator: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val numberFormat = NumberFormat.getIntegerInstance(Locale.US)

  Box(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Tactical Hero Banner
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Box(modifier = Modifier.fillMaxWidth().height(168.dp)) {
            Image(
              painter = painterResource(id = R.drawable.img_hero_banner_1796788643795),
              contentDescription = "Tactical Command Header",
              modifier = Modifier.fillMaxSize(),
              contentScale = ContentScale.Crop,
            )
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      listOf(
                        Color.Black.copy(alpha = 0.25f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                      )
                    )
                  )
            )
            Column(
              modifier = Modifier.fillMaxSize().padding(16.dp),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  color =
                    if (runtimeState.isServiceRunning) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(50),
                ) {
                  Text(
                    text = runtimeState.phase.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color =
                      if (runtimeState.isServiceRunning) MaterialTheme.colorScheme.tertiary
                      else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                  )
                }

                Surface(
                  color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                  shape = RoundedCornerShape(50),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.BatteryChargingFull,
                      contentDescription = "Battery",
                      tint =
                        if (runtimeState.batteryPercent < 15) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.tertiary,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                      text = "${runtimeState.batteryPercent}%",
                      style = MaterialTheme.typography.labelSmall,
                    )
                  }
                }
              }

              Column {
                Text(
                  text = "ClashFarmer Command",
                  style = MaterialTheme.typography.headlineMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    if (isOpenCvReady) "OpenCV 4.10 & ML Kit OCR Ready • ${runtimeState.lastMatchInfo}"
                    else "Initializing vision engine...",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // Auto-stop alert banner if present
      if (!runtimeState.stopReason.isNullOrBlank()) {
        item {
          Card(
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            shape = MaterialTheme.shapes.medium,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = "Auto-stop Alert",
                tint = MaterialTheme.colorScheme.error,
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = runtimeState.stopReason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }
      }

      // Permission readiness banner if missing core permissions
      if (!permissions.isCoreReady) {
        item {
          Card(
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = MaterialTheme.shapes.medium,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Permissions Incomplete",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Accessibility & Overlay are needed before launching the overlay.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              TextButton(
                onClick = onOpenOnboarding,
                modifier = Modifier.testTag("dashboard_fix_permissions_button"),
              ) {
                Text("Setup")
              }
            }
          }
        }
      }

      // Primary Launch Overlay & Capture CTA
      item {
        if (!runtimeState.isServiceRunning) {
          Button(
            onClick = onLaunchOverlayAndCapture,
            modifier =
              Modifier.fillMaxWidth().height(56.dp).testTag("launch_overlay_button"),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
          ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Launch Floating Overlay & Capture",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        } else {
          Button(
            onClick = onStopService,
            modifier =
              Modifier.fillMaxWidth().height(56.dp).testTag("stop_overlay_button"),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              ),
          ) {
            Icon(Icons.Filled.Stop, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Stop Overlay & Screen Capture",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      // Quick Permission Status Chips
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          StatusChip(
            label = "Gestures",
            ok = permissions.accessibilityEnabled,
            onClick = onOpenOnboarding,
            modifier = Modifier.weight(1f),
          )
          StatusChip(
            label = "Overlay",
            ok = permissions.overlayEnabled,
            onClick = onOpenOnboarding,
            modifier = Modifier.weight(1f),
          )
          StatusChip(
            label = "Capture",
            ok = permissions.mediaProjectionActive,
            onClick = onLaunchOverlayAndCapture,
            modifier = Modifier.weight(1f),
          )
        }
      }

      // 2x2 Telemetry Cards
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          TelemetryTile(
            title = "Cycles",
            value = "${runtimeState.cyclesCompleted}/${config.maxCycles}",
            accent = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
          )
          TelemetryTile(
            title = "Skipped / Raids",
            value = "${runtimeState.basesSkipped} / ${runtimeState.attacksLaunched}",
            accent = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          TelemetryTile(
            title = "Last Gold",
            value = runtimeState.lastLoot?.gold?.let { numberFormat.format(it) } ?: "--",
            accent = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
          )
          TelemetryTile(
            title = "Last Elixir",
            value = runtimeState.lastLoot?.elixir?.let { numberFormat.format(it) } ?: "--",
            accent = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
          )
        }
      }

      // Active Strategy Summary Card
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = MaterialTheme.shapes.medium,
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Active Farming Profile",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              TextButton(
                onClick = onOpenCalibrator,
                modifier = Modifier.testTag("dashboard_calibrate_button"),
              ) {
                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Drop Points (${config.deployPoints.size})")
              }
            }
            Spacer(Modifier.height(6.dp))
            Text(
              text =
                "Min Loot: ${numberFormat.format(config.minGold)} Gold • ${numberFormat.format(config.minElixir)} Elixir",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text =
                "Troops: ${config.troopCount} • Battle Wait: ${config.battleWaitSeconds}s • Jitter: ${if (config.enableJitter) "ON" else "OFF"}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Live Recent Activity Log Preview
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = MaterialTheme.shapes.medium,
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.Visibility,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = "Recent Telemetry",
                style = MaterialTheme.typography.titleMedium,
              )
            }
            Spacer(Modifier.height(10.dp))
            if (recentLogs.isEmpty()) {
              Text(
                text = "No activity yet. Launch the overlay and tap Start over Clash of Clans.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              recentLogs.takeLast(5).reversed().forEach { entry ->
                val color =
                  when (entry.level) {
                    LogLevel.ERROR -> MaterialTheme.colorScheme.error
                    LogLevel.WARN -> MaterialTheme.colorScheme.primary
                    LogLevel.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                  }
                Text(
                  text = "[${entry.timestamp}] ${entry.message}",
                  style = MaterialTheme.typography.labelSmall,
                  color = color,
                  modifier = Modifier.padding(vertical = 2.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StatusChip(
  label: String,
  ok: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AssistChip(
    onClick = onClick,
    modifier = modifier,
    leadingIcon = {
      Icon(
        imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Layers,
        contentDescription = label,
        tint =
          if (ok) MaterialTheme.colorScheme.tertiary
          else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
      )
    },
    label = {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
      )
    },
  )
}

@Composable
private fun TelemetryTile(
  title: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(4.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        color = accent,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}
