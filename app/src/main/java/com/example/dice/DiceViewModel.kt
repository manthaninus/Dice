package com.example.dice

import androidx.lifecycle.ViewModel
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DiceUiState(
  val currentValue: Int = 1,
  val targetValue: Int = 1,
  val isRolling: Boolean = false,
  val hasRolled: Boolean = false,
  val rollId: Long = 0L,
  val isHapticsEnabled: Boolean = true,
)

class DiceViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(DiceUiState())
  val uiState: StateFlow<DiceUiState> = _uiState.asStateFlow()

  fun rollDice(randomProvider: () -> Int = { Random.nextInt(1, 7) }) {
    val nextValue = randomProvider().coerceIn(1, 6)
    _uiState.update { state ->
      state.copy(
        targetValue = nextValue,
        isRolling = true,
        hasRolled = true,
        rollId = state.rollId + 1L,
      )
    }
  }

  fun onRollSettled(settledRollId: Long) {
    _uiState.update { state ->
      if (state.rollId == settledRollId) {
        state.copy(
          currentValue = state.targetValue,
          isRolling = false,
        )
      } else {
        state
      }
    }
  }

  fun toggleHaptics() {
    _uiState.update { state ->
      state.copy(isHapticsEnabled = !state.isHapticsEnabled)
    }
  }
}
