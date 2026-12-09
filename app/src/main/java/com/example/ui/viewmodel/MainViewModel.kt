package com.example.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ClashFarmerApp
import com.example.data.model.BotConfig
import com.example.data.model.BotRuntimeState
import com.example.data.model.DeployPoint
import com.example.data.model.LogEntry
import com.example.data.model.PermissionHealth
import com.example.data.model.TemplateAssetInfo
import com.example.overlay.DeployPointPickerManager
import com.example.service.BotAccessibilityService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

  private val container = (application as ClashFarmerApp).container
  private val settingsRepo = container.settingsRepository
  private val fileLogger = container.fileLogger
  private val templateMatcher = container.templateMatcher

  private val _permissions = MutableStateFlow(PermissionHealth())
  val permissions: StateFlow<PermissionHealth> = _permissions.asStateFlow()

  private val _templateInfos = MutableStateFlow<List<TemplateAssetInfo>>(emptyList())
  val templateInfos: StateFlow<List<TemplateAssetInfo>> = _templateInfos.asStateFlow()

  private var pickerManager: DeployPointPickerManager? = null

  val config: StateFlow<BotConfig> =
    settingsRepo.configFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = BotConfig(),
    )

  val runtimeState: StateFlow<BotRuntimeState> = container.stateHolder.state

  val logs: StateFlow<List<LogEntry>> = fileLogger.logs

  val isOpenCvReady: Boolean
    get() = templateMatcher.isOpenCvInitialized

  init {
    refreshEnvironment()
    viewModelScope.launch {
      combine(BotAccessibilityService.isConnected, runtimeState) { connected, runtime ->
          connected to runtime.isServiceRunning
        }
        .collect { (accConnected, projectionRunning) ->
          _permissions.value =
            _permissions.value.copy(
              accessibilityEnabled = accConnected || isAccessibilityServiceEnabled(),
              overlayEnabled = Settings.canDrawOverlays(getApplication()),
              notificationEnabled = hasNotificationPermission(),
              mediaProjectionActive = projectionRunning,
            )
        }
    }
  }

  fun refreshEnvironment() {
    _permissions.value =
      PermissionHealth(
        accessibilityEnabled =
          BotAccessibilityService.isConnected.value || isAccessibilityServiceEnabled(),
        overlayEnabled = Settings.canDrawOverlays(getApplication()),
        notificationEnabled = hasNotificationPermission(),
        mediaProjectionActive = runtimeState.value.isServiceRunning,
      )
    _templateInfos.value = templateMatcher.getTemplateInfos()
  }

  private fun hasNotificationPermission(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        getApplication(),
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  private fun isAccessibilityServiceEnabled(): Boolean {
    val context = getApplication<Application>()
    val expected = ComponentName(context, BotAccessibilityService::class.java).flattenToString()
    val enabledServices =
      Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      ) ?: return false
    val splitter = TextUtils.SimpleStringSplitter(':')
    splitter.setString(enabledServices)
    while (splitter.hasNext()) {
      if (splitter.next().equals(expected, ignoreCase = true)) {
        return true
      }
    }
    return false
  }

  fun completeOnboarding() {
    viewModelScope.launch { settingsRepo.setOnboardingCompleted(true) }
  }

  fun updateConfig(transform: (BotConfig) -> BotConfig) {
    viewModelScope.launch { settingsRepo.updateConfig(transform) }
  }

  fun saveDeployPoints(points: List<DeployPoint>) {
    viewModelScope.launch {
      settingsRepo.saveDeployPoints(points)
      fileLogger.info("Saved ${points.size} troop deploy points.")
    }
  }

  fun launchLiveScreenDeployPicker(): Boolean {
    val context = getApplication<Application>()
    if (!Settings.canDrawOverlays(context)) {
      fileLogger.warn("Overlay permission needed for live screen point picker.")
      return false
    }
    pickerManager?.dismiss()
    pickerManager =
      DeployPointPickerManager(context) { savedPoints ->
        saveDeployPoints(savedPoints)
      }.also { it.show(config.value.deployPoints) }
    return true
  }

  fun clearLogs() {
    fileLogger.clear()
  }

  fun getLogFilePath(): String = fileLogger.getLogFilePath()

  fun exportLogs(): String = fileLogger.exportAllLogsText()

  override fun onCleared() {
    super.onCleared()
    pickerManager?.dismiss()
  }
}
