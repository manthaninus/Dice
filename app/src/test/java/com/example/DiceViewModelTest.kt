package com.example

import com.example.dice.DiceViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiceViewModelTest {

  @Test
  fun `rollDice updates target value in 1 to 6 and settles correctly`() {
    val viewModel = DiceViewModel()
    assertFalse(viewModel.uiState.value.hasRolled)

    viewModel.rollDice { 5 }
    val rollingState = viewModel.uiState.value
    assertTrue(rollingState.isRolling)
    assertTrue(rollingState.hasRolled)
    assertEquals(5, rollingState.targetValue)
    assertEquals(1L, rollingState.rollId)

    viewModel.onRollSettled(1L)
    val settledState = viewModel.uiState.value
    assertFalse(settledState.isRolling)
    assertEquals(5, settledState.currentValue)
  }

  @Test
  fun `stale roll settle does not overwrite newer roll`() {
    val viewModel = DiceViewModel()
    viewModel.rollDice { 2 }
    viewModel.rollDice { 6 }

    viewModel.onRollSettled(1L)
    assertTrue(viewModel.uiState.value.isRolling)
    assertEquals(6, viewModel.uiState.value.targetValue)

    viewModel.onRollSettled(2L)
    assertFalse(viewModel.uiState.value.isRolling)
    assertEquals(6, viewModel.uiState.value.currentValue)
  }

  @Test
  fun `default random roll always produces values between 1 and 6`() {
    val viewModel = DiceViewModel()
    repeat(100) {
      viewModel.rollDice()
      val value = viewModel.uiState.value.targetValue
      assertTrue("Expected 1..6 but got $value", value in 1..6)
    }
  }
}
