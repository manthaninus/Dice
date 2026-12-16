package com.example.dice

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.ui.theme.DiceColors
import com.example.ui.theme.LocalDiceColors
import java.util.Arrays
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private data class Vec3(val x: Float, val y: Float, val z: Float) {
  operator fun plus(other: Vec3): Vec3 = Vec3(x + other.x, y + other.y, z + other.z)

  operator fun times(scale: Float): Vec3 = Vec3(x * scale, y * scale, z * scale)

  fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z

  fun cross(other: Vec3): Vec3 = Vec3(
    x = y * other.z - z * other.y,
    y = z * other.x - x * other.z,
    z = x * other.y - y * other.x,
  )

  fun normalized(): Vec3 {
    val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6f)
    return Vec3(x / len, y / len, z / len)
  }
}

private data class DieFaceSpec(
  val value: Int,
  val normal: Vec3,
  val right: Vec3,
  val down: Vec3,
  val pips: List<Pair<Float, Float>>,
)

private class MeshPatch(
  val v0: Vec3,
  val v1: Vec3,
  val v2: Vec3,
  val v3: Vec3,
  val isTriangle: Boolean,
  val center: Vec3,
  val normal: Vec3,
  val faceSpec: DieFaceSpec? = null,
)

private class RenderPatch {
  var px0 = 0f
  var py0 = 0f
  var px1 = 0f
  var py1 = 0f
  var px2 = 0f
  var py2 = 0f
  var px3 = 0f
  var py3 = 0f
  var isTriangle = false
  var cx = 0f
  var cy = 0f
  var cz = 0f
  var nx = 0f
  var ny = 0f
  var nz = 0f
  var depth = 0f
  var facing = 0f
  var faceSpec: DieFaceSpec? = null
}

private const val CornerRadius = 0.21f
private const val FlatHalfExtent = 1f - CornerRadius
private const val EdgeSteps = 6
private const val CornerSteps = 5
private const val PipOffset = 0.415f
private const val PipRadius = 0.132f

private val KeyLightDir = Vec3(-0.36f, -0.50f, 0.79f).normalized()
private val FillLightDir = Vec3(0.55f, 0.44f, 0.34f).normalized()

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

private val RoundedCubePatches: List<MeshPatch> = buildRoundedCubeMesh()

private fun buildRoundedCubeMesh(): List<MeshPatch> {
  val patches = ArrayList<MeshPatch>(280)
  val s = FlatHalfExtent
  val r = CornerRadius

  // 1. Six flat square faces meeting the rounded fillets seamlessly at ±s
  for (face in StandardDieFaces) {
    val n = face.normal
    val right = face.right * s
    val down = face.down * s
    patches.add(
      MeshPatch(
        v0 = n + (right * -1f) + (down * -1f),
        v1 = n + right + (down * -1f),
        v2 = n + right + down,
        v3 = n + (right * -1f) + down,
        isTriangle = false,
        center = n,
        normal = n,
        faceSpec = face,
      )
    )
  }

  // 2. Twelve cylindrical edge fillets
  val edgePairs = listOf(
    Vec3(0f, 1f, 0f) to Vec3(0f, 0f, 1f),
    Vec3(0f, 1f, 0f) to Vec3(0f, 0f, -1f),
    Vec3(0f, -1f, 0f) to Vec3(0f, 0f, 1f),
    Vec3(0f, -1f, 0f) to Vec3(0f, 0f, -1f),
    Vec3(1f, 0f, 0f) to Vec3(0f, 0f, 1f),
    Vec3(1f, 0f, 0f) to Vec3(0f, 0f, -1f),
    Vec3(-1f, 0f, 0f) to Vec3(0f, 0f, 1f),
    Vec3(-1f, 0f, 0f) to Vec3(0f, 0f, -1f),
    Vec3(1f, 0f, 0f) to Vec3(0f, 1f, 0f),
    Vec3(1f, 0f, 0f) to Vec3(0f, -1f, 0f),
    Vec3(-1f, 0f, 0f) to Vec3(0f, 1f, 0f),
    Vec3(-1f, 0f, 0f) to Vec3(0f, -1f, 0f),
  )

  for ((na, nb) in edgePairs) {
    val tangent = na.cross(nb)
    val baseCenter = (na + nb) * s
    for (k in 0 until EdgeSteps) {
      val a0 = (PI / 2.0) * (k.toDouble() / EdgeSteps)
      val a1 = (PI / 2.0) * ((k + 1).toDouble() / EdgeSteps)
      val amid = 0.5 * (a0 + a1)

      val n0 = na * cos(a0).toFloat() + nb * sin(a0).toFloat()
      val n1 = na * cos(a1).toFloat() + nb * sin(a1).toFloat()
      val nMid = (na * cos(amid).toFloat() + nb * sin(amid).toFloat()).normalized()

      val p0 = baseCenter + n0 * r
      val p1 = baseCenter + n1 * r
      val tangentHalf = tangent * s

      patches.add(
        MeshPatch(
          v0 = p0 + (tangentHalf * -1f),
          v1 = p0 + tangentHalf,
          v2 = p1 + tangentHalf,
          v3 = p1 + (tangentHalf * -1f),
          isTriangle = false,
          center = baseCenter + nMid * r,
          normal = nMid,
        )
      )
    }
  }

  // 3. Eight spherical corner octants
  val signs = floatArrayOf(-1f, 1f)
  for (sx in signs) {
    for (sy in signs) {
      for (sz in signs) {
        val u1 = Vec3(sx, 0f, 0f)
        val u2 = Vec3(0f, sy, 0f)
        val u3 = Vec3(0f, 0f, sz)
        val cornerCenter = Vec3(s * sx, s * sy, s * sz)

        fun sphereNormal(phi: Double, lam: Double): Vec3 {
          val sinPhi = sin(phi).toFloat()
          val cosPhi = cos(phi).toFloat()
          return (u1 * (sinPhi * cos(lam).toFloat()) +
            u2 * (sinPhi * sin(lam).toFloat()) +
            u3 * cosPhi).normalized()
        }

        for (i in 0 until CornerSteps) {
          val phi0 = (PI / 2.0) * (i.toDouble() / CornerSteps)
          val phi1 = (PI / 2.0) * ((i + 1).toDouble() / CornerSteps)
          val phiMid = 0.5 * (phi0 + phi1)

          for (j in 0 until CornerSteps) {
            val lam0 = (PI / 2.0) * (j.toDouble() / CornerSteps)
            val lam1 = (PI / 2.0) * ((j + 1).toDouble() / CornerSteps)
            val lamMid = 0.5 * (lam0 + lam1)

            val nMid = sphereNormal(phiMid, lamMid)
            val center = cornerCenter + nMid * r

            val p00 = cornerCenter + sphereNormal(phi0, lam0) * r
            val p10 = cornerCenter + sphereNormal(phi0, lam1) * r
            val p11 = cornerCenter + sphereNormal(phi1, lam1) * r
            val p01 = cornerCenter + sphereNormal(phi1, lam0) * r

            if (i == 0) {
              patches.add(
                MeshPatch(
                  v0 = p00,
                  v1 = p11,
                  v2 = p01,
                  v3 = p00,
                  isTriangle = true,
                  center = center,
                  normal = nMid,
                )
              )
            } else {
              patches.add(
                MeshPatch(
                  v0 = p00,
                  v1 = p10,
                  v2 = p11,
                  v3 = p01,
                  isTriangle = false,
                  center = center,
                  normal = nMid,
                )
              )
            }
          }
        }
      }
    }
  }

  return patches
}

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

private fun buildCircleTemplate(segments: Int = 28): List<Pair<Float, Float>> =
  List(segments) { index ->
    val angle = (2.0 * PI * index) / segments
    cos(angle).toFloat() to sin(angle).toFloat()
  }

private fun rotateVec(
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
  val y1 = v.y * cosX - v.z * sinX
  val z1 = v.y * sinX + v.z * cosX
  val x1 = v.x

  val x2 = x1 * cosY + z1 * sinY
  val z2 = -x1 * sinY + z1 * cosY
  val y2 = y1

  val x3 = x2 * cosZ - y2 * sinZ
  val y3 = x2 * sinZ + y2 * cosZ
  val z3 = z2

  val x4 = x3 * camCosY + z3 * camSinY
  val z4 = -x3 * camSinY + z3 * camCosY
  val y4 = y3

  val y5 = y4 * camCosX - z4 * camSinX
  val z5 = y4 * camSinX + z4 * camCosX

  return Vec3(x4, y5, z5)
}

private fun computeStudioSurfaceColor(
  cx: Float,
  cy: Float,
  cz: Float,
  nx: Float,
  ny: Float,
  nz: Float,
  cameraDistance: Float,
  diceColors: DiceColors,
): Color {
  val keyDot = nx * KeyLightDir.x + ny * KeyLightDir.y + nz * KeyLightDir.z
  val fillDot = nx * FillLightDir.x + ny * FillLightDir.y + nz * FillLightDir.z

  val wrapDiffuse = (keyDot * 0.5f + 0.5f).coerceIn(0f, 1f).pow(1.18f)
  val shadeT = ((1f - wrapDiffuse) * 0.86f - fillDot.coerceAtLeast(0f) * 0.14f).coerceIn(0f, 1f)

  val baseColor = if (shadeT <= 0.65f) {
    lerp(diceColors.dieFaceBright, diceColors.dieFaceShade, shadeT / 0.65f)
  } else {
    lerp(diceColors.dieFaceShade, diceColors.dieEdgeShade, (shadeT - 0.65f) / 0.35f)
  }

  // Blinn-Phong specular highlight for polished ivory/ceramic sheen
  val vx = -cx
  val vy = -cy
  val vz = cameraDistance - cz
  val vLen = sqrt(vx * vx + vy * vy + vz * vz).coerceAtLeast(1e-4f)
  val hx = KeyLightDir.x + vx / vLen
  val hy = KeyLightDir.y + vy / vLen
  val hz = KeyLightDir.z + vz / vLen
  val hLen = sqrt(hx * hx + hy * hy + hz * hz).coerceAtLeast(1e-4f)
  val nDotH = ((nx * hx + ny * hy + nz * hz) / hLen).coerceIn(0f, 1f)
  val specular = nDotH.pow(34f) * 0.24f + nDotH.pow(88f) * 0.16f

  return lerp(baseColor, diceColors.dieSpecular, specular.coerceIn(0f, 0.42f))
}

@Composable
fun CubeDice3D(
  rotationX: Float,
  rotationY: Float,
  rotationZ: Float,
  modifier: Modifier = Modifier,
) {
  val diceColors = LocalDiceColors.current
  val pipCircle = remember { buildCircleTemplate(segments = 28) }
  val patchPath = remember { Path() }
  val pipPath = remember { Path() }
  val pipHighlightPath = remember { Path() }
  val renderQueue = remember { Array(RoundedCubePatches.size) { RenderPatch() } }
  val depthComparator = remember {
    Comparator<RenderPatch> { a, b -> a.depth.compareTo(b.depth) }
  }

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

    // Subtle studio camera angle so 3D depth is always gently readable
    val camRadX = Math.toRadians(-11.0)
    val camRadY = Math.toRadians(13.0)
    val camCosX = cos(camRadX).toFloat()
    val camSinX = sin(camRadX).toFloat()
    val camCosY = cos(camRadY).toFloat()
    val camSinY = sin(camRadY).toFloat()

    val cubeHalfSize = min(size.width, size.height) * 0.34f
    if (cubeHalfSize <= 0f) return@Canvas
    val cameraDistance = 5.4f
    val centerX = size.width / 2f
    val centerY = size.height / 2f

    fun rotateAndProject(v: Vec3): Offset {
      val rotated = rotateVec(
        v, cosX, sinX, cosY, sinY, cosZ, sinZ,
        camCosX, camSinX, camCosY, camSinY,
      )
      val perspective = cameraDistance / (cameraDistance - rotated.z)
      return Offset(
        x = centerX + rotated.x * cubeHalfSize * perspective,
        y = centerY + rotated.y * cubeHalfSize * perspective,
      )
    }

    var visibleCount = 0
    for (patch in RoundedCubePatches) {
      val rn = rotateVec(
        patch.normal, cosX, sinX, cosY, sinY, cosZ, sinZ,
        camCosX, camSinX, camCosY, camSinY,
      )
      val rc = rotateVec(
        patch.center, cosX, sinX, cosY, sinY, cosZ, sinZ,
        camCosX, camSinX, camCosY, camSinY,
      )

      // Exact perspective view-vector backface test
      val viewDot = -rc.x * rn.x - rc.y * rn.y + (cameraDistance - rc.z) * rn.z
      if (viewDot > -0.04f) {
        val rp = renderQueue[visibleCount++]
        rp.cx = rc.x
        rp.cy = rc.y
        rp.cz = rc.z
        rp.nx = rn.x
        rp.ny = rn.y
        rp.nz = rn.z
        rp.depth = rc.z
        rp.facing = (viewDot / cameraDistance).coerceIn(0f, 1f)
        rp.isTriangle = patch.isTriangle
        rp.faceSpec = patch.faceSpec

        val p0 = rotateAndProject(patch.v0)
        val p1 = rotateAndProject(patch.v1)
        val p2 = rotateAndProject(patch.v2)
        rp.px0 = p0.x
        rp.py0 = p0.y
        rp.px1 = p1.x
        rp.py1 = p1.y
        rp.px2 = p2.x
        rp.py2 = p2.y
        if (!patch.isTriangle) {
          val p3 = rotateAndProject(patch.v3)
          rp.px3 = p3.x
          rp.py3 = p3.y
        }
      }
    }

    Arrays.sort(renderQueue, 0, visibleCount, depthComparator)

    val seamStroke = Stroke(width = 1.25f, join = StrokeJoin.Round)
    val dimpleRimShift = max(0.9f, cubeHalfSize * 0.013f)

    for (i in 0 until visibleCount) {
      val rp = renderQueue[i]
      val surfaceColor = computeStudioSurfaceColor(
        cx = rp.cx,
        cy = rp.cy,
        cz = rp.cz,
        nx = rp.nx,
        ny = rp.ny,
        nz = rp.nz,
        cameraDistance = cameraDistance,
        diceColors = diceColors,
      )

      patchPath.reset()
      patchPath.moveTo(rp.px0, rp.py0)
      patchPath.lineTo(rp.px1, rp.py1)
      patchPath.lineTo(rp.px2, rp.py2)
      if (!rp.isTriangle) {
        patchPath.lineTo(rp.px3, rp.py3)
      }
      patchPath.close()

      val face = rp.faceSpec
      if (face == null) {
        drawPath(path = patchPath, color = surfaceColor)
        drawPath(path = patchPath, color = surfaceColor, style = seamStroke)
      } else {
        // Subtle satin gradient across the flat face aligned to studio key light
        val minX = min(min(rp.px0, rp.px1), min(rp.px2, rp.px3))
        val maxX = max(max(rp.px0, rp.px1), max(rp.px2, rp.px3))
        val minY = min(min(rp.py0, rp.py1), min(rp.py2, rp.py3))
        val maxY = max(max(rp.py0, rp.py1), max(rp.py2, rp.py3))
        val faceHighlight = lerp(surfaceColor, diceColors.dieSpecular, 0.09f)
        val faceLowlight = lerp(surfaceColor, diceColors.dieEdgeShade, 0.07f)

        drawPath(
          path = patchPath,
          brush = Brush.linearGradient(
            colors = listOf(faceHighlight, surfaceColor, faceLowlight),
            start = Offset(minX, minY),
            end = Offset(maxX, maxY),
          ),
        )
        drawPath(path = patchPath, color = surfaceColor, style = seamStroke)

        // Draw recessed pips on the face
        val keyDot = (rp.nx * KeyLightDir.x + rp.ny * KeyLightDir.y + rp.nz * KeyLightDir.z)
          .coerceIn(-1f, 1f)
        val pipBaseColor = if (face.value == 1) diceColors.diePipAce else diceColors.diePipDefault
        val pipAlpha = (0.84f + 0.16f * (keyDot * 0.5f + 0.5f)).coerceIn(0.75f, 1f)
        val pipColor = pipBaseColor.copy(alpha = pipAlpha)
        val rimAlpha = (0.50f * rp.facing * (0.4f + 0.6f * (keyDot * 0.5f + 0.5f))).coerceIn(0f, 0.55f)

        for ((pu, pv) in face.pips) {
          pipPath.reset()
          pipHighlightPath.reset()
          pipCircle.forEachIndexed { idx, (cu, cv) ->
            val u = pu + cu * PipRadius
            val v = pv + cv * PipRadius
            val local = Vec3(
              x = face.normal.x + face.right.x * u + face.down.x * v,
              y = face.normal.y + face.right.y * u + face.down.y * v,
              z = face.normal.z + face.right.z * u + face.down.z * v,
            )
            val projected = rotateAndProject(local)
            if (idx == 0) {
              pipPath.moveTo(projected.x, projected.y)
              pipHighlightPath.moveTo(projected.x + dimpleRimShift, projected.y + dimpleRimShift)
            } else {
              pipPath.lineTo(projected.x, projected.y)
              pipHighlightPath.lineTo(projected.x + dimpleRimShift, projected.y + dimpleRimShift)
            }
          }
          pipPath.close()
          pipHighlightPath.close()

          if (rimAlpha > 0.03f) {
            drawPath(
              path = pipHighlightPath,
              color = diceColors.diePipHighlight.copy(alpha = rimAlpha),
            )
          }
          drawPath(path = pipPath, color = pipColor)
        }
      }
    }
  }
}
