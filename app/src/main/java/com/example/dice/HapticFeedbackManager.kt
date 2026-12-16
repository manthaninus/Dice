package com.example.dice

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

class HapticFeedbackManager(context: Context) {
  private val vibrator: Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
      manager?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

  fun performSubtleRollHaptic(view: View) {
    val activeVibrator = vibrator?.takeIf { it.hasVibrator() }
    if (activeVibrator != null) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        activeVibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
      } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        activeVibrator.vibrate(VibrationEffect.createOneShot(16L, 68))
      } else {
        @Suppress("DEPRECATION")
        activeVibrator.vibrate(16L)
      }
    } else {
      view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
  }

  fun performSettleHaptic(view: View) {
    val activeVibrator = vibrator?.takeIf { it.hasVibrator() }
    if (activeVibrator != null) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        activeVibrator.vibrate(VibrationEffect.createOneShot(10L, 38))
      } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        activeVibrator.vibrate(VibrationEffect.createOneShot(10L, 38))
      }
    } else {
      view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
  }
}
