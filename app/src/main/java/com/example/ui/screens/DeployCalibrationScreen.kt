package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.data.model.BotConfig
import com.example.data.model.DeployPoint
import kotlin.math.roundToInt

@Composable
fun DeployCalibrationScreen(
  config: BotConfig,
  onSavePoints: (List<DeployPoint>, Float, Float) -> Unit,
  onLaunchOverlayPicker: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  val points = remember(config.deployPoints) { mutableStateListOf<DeployPoint>().apply { addAll(config.deployPoints) } }
  var troopSlotX by remember(config.troopSlotXRatio) { mutableStateOf(config.troopSlotXRatio) }
  var troopSlotY by remember(config.troopSlotYRatio) { mutableStateOf(config.troopSlotYRatio) }
  var placeTroopSlotMode by remember { mutableStateOf(false) }

  val goldColor = MaterialTheme.colorScheme.primary
  val magentaColor = MaterialTheme.colorScheme.secondary
  val emeraldColor = MaterialTheme.colorScheme.tertiary
  val gridColor = MaterialTheme.colorScheme.outline
  val surfaceColor = MaterialTheme.colorScheme.surface
  val textColor = MaterialTheme.colorScheme.onSurface
  val textMeasurer: TextMeasurer = rememberTextMeasurer()
  val labelStyle = MaterialTheme.typography.labelSmall

  Box(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("calibrator_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
          Spacer(Modifier.width(4.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Deploy Coordinate Picker",
              style = MaterialTheme.typography.headlineMedium,
            )
            Text(
              text = "Tap the 16:9 village grid or pick live over the game",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = !placeTroopSlotMode,
            onClick = { placeTroopSlotMode = false },
            label = { Text("Add Drop Point") },
          )
          FilterChip(
            selected = placeTroopSlotMode,
            onClick = { placeTroopSlotMode = true },
            label = { Text("Set Troop Slot Bar") },
          )
        }
      }

      // Interactive 16:9 Landscape Tap Grid
      item {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .aspectRatio(16f / 9f)
              .clip(MaterialTheme.shapes.medium)
              .border(1.5.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
              .pointerInput(placeTroopSlotMode) {
                detectTapGestures { offset ->
                  val nx = (offset.x / size.width.toFloat()).coerceIn(0.03f, 0.97f)
                  val ny = (offset.y / size.height.toFloat()).coerceIn(0.05f, 0.95f)
                  if (placeTroopSlotMode) {
                    troopSlotX = nx
                    troopSlotY = ny
                  } else {
                    val nextId = (points.maxOfOrNull { it.id } ?: 0) + 1
                    points.add(DeployPoint(nextId, nx, ny, "Drop #$nextId"))
                  }
                }
              }
              .testTag("calibrator_tap_canvas")
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(color = surfaceColor)

            // Draw tactical grid lines
            for (i in 1..5) {
              val x = size.width * (i / 6f)
              drawLine(gridColor.copy(alpha = 0.35f), Offset(x, 0f), Offset(x, size.height), 1.5f)
            }
            for (j in 1..3) {
              val y = size.height * (j / 4f)
              drawLine(gridColor.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), 1.5f)
            }

            // Draw Troop Slot marker
            val slotCenter = Offset(size.width * troopSlotX, size.height * troopSlotY)
            drawCircle(color = emeraldColor.copy(alpha = 0.35f), radius = 22f, center = slotCenter)
            drawCircle(
              color = emeraldColor,
              radius = 22f,
              center = slotCenter,
              style = Stroke(width = 3f),
            )
            drawText(
              textMeasurer = textMeasurer,
              text = "TROOP",
              topLeft = Offset((slotCenter.x - 24f).coerceAtLeast(4f), (slotCenter.y - 36f).coerceAtLeast(4f)),
              style = labelStyle.copy(color = emeraldColor),
            )

            // Draw Deploy Points
            points.forEachIndexed { idx, pt ->
              val c = Offset(size.width * pt.xRatio, size.height * pt.yRatio)
              drawCircle(color = goldColor.copy(alpha = 0.3f), radius = 22f, center = c)
              drawCircle(color = magentaColor, radius = 24f, center = c, style = Stroke(width = 3.5f))
              drawText(
                textMeasurer = textMeasurer,
                text = "#${idx + 1}",
                topLeft = Offset(c.x - 10f, c.y - 9f),
                style = labelStyle.copy(color = textColor),
              )
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onLaunchOverlayPicker,
            modifier = Modifier.weight(1f).testTag("calibrator_live_overlay_button"),
          ) {
            Icon(Icons.Filled.Layers, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Pick Over Game")
          }
          OutlinedButton(
            onClick = {
              points.clear()
              points.addAll(BotConfig().deployPoints)
            },
            modifier = Modifier.testTag("calibrator_reset_button"),
          ) {
            Icon(Icons.Filled.Restore, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text("Reset")
          }
          Button(
            onClick = {
              onSavePoints(points.toList(), troopSlotX, troopSlotY)
              onBack()
            },
            modifier = Modifier.weight(1f).testTag("calibrator_save_button"),
          ) {
            Icon(Icons.Filled.Save, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Save")
          }
        }
      }

      itemsIndexed(points) { index, pt ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = MaterialTheme.shapes.small,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "#${index + 1}  ${pt.label}",
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = "(${(pt.xRatio * 100).roundToInt()}%, ${(pt.yRatio * 100).roundToInt()}%)",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            IconButton(
              onClick = { points.removeAt(index) },
              modifier = Modifier.testTag("delete_point_$index"),
            ) {
              Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "Remove point",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }
    }
  }
}
