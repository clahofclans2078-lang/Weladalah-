package com.example

import android.app.Application
import com.example.data.model.BotConfig
import com.example.data.repository.SettingsRepository
import com.example.engine.BotStateHolder
import com.example.logging.FileLogger
import com.example.vision.LootOcrReader
import com.example.vision.TemplateMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class AppContainer(application: Application) {
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  val fileLogger = FileLogger(application)
  val settingsRepository = SettingsRepository(application)
  val stateHolder = BotStateHolder()
  val templateMatcher = TemplateMatcher(application, fileLogger)
  val lootOcrReader = LootOcrReader(fileLogger)

  val configStateFlow: StateFlow<BotConfig> =
    settingsRepository.configFlow.stateIn(
      scope = appScope,
      started = SharingStarted.Eagerly,
      initialValue = BotConfig(),
    )
}

class ClashFarmerApp : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    container.templateMatcher.initialize()
  }
}
