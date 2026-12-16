package com.example.dice

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.ui.theme.LocalDiceColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class DieFaceSpec(
  val value: Int,
  val normal: Vec3,
  val right: Vec3,
  val down: Vec3,
  val pips: List<Pair<Float, Float>>,
)

private val PipOffset = 0.46f
private val PipRadius = 0.145f

private val StandardDieFaces: List<DieFaceSpec> = listOf(
  DieFaceSpec(
    value = 1,
    normal = Vec3(0f, 0f, 1f),
    right = Vec3(1f, 0f, 0f),
    down = Vec3(0f, 1f, 0f),
    pips = listOf(0f to 0f),
  ),
  DieFaceSpec(
    value = 6,
    normal = Vec3(0f, 0f, -1f),
    right = Vec3(-1f, 0f, 0f),
    down = Vec3(0f, 1f, 0f),
    pips = listOf(
      -PipOffset to -PipOffset,
      PipOffset to -PipOffset,
      -PipOffset to 0f,
      PipOffset to 0f,
      -PipOffset to PipOffset,
      PipOffset to PipOffset,
    ),
  ),
  DieFaceSpec(
    value = 2,
    normal = Vec3(0f, -1f, 0f),
    right = Vec3(1f, 0f, 0f),
    down = Vec3(0f, 0f, 1f),
    pips = listOf(-PipOffset to -PipOffset, PipOffset to PipOffset),
  ),
  DieFaceSpec(
    value = 5,
    normal = Vec3(0f, 1f, 0f),
    right = Vec3(1f, 0f, 0f),
    down = Vec3(0f, 0f, -1f),
    pips = listOf(
      -PipOffset to -PipOffset,
      PipOffset to -PipOffset,
      0f to 0f,
      -PipOffset to PipOffset,
      PipOffset to PipOffset,
    ),
  ),
  DieFaceSpec(
    value = 3,
    normal = Vec3(1f, 0f, 0f),
    right = Vec3(0f, 0f, -1f),
    down = Vec3(0f, 1f, 0f),
    pips = listOf(-PipOffset to -PipOffset, 0f to 0f, PipOffset to PipOffset),
  ),
  DieFaceSpec(
    value = 4,
    normal = Vec3(-1f, 0f, 0f),
    right = Vec3(0f, 0f, 1f),
    down = Vec3(0f, 1f, 0f),
    pips = listOf(
      -PipOffset to -PipOffset,
      PipOffset to -PipOffset,
      -PipOffset to PipOffset,
      PipOffset to PipOffset,
    ),
  ),
)

fun targetAnglesForFace(faceValue: Int): Triple<Float, Float, Float> =
  when (faceValue) {
    1 -> Triple(0f, 0f, 0f)
    2 -> Triple(-90f, 0f, 0f)
    3 -> Triple(0f, -90f, 0f)
    4 -> Triple(0f, 90f, 0f)
    5 -> Triple(90f, 0f, 0f)
    6 -> Triple(0f, 180f, 0f)
    else -> Triple(0f, 0f, 0f)
  }

private fun buildRoundedSquarePerimeter(
  halfExtent: Float = 0.96f,
  cornerRadius: Float = 0.16f,
  segmentsPerCorner: Int = 5,
): List<Pair<Float, Float>> {
  val inner = halfExtent - cornerRadius
  val corners = listOf(
    Pair(inner, -inner) to (-PI / 2.0),
    Pair(inner, inner) to 0.0,
    Pair(-inner, inner) to (PI / 2.0),
    Pair(-inner, -inner) to PI,
  )
  val points = ArrayList<Pair<Float, Float>>(4 * (segmentsPerCorner + 1))
  for ((center, startAngle) in corners) {
    for (i in 0..segmentsPerCorner) {
      val angle = startAngle + (PI / 2.0) * (i.toFloat() / segmentsPerCorner)
      points.add(
        center.first + cornerRadius * cos(angle).toFloat() to
          center.second + cornerRadius * sin(angle).toFloat()
      )
    }
  }
  return points
}

private fun buildCircleTemplate(segments: Int = 14): List<Pair<Float, Float>> =
  List(segments) { index ->
    val angle = (2.0 * PI * index) / segments
    cos(angle).toFloat() to sin(angle).toFloat()
  }

private fun rotatePoint(
  v: Vec3,
  cosX: Float,
  sinX: Float,
  cosY: Float,
  sinY: Float,
  cosZ: Float,
  sinZ: Float,
  camCosX: Float,
  camSinX: Float,
  camCosY: Float,
  camSinY: Float,
): Vec3 {
  // Die local rotation: Rz * Ry * Rx
  val y1 = v.y * cosX - v.z * sinX
  val z1 = v.y * sinX + v.z * cosX
  val x1 = v.x

  val x2 = x1 * cosY + z1 * sinY
  val z2 = -x1 * sinY + z1 * cosY
  val y2 = y1

  val x3 = x2 * cosZ - y2 * sinZ
  val y3 = x2 * sinZ + y2 * cosZ
  val z3 = z2

  // Subtle camera viewing angle so 3D depth is always gently visible
  val x4 = x3 * camCosY + z3 * camSinY
  val z4 = -x3 * camSinY + z3 * camCosY
  val y4 = y3

  val y5 = y4 * camCosX - z4 * camSinX
  val z5 = y4 * camSinX + z4 * camCosX

  return Vec3(x4, y5, z5)
}

@Composable
fun CubeDice3D(
  rotationX: Float,
  rotationY: Float,
  rotationZ: Float,
  modifier: Modifier = Modifier,
) {
  val diceColors = LocalDiceColors.current
  val bevelPerimeter = remember {
    buildRoundedSquarePerimeter(halfExtent = 1.004f, cornerRadius = 0.06f, segmentsPerCorner = 3)
  }
  val squarePerimeter = remember {
    buildRoundedSquarePerimeter(halfExtent = 0.985f, cornerRadius = 0.14f, segmentsPerCorner = 5)
  }
  val pipCircle = remember { buildCircleTemplate() }
  val bevelPath = remember { Path() }
  val facePath = remember { Path() }
  val pipPath = remember { Path() }

  Canvas(modifier = modifier.fillMaxSize()) {
    val radX = Math.toRadians(rotationX.toDouble())
    val radY = Math.toRadians(rotationY.toDouble())
    val radZ = Math.toRadians(rotationZ.toDouble())

    val cosX = cos(radX).toFloat()
    val sinX = sin(radX).toFloat()
    val cosY = cos(radY).toFloat()
    val sinY = sin(radY).toFloat()
    val cosZ = cos(radZ).toFloat()
    val sinZ = sin(radZ).toFloat()

    // Subtle studio camera angle (looking slightly from top-left)
    val camRadX = Math.toRadians(-11.0)
    val camRadY = Math.toRadians(13.0)
    val camCosX = cos(camRadX).toFloat()
    val camSinX = sin(camRadX).toFloat()
    val camCosY = cos(camRadY).toFloat()
    val camSinY = sin(camRadY).toFloat()

    val cubeHalfSize = min(size.width, size.height) * 0.34f
    val cameraDistance = 5.4f
    val centerX = size.width / 2f
    val centerY = size.height / 2f

    fun transformAndProject(local: Vec3): Offset {
      val rotated = rotatePoint(
        local, cosX, sinX, cosY, sinY, cosZ, sinZ,
        camCosX, camSinX, camCosY, camSinY,
      )
      val perspective = cameraDistance / (cameraDistance - rotated.z)
      return Offset(
        x = centerX + rotated.x * cubeHalfSize * perspective,
        y = centerY + rotated.y * cubeHalfSize * perspective,
      )
    }

    // Light direction from upper-left front
    val lightDir = Vec3(-0.32f, -0.45f, 0.83f)

    data class VisibleFace(
      val spec: DieFaceSpec,
      val rotatedNormal: Vec3,
      val depth: Float,
    )

    val visibleFaces = StandardDieFaces.mapNotNull { face ->
      val rotatedNormal = rotatePoint(
        face.normal, cosX, sinX, cosY, sinY, cosZ, sinZ,
        camCosX, camSinX, camCosY, camSinY,
      )
      if (rotatedNormal.z > -0.05f) {
        VisibleFace(
          spec = face,
          rotatedNormal = rotatedNormal,
          depth = rotatedNormal.z,
        )
      } else {
        null
      }
    }.sortedBy { it.depth }

    for (visible in visibleFaces) {
      val face = visible.spec
      val n = visible.rotatedNormal

      val lightDot = (n.x * lightDir.x + n.y * lightDir.y + n.z * lightDir.z).coerceIn(0f, 1f)
      val shadeFactor = (1f - lightDot) * 0.88f
      val faceColor: Color = lerp(diceColors.dieFaceBright, diceColors.dieFaceShade, shadeFactor)
      val bevelColor: Color = lerp(diceColors.dieFaceShade, diceColors.dieEdgeBorder, 0.55f)

      fun facePoint(u: Float, v: Float): Offset {
        val local = Vec3(
          x = face.normal.x + face.right.x * u + face.down.x * v,
          y = face.normal.y + face.right.y * u + face.down.y * v,
          z = face.normal.z + face.right.z * u + face.down.z * v,
        )
        return transformAndProject(local)
      }

      bevelPath.reset()
      bevelPerimeter.forEachIndexed { index, (u, v) ->
        val projected = facePoint(u, v)
        if (index == 0) {
          bevelPath.moveTo(projected.x, projected.y)
        } else {
          bevelPath.lineTo(projected.x, projected.y)
        }
      }
      bevelPath.close()
      drawPath(path = bevelPath, color = bevelColor)

      facePath.reset()
      squarePerimeter.forEachIndexed { index, (u, v) ->
        val projected = facePoint(u, v)
        if (index == 0) {
          facePath.moveTo(projected.x, projected.y)
        } else {
          facePath.lineTo(projected.x, projected.y)
        }
      }
      facePath.close()

      drawPath(path = facePath, color = faceColor)
      drawPath(
        path = facePath,
        color = diceColors.dieEdgeBorder.copy(alpha = 0.65f),
        style = Stroke(
          width = max(1.2f, cubeHalfSize * 0.02f),
          join = StrokeJoin.Round,
        ),
      )

      val pipBaseColor = if (face.value == 1) diceColors.diePipAce else diceColors.diePipDefault
      val pipColor = pipBaseColor.copy(alpha = (0.80f + 0.20f * lightDot).coerceIn(0.68f, 1f))

      for ((pu, pv) in face.pips) {
        pipPath.reset()
        pipCircle.forEachIndexed { idx, (cu, cv) ->
          val projected = facePoint(pu + cu * PipRadius, pv + cv * PipRadius)
          if (idx == 0) {
            pipPath.moveTo(projected.x, projected.y)
          } else {
            pipPath.lineTo(projected.x, projected.y)
          }
        }
        pipPath.close()
        drawPath(path = pipPath, color = pipColor)
      }
    }
  }
}
