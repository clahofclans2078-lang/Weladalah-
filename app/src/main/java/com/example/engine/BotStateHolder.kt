package com.example.engine

import com.example.data.model.BotPhase
import com.example.data.model.BotRuntimeState
import com.example.data.model.LootReading
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class BotStateHolder {

  private val _state = MutableStateFlow(BotRuntimeState())
  val state: StateFlow<BotRuntimeState> = _state.asStateFlow()

  fun update(transform: (BotRuntimeState) -> BotRuntimeState) {
    _state.update(transform)
  }

  fun setPhase(phase: BotPhase) {
    _state.update { it.copy(phase = phase) }
  }

  fun setBattery(percent: Int) {
    _state.update { it.copy(batteryPercent = percent) }
  }

  fun updateLoot(reading: LootReading) {
    _state.update { it.copy(lastLoot = reading) }
  }
}
