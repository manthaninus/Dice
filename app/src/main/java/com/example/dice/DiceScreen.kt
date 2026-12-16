package com.example.dice

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.theme.LocalDiceColors
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private val RollEasing = CubicBezierEasing(0.16f, 0.88f, 0.24f, 1f)

private fun computeNextTargetAngle(current: Float, baseTarget: Float, extraTurns: Int): Float {
  return if (extraTurns >= 0) {
    val turnsNeeded = ceil((current - baseTarget) / 360f).toInt() + extraTurns
    baseTarget + turnsNeeded * 360f
  } else {
    val turnsNeeded = floor((current - baseTarget) / 360f).toInt() + extraTurns
    baseTarget + turnsNeeded * 360f
  }
}

@Composable
fun DiceScreen(
  viewModel: DiceViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val diceColors = LocalDiceColors.current
  val backgroundColor = MaterialTheme.colorScheme.background
  val context = LocalContext.current
  val view = LocalView.current
  val hapticManager = remember(context) { HapticFeedbackManager(context) }

  val animRx = remember { Animatable(0f) }
  val animRy = remember { Animatable(0f) }
  val animRz = remember { Animatable(0f) }
  val tossProgress = remember { Animatable(0f) }
  val settleScale = remember { Animatable(1f) }

  LaunchedEffect(uiState.rollId) {
    if (uiState.rollId == 0L) return@LaunchedEffect

    val (baseRx, baseRy, baseRz) = targetAnglesForFace(uiState.targetValue)
    val dirX = if (Random.nextBoolean()) 1 else -1
    val dirY = if (Random.nextBoolean()) 1 else -1
    val spinsX = dirX * Random.nextInt(1, 3)
    val spinsY = dirY * Random.nextInt(1, 3)
    val spinsZ = listOf(-1, 0, 1).random()

    val endRx = computeNextTargetAngle(animRx.value, baseRx, spinsX)
    val endRy = computeNextTargetAngle(animRy.value, baseRy, spinsY)
    val endRz = computeNextTargetAngle(animRz.value, baseRz, spinsZ)

    tossProgress.snapTo(0f)
    settleScale.snapTo(1f)

    coroutineScope {
      launch {
        animRx.animateTo(endRx, animationSpec = tween(durationMillis = 740, easing = RollEasing))
      }
      launch {
        animRy.animateTo(endRy, animationSpec = tween(durationMillis = 740, easing = RollEasing))
      }
      launch {
        animRz.animateTo(endRz, animationSpec = tween(durationMillis = 740, easing = RollEasing))
      }
      launch {
        tossProgress.animateTo(1f, animationSpec = tween(durationMillis = 740, easing = LinearEasing))
      }
    }

    viewModel.onRollSettled(uiState.rollId)

    settleScale.snapTo(0.95f)
    settleScale.animateTo(
      targetValue = 1f,
      animationSpec = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium,
      ),
    )
  }

  val tapSurfaceInteractionSource = remember { MutableInteractionSource() }
  val rollSurfaceDescription = stringResource(R.string.roll_surface_description)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(backgroundColor)
      .drawBehind {
        val glowRadius = size.maxDimension * 0.65f
        drawRect(
          brush = Brush.radialGradient(
            colors = listOf(diceColors.tabletopGlow, backgroundColor),
            center = Offset(size.width * 0.5f, size.height * 0.44f),
            radius = glowRadius,
          )
        )
      }
      .clickable(
        interactionSource = tapSurfaceInteractionSource,
        indication = ripple(
          bounded = false,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        ),
        role = Role.Button,
        onClickLabel = rollSurfaceDescription,
        onClick = {
          if (uiState.isHapticsEnabled) {
            hapticManager.performSubtleRollHaptic(view)
          }
          viewModel.rollDice()
        },
      )
      .testTag("dice_roll_surface"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Minimal top bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 600.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
        )

        HapticsTogglePill(
          enabled = uiState.isHapticsEnabled,
          onToggle = { viewModel.toggleHaptics() },
        )
      }

      // Centered 3D cube die stage
      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        val dieSize = (minOf(maxWidth, maxHeight) * 0.56f).coerceIn(176.dp, 280.dp)
        val p = tossProgress.value
        val lift = if (p > 0f && p < 1f) sin(p * PI).toFloat().pow(0.85f) else 0f
        val dieScale = (1f + 0.17f * lift) * settleScale.value

        val dieContentDescription = if (uiState.isRolling) {
          stringResource(R.string.dice_rolling_content_description)
        } else {
          stringResource(R.string.dice_content_description, uiState.currentValue)
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Box(
            modifier = Modifier
              .size(dieSize)
              .semantics { contentDescription = dieContentDescription },
            contentAlignment = Alignment.Center,
          ) {
            // Soft tabletop shadow beneath the die
            Canvas(
              modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(26.dp)
                .align(Alignment.BottomCenter)
                .offset(y = 14.dp)
                .graphicsLayer {
                  val shadowScale = 1f - 0.22f * lift
                  scaleX = shadowScale
                  scaleY = shadowScale
                  alpha = 1f - 0.42f * lift
                },
            ) {
              drawOval(
                brush = Brush.radialGradient(
                  colors = listOf(
                    diceColors.dieShadow,
                    Color.Transparent,
                  ),
                ),
              )
            }

            // 3D Cube Die
            CubeDice3D(
              rotationX = animRx.value,
              rotationY = animRy.value,
              rotationZ = animRz.value,
              modifier = Modifier
                .fillMaxSize()
                .offset(y = (-34).dp * lift)
                .graphicsLayer {
                  scaleX = dieScale
                  scaleY = dieScale
                },
            )
          }
        }
      }

      // Bottom rolled number readout & prompt
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        AnimatedContent(
          targetState = Triple(uiState.isRolling, uiState.hasRolled, uiState.currentValue),
          transitionSpec = {
            (fadeIn(animationSpec = tween(220)) + scaleIn(initialScale = 0.88f)) togetherWith
              fadeOut(animationSpec = tween(140))
          },
          label = "rolled_number_transition",
        ) { (isRolling, hasRolled, value) ->
          when {
            isRolling -> {
              Text(
                text = stringResource(R.string.rolling),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                  .height(72.dp)
                  .padding(top = 16.dp)
                  .testTag("rolled_status_text"),
              )
            }

            hasRolled -> {
              Text(
                text = value.toString(),
                style = MaterialTheme.typography.displayLarge,
                color = if (value == 1) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onBackground
                },
                textAlign = TextAlign.Center,
                modifier = Modifier
                  .height(72.dp)
                  .testTag("rolled_number_text"),
              )
            }

            else -> {
              Text(
                text = value.toString(),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                  .height(72.dp)
                  .testTag("rolled_number_text"),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = stringResource(R.string.tap_anywhere_to_roll),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun HapticsTogglePill(
  enabled: Boolean,
  onToggle: () -> Unit,
) {
  val description = if (enabled) {
    stringResource(R.string.haptics_on_description)
  } else {
    stringResource(R.string.haptics_off_description)
  }

  Surface(
    onClick = onToggle,
    shape = RoundedCornerShape(50),
    color = if (enabled) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
    } else {
      MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
    },
    contentColor = if (enabled) {
      MaterialTheme.colorScheme.onPrimaryContainer
    } else {
      MaterialTheme.colorScheme.onSurfaceVariant
    },
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .semantics { contentDescription = description }
      .testTag("haptics_toggle_button"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = if (enabled) Icons.Rounded.Vibration else Icons.Outlined.Vibration,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = stringResource(
          if (enabled) R.string.haptics_enabled_label else R.string.haptics_muted_label
        ),
        style = MaterialTheme.typography.labelMedium,
      )
    }
  }
}
