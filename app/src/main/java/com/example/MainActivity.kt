package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.service.BotForegroundService
import com.example.ui.navigation.DashboardRoute
import com.example.ui.navigation.DeployCalibratorRoute
import com.example.ui.navigation.LogsRoute
import com.example.ui.navigation.OnboardingRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeployCalibrationScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ClashFarmerTheme
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      ClashFarmerTheme(darkTheme = true) {
        ClashFarmerAppRoot()
      }
    }
  }
}

@Composable
private fun ClashFarmerAppRoot(viewModel: MainViewModel = viewModel()) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val navController = rememberNavController()

  val config by viewModel.config.collectAsStateWithLifecycle()
  val runtimeState by viewModel.runtimeState.collectAsStateWithLifecycle()
  val permissions by viewModel.permissions.collectAsStateWithLifecycle()
  val logs by viewModel.logs.collectAsStateWithLifecycle()
  val templateInfos by viewModel.templateInfos.collectAsStateWithLifecycle()

  // Refresh permissions whenever user returns from System Settings
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshEnvironment()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val mediaProjectionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      if (result.resultCode == Activity.RESULT_OK && result.data != null) {
        val serviceIntent =
          Intent(context, BotForegroundService::class.java).apply {
            action = BotForegroundService.ACTION_START_PROJECTION
            putExtra(BotForegroundService.EXTRA_RESULT_CODE, result.resultCode)
            putExtra(BotForegroundService.EXTRA_RESULT_DATA, result.data)
          }
        ContextCompat.startForegroundService(context, serviceIntent)
      } else {
        Toast.makeText(context, "Screen capture permission is required.", Toast.LENGTH_SHORT).show()
      }
    }

  fun openAccessibilitySettings() {
    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
  }

  fun openOverlaySettings() {
    val intent =
      Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}"),
      )
    context.startActivity(intent)
  }

  fun launchOverlayAndProjection() {
    if (!permissions.overlayEnabled) {
      Toast.makeText(context, "Please grant Overlay permission first.", Toast.LENGTH_SHORT).show()
      openOverlaySettings()
      return
    }
    if (!permissions.accessibilityEnabled) {
      Toast.makeText(context, "Please enable AccessibilityService first.", Toast.LENGTH_SHORT).show()
      openAccessibilitySettings()
      return
    }
    val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
  }

  fun stopOverlayService() {
    context.startService(
      Intent(context, BotForegroundService::class.java).apply {
        action = BotForegroundService.ACTION_STOP_SERVICE
      }
    )
  }

  val startDest: Any = if (config.onboardingCompleted) DashboardRoute else OnboardingRoute
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDest = navBackStackEntry?.destination
  val showMainChrome =
    currentDest != null &&
      !currentDest.hasRoute<OnboardingRoute>() &&
      !currentDest.hasRoute<DeployCalibratorRoute>()

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      bottomBar = {
        if (showMainChrome && !useNavRail) {
          NavigationBar {
            NavDestinations.forEach { item ->
              val selected = currentDest?.hasRoute(item.route::class) == true
              NavigationBarItem(
                selected = selected,
                onClick = {
                  navController.navigate(item.route) {
                    popUpTo(DashboardRoute) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                  )
                },
                label = { Text(item.label) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (showMainChrome && useNavRail) {
          NavigationRail {
            NavDestinations.forEach { item ->
              val selected = currentDest?.hasRoute(item.route::class) == true
              NavigationRailItem(
                selected = selected,
                onClick = {
                  navController.navigate(item.route) {
                    popUpTo(DashboardRoute) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                  )
                },
                label = { Text(item.label) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          NavHost(
            navController = navController,
            startDestination = startDest,
          ) {
            composable<OnboardingRoute> {
              OnboardingScreen(
                permissions = permissions,
                onOpenAccessibilitySettings = ::openAccessibilitySettings,
                onOpenOverlaySettings = ::openOverlaySettings,
                onNotificationsResult = { viewModel.refreshEnvironment() },
                onFinishOnboarding = {
                  viewModel.completeOnboarding()
                  navController.navigate(DashboardRoute) {
                    popUpTo<OnboardingRoute> { inclusive = true }
                  }
                },
              )
            }

            composable<DashboardRoute> {
              DashboardScreen(
                config = config,
                runtimeState = runtimeState,
                permissions = permissions,
                recentLogs = logs,
                isOpenCvReady = viewModel.isOpenCvReady,
                onLaunchOverlayAndCapture = ::launchOverlayAndProjection,
                onStopService = ::stopOverlayService,
                onOpenOnboarding = { navController.navigate(OnboardingRoute) },
                onOpenCalibrator = { navController.navigate(DeployCalibratorRoute) },
              )
            }

            composable<SettingsRoute> {
              SettingsScreen(
                config = config,
                onUpdateConfig = { viewModel.updateConfig(it) },
                onOpenInAppCalibrator = { navController.navigate(DeployCalibratorRoute) },
                onLaunchOverlayPicker = {
                  if (!viewModel.launchLiveScreenDeployPicker()) {
                    Toast.makeText(
                        context,
                        "Grant Overlay permission first to pick over game.",
                        Toast.LENGTH_SHORT,
                      )
                      .show()
                    openOverlaySettings()
                  }
                },
              )
            }

            composable<LogsRoute> {
              LogsScreen(
                logs = logs,
                logFilePath = viewModel.getLogFilePath(),
                templateInfos = templateInfos,
                onClearLogs = { viewModel.clearLogs() },
                onExportLogsText = { viewModel.exportLogs() },
              )
            }

            composable<DeployCalibratorRoute> {
              DeployCalibrationScreen(
                config = config,
                onSavePoints = { pts, slotX, slotY ->
                  viewModel.updateConfig {
                    it.copy(deployPoints = pts, troopSlotXRatio = slotX, troopSlotYRatio = slotY)
                  }
                },
                onLaunchOverlayPicker = {
                  if (!viewModel.launchLiveScreenDeployPicker()) {
                    openOverlaySettings()
                  }
                },
                onBack = { navController.popBackStack() },
              )
            }
          }
        }
      }
    }
  }
}

private data class NavItem(
  val label: String,
  val route: Any,
  val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
  val unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
  val testTag: String,
)

private val NavDestinations =
  listOf(
    NavItem("Command", DashboardRoute, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    NavItem("Settings", SettingsRoute, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
    NavItem("Logs", LogsRoute, Icons.Filled.ListAlt, Icons.Outlined.ListAlt, "nav_logs"),
  )
