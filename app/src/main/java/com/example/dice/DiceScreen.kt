package com.example.dice

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.rememberUpdatedState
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
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.random.Random
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val RollDurationMs = 860
private const val FirstLandingMs = 570
private val RollSpinEasing = CubicBezierEasing(0.16f, 0.90f, 0.22f, 1f)
private val ArcUpEasing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)
private val GravityDropEasing = CubicBezierEasing(0.55f, 0.06f, 0.68f, 0.19f)
private val SoftSettleEasing = CubicBezierEasing(0.35f, 0f, 0.2f, 1f)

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
  val latestHapticsEnabled by rememberUpdatedState(uiState.isHapticsEnabled)

  val animRx = remember { Animatable(0f) }
  val animRy = remember { Animatable(0f) }
  val animRz = remember { Animatable(0f) }
  val tossHeight = remember { Animatable(0f) }
  val tossScale = remember { Animatable(1f) }
  val driftX = remember { Animatable(0f) }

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
    val lateralDrift = (Random.nextFloat() * 2f - 1f) * 9f

    val startHeight = tossHeight.value
    val startScale = tossScale.value
    val startDrift = driftX.value

    coroutineScope {
      launch {
        animRx.animateTo(
          targetValue = endRx,
          animationSpec = tween(durationMillis = RollDurationMs, easing = RollSpinEasing),
        )
      }
      launch {
        animRy.animateTo(
          targetValue = endRy,
          animationSpec = tween(durationMillis = RollDurationMs, easing = RollSpinEasing),
        )
      }
      launch {
        animRz.animateTo(
          targetValue = endRz,
          animationSpec = tween(durationMillis = RollDurationMs, easing = RollSpinEasing),
        )
      }
      launch {
        tossHeight.animateTo(
          targetValue = 0f,
          animationSpec = keyframes {
            durationMillis = RollDurationMs
            startHeight at 0 using ArcUpEasing
            1f at 270 using GravityDropEasing
            0f at FirstLandingMs using ArcUpEasing
            0.13f at 705 using SoftSettleEasing
            0f at RollDurationMs
          },
        )
      }
      launch {
        tossScale.animateTo(
          targetValue = 1f,
          animationSpec = keyframes {
            durationMillis = RollDurationMs
            startScale at 0 using ArcUpEasing
            1.15f at 270 using SoftSettleEasing
            0.972f at FirstLandingMs using ArcUpEasing
            1.014f at 705 using SoftSettleEasing
            1f at RollDurationMs
          },
        )
      }
      launch {
        driftX.animateTo(
          targetValue = 0f,
          animationSpec = keyframes {
            durationMillis = RollDurationMs
            startDrift at 0 using ArcUpEasing
            lateralDrift at 340 using SoftSettleEasing
            0f at RollDurationMs
          },
        )
      }
      launch {
        delay(FirstLandingMs.toLong())
        if (latestHapticsEnabled) {
          hapticManager.performSettleHaptic(view)
        }
      }
    }

    viewModel.onRollSettled(uiState.rollId)
  }

  val tapSurfaceInteractionSource = remember { MutableInteractionSource() }
  val isSurfacePressed by tapSurfaceInteractionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (isSurfacePressed) 0.958f else 1f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessMedium,
    ),
    label = "press_scale",
  )
  val pressShadowScale by animateFloatAsState(
    targetValue = if (isSurfacePressed) 1.045f else 1f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioNoBouncy,
      stiffness = Spring.StiffnessMedium,
    ),
    label = "press_shadow_scale",
  )
  val stageGlowBoost by animateFloatAsState(
    targetValue = if (uiState.isRolling) 1f else 0f,
    animationSpec = tween(durationMillis = 360),
    label = "stage_glow_boost",
  )

  val rollSurfaceDescription = stringResource(R.string.roll_surface_description)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(backgroundColor)
      .drawBehind {
        val center = Offset(size.width * 0.5f, size.height * 0.45f)
        val outerRadius = size.maxDimension * 0.78f
        drawRect(
          brush = Brush.radialGradient(
            0.0f to diceColors.tabletopGlow,
            (0.46f + 0.08f * stageGlowBoost) to backgroundColor,
            1.0f to diceColors.tabletopVignette,
            center = center,
            radius = outerRadius,
          )
        )
      }
      .clickable(
        interactionSource = tapSurfaceInteractionSource,
        indication = ripple(
          bounded = false,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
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
      // Minimal editorial top bar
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
          color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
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
        val lift = tossHeight.value.coerceIn(0f, 1.2f)
        val dieScale = tossScale.value * pressScale
        val lateralOffset = driftX.value.dp

        val dieContentDescription = if (uiState.isRolling) {
          stringResource(R.string.dice_rolling_content_description)
        } else {
          stringResource(R.string.dice_content_description, uiState.currentValue)
        }

        Box(
          modifier = Modifier
            .size(dieSize)
            .semantics { contentDescription = dieContentDescription },
          contentAlignment = Alignment.Center,
        ) {
          // Wide soft ambient tabletop shadow (penumbra)
          Canvas(
            modifier = Modifier
              .fillMaxWidth(0.76f)
              .height(28.dp)
              .align(Alignment.BottomCenter)
              .offset(x = lateralOffset * 0.65f, y = 16.dp)
              .graphicsLayer {
                val shadowScale = (1f - 0.22f * lift) * pressShadowScale
                scaleX = shadowScale
                scaleY = shadowScale
                alpha = (1f - 0.50f * lift).coerceIn(0.18f, 1f)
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

          // Tighter contact shadow anchoring the die when resting
          Canvas(
            modifier = Modifier
              .fillMaxWidth(0.46f)
              .height(14.dp)
              .align(Alignment.BottomCenter)
              .offset(x = lateralOffset * 0.65f, y = 12.dp)
              .graphicsLayer {
                val contactScale = (1f - 0.30f * lift) * pressShadowScale
                scaleX = contactScale
                scaleY = contactScale
                alpha = (1f - 0.90f * lift).coerceIn(0f, 0.85f)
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

          // Smooth 3D Rounded Cube Die
          CubeDice3D(
            rotationX = animRx.value,
            rotationY = animRy.value,
            rotationZ = animRz.value,
            modifier = Modifier
              .fillMaxSize()
              .offset(x = lateralOffset, y = (-38).dp * lift)
              .graphicsLayer {
                scaleX = dieScale
                scaleY = dieScale
              },
          )
        }
      }

      // Bottom rolled number readout & prompt
      val isAceSettled = uiState.hasRolled && !uiState.isRolling && uiState.currentValue == 1
      val readoutGlowAlpha by animateFloatAsState(
        targetValue = if (uiState.hasRolled && !uiState.isRolling) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "readout_glow_alpha",
      )
      val primaryColor = MaterialTheme.colorScheme.primary
      val onBackgroundColor = MaterialTheme.colorScheme.onBackground
      val readoutNumberColor by animateColorAsState(
        targetValue = when {
          isAceSettled -> primaryColor
          uiState.hasRolled -> onBackgroundColor
          else -> onBackgroundColor.copy(alpha = 0.72f)
        },
        animationSpec = tween(durationMillis = 260),
        label = "readout_number_color",
      )
      val hintAlpha by animateFloatAsState(
        targetValue = if (uiState.isRolling) 0.44f else 0.85f,
        animationSpec = tween(durationMillis = 240),
        label = "hint_alpha",
      )

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier = Modifier
            .height(84.dp)
            .fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          if (readoutGlowAlpha > 0.01f) {
            val haloColor = if (isAceSettled) {
              primaryColor.copy(alpha = 0.14f * readoutGlowAlpha)
            } else {
              onBackgroundColor.copy(alpha = 0.05f * readoutGlowAlpha)
            }
            Canvas(modifier = Modifier.size(136.dp, 76.dp)) {
              drawOval(
                brush = Brush.radialGradient(
                  colors = listOf(haloColor, Color.Transparent),
                ),
              )
            }
          }

          AnimatedContent(
            targetState = Triple(uiState.isRolling, uiState.hasRolled, uiState.currentValue),
            transitionSpec = {
              (fadeIn(animationSpec = tween(250)) +
                scaleIn(
                  initialScale = 0.86f,
                  animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                  ),
                ) +
                slideInVertically(animationSpec = tween(240)) { it / 6 }) togetherWith
                (fadeOut(animationSpec = tween(140)) + scaleOut(targetScale = 0.92f))
            },
            contentAlignment = Alignment.Center,
            label = "rolled_number_transition",
          ) { (isRolling, _, value) ->
            if (isRolling) {
              Text(
                text = stringResource(R.string.rolling),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("rolled_status_text"),
              )
            } else {
              Text(
                text = value.toString(),
                style = MaterialTheme.typography.displayLarge,
                color = readoutNumberColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("rolled_number_text"),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = stringResource(R.string.tap_anywhere_to_roll),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = hintAlpha),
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

  val containerColor by animateColorAsState(
    targetValue = if (enabled) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
    } else {
      MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.68f)
    },
    animationSpec = tween(durationMillis = 260),
    label = "haptics_pill_bg",
  )
  val contentColor by animateColorAsState(
    targetValue = if (enabled) {
      MaterialTheme.colorScheme.onPrimaryContainer
    } else {
      MaterialTheme.colorScheme.onSurfaceVariant
    },
    animationSpec = tween(durationMillis = 260),
    label = "haptics_pill_fg",
  )
  val borderColor by animateColorAsState(
    targetValue = if (enabled) {
      MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    } else {
      MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    },
    animationSpec = tween(durationMillis = 260),
    label = "haptics_pill_border",
  )

  Surface(
    onClick = onToggle,
    shape = RoundedCornerShape(50),
    color = containerColor,
    contentColor = contentColor,
    border = BorderStroke(1.dp, borderColor),
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .semantics { contentDescription = description }
      .testTag("haptics_toggle_button"),
  ) {
    Row(
      modifier = Modifier
        .animateContentSize(
          animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
          )
        )
        .padding(horizontal = 14.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      AnimatedContent(
        targetState = enabled,
        transitionSpec = {
          (fadeIn(tween(180)) + scaleIn(initialScale = 0.82f)) togetherWith
            (fadeOut(tween(120)) + scaleOut(targetScale = 0.82f))
        },
        label = "haptics_icon_transition",
      ) { isOn ->
        Icon(
          imageVector = if (isOn) Icons.Rounded.Vibration else Icons.Outlined.Vibration,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
      }
      AnimatedContent(
        targetState = enabled,
        transitionSpec = {
          fadeIn(tween(200)) togetherWith fadeOut(tween(140))
        },
        label = "haptics_label_transition",
      ) { isOn ->
        Text(
          text = stringResource(
            if (isOn) R.string.haptics_enabled_label else R.string.haptics_muted_label
          ),
          style = MaterialTheme.typography.labelMedium,
        )
      }
    }
  }
}
