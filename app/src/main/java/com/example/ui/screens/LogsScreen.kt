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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.model.LogEntry
import com.example.data.model.LogLevel
import com.example.data.model.TemplateAssetInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogsScreen(
  logs: List<LogEntry>,
  logFilePath: String,
  templateInfos: List<TemplateAssetInfo>,
  onClearLogs: () -> Unit,
  onExportLogsText: () -> String,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var selectedLevel by remember { mutableStateOf<LogLevel?>(null) }
  val clipboard = LocalClipboardManager.current

  val filteredLogs =
    remember(logs, selectedLevel) {
      val base = if (selectedLevel == null) logs else logs.filter { it.level == selectedLevel }
      base.reversed()
    }

  Box(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Diagnostics & Templates",
          style = MaterialTheme.typography.headlineMedium,
        )
        if (selectedTab == 0) {
          Row {
            IconButton(
              onClick = { clipboard.setText(AnnotatedString(onExportLogsText())) },
              modifier = Modifier.testTag("logs_copy_button"),
            ) {
              Icon(Icons.Filled.ContentCopy, contentDescription = "Copy all logs")
            }
            IconButton(
              onClick = onClearLogs,
              modifier = Modifier.testTag("logs_clear_button"),
            ) {
              Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear logs")
            }
          }
        }
      }

      Spacer(Modifier.height(10.dp))

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          shape = SegmentedButtonDefaults.itemShape(0, 2),
          modifier = Modifier.testTag("logs_tab_session"),
        ) {
          Text("Session Logs")
        }
        SegmentedButton(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          shape = SegmentedButtonDefaults.itemShape(1, 2),
          modifier = Modifier.testTag("logs_tab_templates"),
        ) {
          Text("OpenCV Templates")
        }
      }

      Spacer(Modifier.height(10.dp))

      if (selectedTab == 0) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = selectedLevel == null,
            onClick = { selectedLevel = null },
            label = { Text("ALL (${logs.size})") },
          )
          LogLevel.entries.forEach { lvl ->
            FilterChip(
              selected = selectedLevel == lvl,
              onClick = { selectedLevel = lvl },
              label = { Text(lvl.name) },
            )
          }
        }
        Spacer(Modifier.height(6.dp))
        Text(
          text = "File: $logFilePath",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))

        if (filteredLogs.isEmpty()) {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "No log entries recorded for this filter.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
          ) {
            items(filteredLogs, key = { it.id }) { entry ->
              val badgeColor =
                when (entry.level) {
                  LogLevel.ERROR -> MaterialTheme.colorScheme.error
                  LogLevel.WARN -> MaterialTheme.colorScheme.primary
                  LogLevel.INFO -> MaterialTheme.colorScheme.tertiary
                }
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.small,
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Text(
                    text = "[${entry.timestamp}]",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = entry.level.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                  )
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = entry.message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(bottom = 16.dp),
        ) {
          item {
            Card(
              colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Text(
                  text = "Template Capture Guide",
                  style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                  text =
                    "Replace the starter PNGs inside app/src/main/assets/templates/ with tight crops from an actual Clash of Clans screenshot taken at your Reference Resolution (default 1920x1080). Crop strictly inside the button border so background grass/clouds do not affect OpenCV TM_CCOEFF_NORMED matching.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          items(templateInfos) { info ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = MaterialTheme.shapes.small,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector =
                    if (info.isLoaded) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                  contentDescription = null,
                  tint =
                    if (info.isLoaded) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${info.template.displayName} (${info.template.assetFileName})",
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = info.template.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = if (info.isLoaded) "${info.widthPx}x${info.heightPx}" else "Missing",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }
    }
  }
}
