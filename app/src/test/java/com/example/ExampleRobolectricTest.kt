package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.dice.DiceScreen
import com.example.dice.DiceViewModel
import com.example.ui.theme.DiceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Dice", appName)
  }

  @Test
  fun `tapping screen rolls die and toggles haptics`() {
    val viewModel = DiceViewModel()
    composeTestRule.setContent {
      DiceTheme {
        DiceScreen(viewModel = viewModel)
      }
    }

    composeTestRule.onNodeWithTag("dice_roll_surface").assertIsDisplayed()
    composeTestRule.onNodeWithTag("haptics_toggle_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("haptics_toggle_button").performClick()
    assertEquals(false, viewModel.uiState.value.isHapticsEnabled)

    composeTestRule.onNodeWithTag("dice_roll_surface").performClick()
    composeTestRule.waitForIdle()

    val state = viewModel.uiState.value
    assertTrue(state.hasRolled)
    assertTrue(state.currentValue in 1..6)
    composeTestRule.onNodeWithTag("rolled_number_text").assertIsDisplayed()
  }
}
