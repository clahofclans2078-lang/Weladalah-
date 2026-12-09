package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PermissionHealth

@Composable
fun OnboardingScreen(
  permissions: PermissionHealth,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenOverlaySettings: () -> Unit,
  onNotificationsResult: () -> Unit,
  onFinishOnboarding: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val notificationLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onNotificationsResult()
    }

  Box(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 620.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier =
              Modifier.size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Shield,
              contentDescription = "ClashFarmer Setup",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          Spacer(Modifier.width(12.dp))
          Column {
            Text(
              text = "Permissions Setup",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Required for no-root on-device overlay & gestures",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item {
        PermissionStepCard(
          stepNumber = "1",
          icon = Icons.Filled.AccessibilityNew,
          title = "Accessibility Gesture Service",
          description =
            "Enables automatic tap and troop deployment gestures via AccessibilityService without root access.",
          isGranted = permissions.accessibilityEnabled,
          actionLabel = if (permissions.accessibilityEnabled) "Enabled" else "Open Settings",
          testTag = "onboarding_accessibility_button",
          onActionClick = onOpenAccessibilitySettings,
        )
      }

      item {
        PermissionStepCard(
          stepNumber = "2",
          icon = Icons.Filled.Layers,
          title = "Display Over Other Apps",
          description =
            "Draws the floating Start/Pause/Stop HUD and tap-to-place deploy calibrator over Clash of Clans.",
          isGranted = permissions.overlayEnabled,
          actionLabel = if (permissions.overlayEnabled) "Granted" else "Grant Overlay",
          testTag = "onboarding_overlay_button",
          onActionClick = onOpenOverlaySettings,
        )
      }

      item {
        PermissionStepCard(
          stepNumber = "3",
          icon = Icons.Filled.NotificationsActive,
          title = "Foreground & Safety Alerts",
          description =
            "Keeps MediaProjection alive in the background and alerts you if battery drops below 15% or screen stalls.",
          isGranted = permissions.notificationEnabled,
          actionLabel = if (permissions.notificationEnabled) "Granted" else "Allow Alerts",
          testTag = "onboarding_notifications_button",
          onActionClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
              onNotificationsResult()
            }
          },
        )
      }

      item {
        Card(
          colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          shape = MaterialTheme.shapes.medium,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Filled.ScreenShare,
              contentDescription = "Screen Capture Info",
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
              Text(
                text = "4. Screen Capture (MediaProjection)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text =
                  "Android prompts for Screen Capture each time you launch the floating overlay from the Dashboard. Choose 'Entire screen' for reliable button & loot detection.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item {
        Spacer(Modifier.height(4.dp))
        Button(
          onClick = onFinishOnboarding,
          enabled = permissions.isCoreReady,
          modifier =
            Modifier.fillMaxWidth().height(54.dp).testTag("onboarding_continue_button"),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
          Text(
            text =
              if (permissions.isCoreReady) "Enter Command Center"
              else "Enable Accessibility & Overlay First",
            fontWeight = FontWeight.Bold,
          )
          Spacer(Modifier.width(8.dp))
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
          )
        }

        if (!permissions.isCoreReady) {
          TextButton(
            onClick = onFinishOnboarding,
            modifier = Modifier.fillMaxWidth().testTag("onboarding_skip_button"),
          ) {
            Text(
              text = "Preview Dashboard Anyway",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PermissionStepCard(
  stepNumber: String,
  icon: ImageVector,
  title: String,
  description: String,
  isGranted: Boolean,
  actionLabel: String,
  testTag: String,
  onActionClick: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
          color =
            if (isGranted) MaterialTheme.colorScheme.tertiaryContainer
            else MaterialTheme.colorScheme.primaryContainer,
          shape = CircleShape,
          modifier = Modifier.size(36.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isGranted) Icons.Filled.CheckCircle else icon,
              contentDescription = title,
              tint =
                if (isGranted) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "$stepNumber. $title",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = if (isGranted) "Active & Ready" else "Action Required",
            style = MaterialTheme.typography.labelSmall,
            color =
              if (isGranted) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.primary,
          )
        }
        OutlinedButton(
          onClick = onActionClick,
          modifier = Modifier.testTag(testTag),
        ) {
          Text(actionLabel)
        }
      }
      Spacer(Modifier.height(10.dp))
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
