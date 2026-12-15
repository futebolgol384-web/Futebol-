package com.example.ui.match

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.engine.*
import com.example.model.KitDesign
import com.example.model.KitPattern
import com.example.model.PitchSurface
import com.example.model.PositionRole
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.BroadcastGold
import com.example.ui.theme.ElectricLime
import kotlin.math.*

private data class FieldTexturePair(
    val left: ImageBitmap,
    val right: ImageBitmap
)

@Composable
fun StickmanPitchCanvas(
    snapshot: MatchSnapshot,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val surface = snapshot.pitchConfig.surface
    val fieldTextures = remember(surface) {
        try {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
            }
            val leftBmp = context.assets.open("stickman2014/fields/${surface.assetPrefix}L-hd.jpg").use {
                BitmapFactory.decodeStream(it, null, opts)
            }
            val rightBmp = context.assets.open("stickman2014/fields/${surface.assetPrefix}R-hd.jpg").use {
                BitmapFactory.decodeStream(it, null, opts)
            }
            if (leftBmp != null && rightBmp != null) {
                FieldTexturePair(leftBmp.asImageBitmap(), rightBmp.asImageBitmap())
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val pitch = snapshot.pitchConfig
        val isCompact = surface.isCompact
        val isLandscape = w >= h
        val baseSpan = when {
            isCompact && isLandscape -> 52f
            isCompact -> 46f
            isLandscape -> 64f
            else -> 56f
        }
        val visibleSpanMeters = baseSpan / snapshot.cameraZoom
        val desiredScale = (w / visibleSpanMeters).coerceIn(7f, 34f)

        val projector = PitchProjector(
            screenCenterX = w * 0.5f,
            screenCenterY = h * (if (isLandscape) 0.50f else 0.44f),
            camX = snapshot.cameraX,
            camY = snapshot.cameraY,
            desiredScale = desiredScale,
            pitch = pitch,
            useTextureMapping = fieldTextures != null
        )

        // 1. Outer surround matching surface type
        val outerColor = when (surface) {
            PitchSurface.BEACH -> Color(0xFFD2A662)
            PitchSurface.STREET -> Color(0xFF282C34)
            else -> Color(0xFF4C801B)
        }
        drawRect(color = outerColor)

        // 2. Authentic Stickman Soccer 2014 pre-rendered pitch OR fallback procedural pitch
        if (fieldTextures != null) {
            val topLeft = projector.texelToScreen(0f, 0f)
            val midTop = projector.texelToScreen(1680f, 0f)
            val botRight = projector.texelToScreen(3360f, 1440f)

            val halfW = (midTop.x - topLeft.x).roundToInt().coerceAtLeast(1)
            val totalH = (botRight.y - topLeft.y).roundToInt().coerceAtLeast(1)
            val leftX = topLeft.x.roundToInt()
            val topY = topLeft.y.roundToInt()

            drawImage(
                image = fieldTextures.left,
                dstOffset = IntOffset(leftX, topY),
                dstSize = IntSize(halfW, totalH)
            )
            drawImage(
                image = fieldTextures.right,
                dstOffset = IntOffset(leftX + halfW - 1, topY),
                dstSize = IntSize(halfW + 1, totalH)
            )
        } else {
            drawProceduralTurf(projector, snapshot)
            drawPitchLines(projector, pitch)
        }

        // Street soccer perimeter rebound fence highlight
        if (pitch.hasPerimeterWalls) {
            drawStreetCageBorders(projector, pitch)
        }

        // 3. Depth-sorted Goals, Stickman Players, and Ball
        val depthItems = mutableListOf<Pair<Float, () -> Unit>>()
        val drawFullGoalFrame = fieldTextures == null || isCompact

        depthItems.add(-0.1f to {
            drawGoalStructure(
                p = projector,
                pitch = pitch,
                isLeft = true,
                netRipple = if (snapshot.ball.netRippleSide == TeamSide.HOME) snapshot.ball.netRippleTimer else 0f,
                fullFrame = drawFullGoalFrame
            )
        })
        depthItems.add(0.1f to {
            drawGoalStructure(
                p = projector,
                pitch = pitch,
                isLeft = false,
                netRipple = if (snapshot.ball.netRippleSide == TeamSide.AWAY) snapshot.ball.netRippleTimer else 0f,
                fullFrame = drawFullGoalFrame
            )
        })

        for (player in snapshot.players) {
            if (player.isSentOff) continue
            val kit = if (player.side == TeamSide.HOME) snapshot.homeKitUsed else snapshot.awayKitUsed
            val isControlled = player.id == snapshot.controlledPlayerId
            val isNextSwitch = player.id == snapshot.nextSwitchCandidateId
            val isPassTarget = player.id == snapshot.passTargetCandidateId
            val isCareerStar = player.id == snapshot.playerCareerLockId
            depthItems.add(player.y to {
                drawStickmanPlayer(
                    projector = projector,
                    player = player,
                    kit = kit,
                    isControlled = isControlled,
                    isNextSwitch = isNextSwitch,
                    isPassTarget = isPassTarget,
                    isCareerStar = isCareerStar,
                    activeChargeRatio = if (isControlled) snapshot.activeChargeRatio else 0f
                )
            })
        }

        depthItems.add((snapshot.ball.y + 0.05f) to {
            drawSoccerBall(projector, snapshot.ball, snapshot.ballTrail)
        })

        depthItems.sortBy { it.first }
        for ((_, drawCall) in depthItems) {
            drawCall()
        }

        // 4. Subtle stadium vignette
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0x36081004)),
                center = Offset(w * 0.5f, h * 0.48f),
                radius = max(w, h) * 0.80f
            )
        )
    }
}

private class PitchProjector(
    private val screenCenterX: Float,
    private val screenCenterY: Float,
    private val camX: Float,
    private val camY: Float,
    desiredScale: Float,
    private val pitch: PitchConfig,
    private val useTextureMapping: Boolean
) {
    private val isCompact = pitch.surface.isCompact
    private val centerHalfW = if (isCompact) 600.2f else 979f
    private val centerYImg = if (isCompact) 663.5f else 661f
    private val ySpanImg = if (isCompact) 303.6f else 422.5f
    private val kPersp = if (isCompact) 0.0787f else 0.1038f

    private val pxPerMeterCenter = centerHalfW / pitch.halfLength
    private val imgScale = desiredScale / pxPerMeterCenter
    val scale: Float = desiredScale

    private val camTexel: Offset = worldToTexel(camX, camY, 0f)

    private fun worldToTexel(wx: Float, wy: Float, wz: Float): Offset {
        val nx = wx / pitch.halfLength
        val ny = wy / pitch.halfWidth
        val denom = (1f - kPersp * ny).coerceAtLeast(0.55f)
        val imgX = 1680f + (centerHalfW * nx) / denom
        val pxPerM = pxPerMeterCenter / denom
        val imgY = centerYImg + (ySpanImg * ny) / denom - wz * pxPerM * 0.92f
        return Offset(imgX, imgY)
    }

    fun texelToScreen(imgX: Float, imgY: Float): Offset =
        Offset(
            screenCenterX + (imgX - camTexel.x) * imgScale,
            screenCenterY + (imgY - camTexel.y) * imgScale
        )

    fun toScreen(wx: Float, wy: Float, wz: Float = 0f): Offset {
        if (useTextureMapping) {
            val t = worldToTexel(wx, wy, wz)
            return texelToScreen(t.x, t.y)
        }
        val relY = wy - camY
        val perspective = 1f + (relY / 85f).coerceIn(-0.18f, 0.22f)
        val sx = screenCenterX + (wx - camX) * scale * perspective
        val sy = screenCenterY + relY * scale * 0.84f - wz * scale * 0.92f
        return Offset(sx, sy)
    }

    fun groundScale(wy: Float): Float {
        if (useTextureMapping) {
            val ny = wy / pitch.halfWidth
            val denom = (1f - kPersp * ny).coerceAtLeast(0.55f)
            return (pxPerMeterCenter / denom) * imgScale
        }
        val relY = wy - camY
        return scale * (1f + (relY / 85f).coerceIn(-0.18f, 0.22f))
    }
}

private fun DrawScope.drawStreetCageBorders(p: PitchProjector, pitch: PitchConfig) {
    val hl = pitch.halfLength
    val hw = pitch.halfWidth
    val ghw = pitch.halfGoalWidth
    val wallColor = Color(0x8894A3B8)
    val postColor = Color(0xFFE2E8F0)
    val w = (p.scale * 0.14f).coerceIn(2f, 4f)
    // Side walls
    drawLine(wallColor, p.toScreen(-hl, -hw, 0.7f), p.toScreen(hl, -hw, 0.7f), w)
    drawLine(wallColor, p.toScreen(-hl, hw, 0.7f), p.toScreen(hl, hw, 0.7f), w)
    // End walls beside goals
    drawLine(wallColor, p.toScreen(-hl, -hw, 0.7f), p.toScreen(-hl, -ghw, 0.7f), w)
    drawLine(wallColor, p.toScreen(-hl, ghw, 0.7f), p.toScreen(-hl, hw, 0.7f), w)
    drawLine(wallColor, p.toScreen(hl, -hw, 0.7f), p.toScreen(hl, -ghw, 0.7f), w)
    drawLine(wallColor, p.toScreen(hl, ghw, 0.7f), p.toScreen(hl, hw, 0.7f), w)
    for (cx in listOf(-hl, hl)) {
        for (cy in listOf(-hw, hw)) {
            drawLine(postColor, p.toScreen(cx, cy, 0f), p.toScreen(cx, cy, 1.1f), w * 0.9f)
        }
    }
}

private fun DrawScope.drawProceduralTurf(p: PitchProjector, snapshot: MatchSnapshot) {
    val pitch = snapshot.pitchConfig
    val surface = pitch.surface
    val (lightGrass, darkGrass) = when (surface) {
        PitchSurface.BEACH -> Color(0xFFE8C47E) to Color(0xFFDAB165)
        PitchSurface.STREET -> Color(0xFF474E57) to Color(0xFF3E444D)
        else -> Color(snapshot.homeClub.stadium.turfTintLightArgb) to Color(snapshot.homeClub.stadium.turfTintDarkArgb)
    }

    val apronPadX = 6f
    val apronPadY = 5f
    val tlApron = p.toScreen(-pitch.halfLength - apronPadX, -pitch.halfWidth - apronPadY)
    val trApron = p.toScreen(pitch.halfLength + apronPadX, -pitch.halfWidth - apronPadY)
    val brApron = p.toScreen(pitch.halfLength + apronPadX, pitch.halfWidth + apronPadY)
    val blApron = p.toScreen(-pitch.halfLength - apronPadX, pitch.halfWidth + apronPadY)

    val apronPath = Path().apply {
        moveTo(tlApron.x, tlApron.y)
        lineTo(trApron.x, trApron.y)
        lineTo(brApron.x, brApron.y)
        lineTo(blApron.x, blApron.y)
        close()
    }
    drawPath(apronPath, darkGrass)

    val cols = if (surface.isCompact) 8 else 14
    val rows = if (surface.isCompact) 6 else 9
    val colW = pitch.pitchLength / cols
    val rowH = pitch.pitchWidth / rows

    for (c in 0 until cols) {
        val x0 = -pitch.halfLength + c * colW
        val x1 = x0 + colW
        for (r in 0 until rows) {
            val y0 = -pitch.halfWidth + r * rowH
            val y1 = y0 + rowH
            val tl = p.toScreen(x0, y0)
            val tr = p.toScreen(x1, y0)
            val br = p.toScreen(x1, y1)
            val bl = p.toScreen(x0, y1)
            val tile = Path().apply {
                moveTo(tl.x, tl.y)
                lineTo(tr.x, tr.y)
                lineTo(br.x, br.y)
                lineTo(bl.x, bl.y)
                close()
            }
            drawPath(tile, if ((c + r) % 2 == 0) lightGrass else darkGrass)
        }
    }
}

private fun DrawScope.drawPitchLines(p: PitchProjector, pitch: PitchConfig) {
    val lineColor = if (pitch.surface == PitchSurface.BEACH) Color(0xCCFFFFFF) else Color(0xF5FFFFFF)
    val lineW = (p.scale * 0.16f).coerceIn(2.2f, 4.8f)
    val hl = pitch.halfLength
    val hw = pitch.halfWidth

    fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
        drawLine(lineColor, p.toScreen(x1, y1), p.toScreen(x2, y2), strokeWidth = lineW)
    }

    line(-hl, -hw, hl, -hw)
    line(hl, -hw, hl, hw)
    line(hl, hw, -hl, hw)
    line(-hl, hw, -hl, -hw)
    line(0f, -hw, 0f, hw)

    val centerR = if (pitch.surface.isCompact) 5.5f else PitchConstants.CENTER_CIRCLE_RADIUS
    drawProjectedArc(p, 0f, 0f, centerR, 0f, (2f * PI).toFloat(), lineColor, lineW)
    drawCircle(lineColor, radius = lineW * 1.4f, center = p.toScreen(0f, 0f))

    val lx = -hl
    line(lx, -pitch.halfPenaltyAreaWidth, lx + pitch.penaltyAreaLength, -pitch.halfPenaltyAreaWidth)
    line(lx + pitch.penaltyAreaLength, -pitch.halfPenaltyAreaWidth, lx + pitch.penaltyAreaLength, pitch.halfPenaltyAreaWidth)
    line(lx + pitch.penaltyAreaLength, pitch.halfPenaltyAreaWidth, lx, pitch.halfPenaltyAreaWidth)

    val rx = hl
    line(rx, -pitch.halfPenaltyAreaWidth, rx - pitch.penaltyAreaLength, -pitch.halfPenaltyAreaWidth)
    line(rx - pitch.penaltyAreaLength, -pitch.halfPenaltyAreaWidth, rx - pitch.penaltyAreaLength, pitch.halfPenaltyAreaWidth)
    line(rx - pitch.penaltyAreaLength, pitch.halfPenaltyAreaWidth, rx, pitch.halfPenaltyAreaWidth)

    drawCircle(lineColor, radius = lineW * 1.3f, center = p.toScreen(-pitch.penaltySpotX, 0f))
    drawCircle(lineColor, radius = lineW * 1.3f, center = p.toScreen(pitch.penaltySpotX, 0f))
}

private fun DrawScope.drawProjectedArc(
    p: PitchProjector,
    cx: Float,
    cy: Float,
    radius: Float,
    startAngle: Float,
    endAngle: Float,
    color: Color,
    strokeWidth: Float
) {
    val steps = 28
    val path = Path()
    for (i in 0..steps) {
        val a = startAngle + (endAngle - startAngle) * (i / steps.toFloat())
        val pt = p.toScreen(cx + cos(a) * radius, cy + sin(a) * radius)
        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
    }
    drawPath(path, color = color, style = Stroke(width = strokeWidth))
}

private fun DrawScope.drawGoalStructure(
    p: PitchProjector,
    pitch: PitchConfig,
    isLeft: Boolean,
    netRipple: Float,
    fullFrame: Boolean
) {
    val gx = if (isLeft) -pitch.halfLength else pitch.halfLength
    val backX = if (isLeft) gx - pitch.goalDepth else gx + pitch.goalDepth
    val hw = pitch.halfGoalWidth
    val gh = pitch.goalHeight

    val rippleOffset = if (netRipple > 0f) sin(netRipple * 28f) * 0.34f * netRipple else 0f

    val frontTopB = p.toScreen(gx, -hw, gh)
    val frontBottomB = p.toScreen(gx, -hw, 0f)
    val frontTopF = p.toScreen(gx, hw, gh)
    val frontBottomF = p.toScreen(gx, hw, 0f)

    val backTopB = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), -hw, gh * 0.72f)
    val backBottomB = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), -hw, 0f)
    val backTopF = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), hw, gh * 0.72f)
    val backBottomF = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), hw, 0f)

    if (!fullFrame) {
        // Subtle animated net shimmer on top of the pre-rendered 2014 stadium goal when a goal is scored
        if (netRipple > 0f) {
            val shimmerAlpha = (netRipple * 0.45f).coerceIn(0f, 0.45f)
            val rippleColor = Color.White.copy(alpha = shimmerAlpha)
            val netW = (p.scale * 0.06f).coerceAtLeast(1.2f)
            for (i in 0..8) {
                val t = i / 8f
                val y = -hw + t * pitch.goalWidth
                val ft = p.toScreen(gx, y, gh)
                val bt = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), y, gh * 0.72f)
                val bb = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), y, 0f)
                drawLine(rippleColor, ft, bt, netW)
                drawLine(rippleColor, bt, bb, netW)
            }
        }
        return
    }

    // Goal interior shadow (for Beach, Street, and procedural fallback)
    val shadowPath = Path().apply {
        moveTo(frontBottomB.x, frontBottomB.y)
        lineTo(backBottomB.x, backBottomB.y)
        lineTo(backBottomF.x, backBottomF.y)
        lineTo(frontBottomF.x, frontBottomF.y)
        close()
    }
    drawPath(shadowPath, Color(0x40000000))

    val netColor = Color(0xB8E2E8F0)
    val netW = (p.scale * 0.055f).coerceAtLeast(1f)
    for (i in 0..8) {
        val t = i / 8f
        val y = -hw + t * pitch.goalWidth
        val ft = p.toScreen(gx, y, gh)
        val bt = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), y, gh * 0.72f)
        val bb = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), y, 0f)
        drawLine(netColor, ft, bt, netW)
        drawLine(netColor, bt, bb, netW)
    }
    for (j in 0..5) {
        val z = (j / 5f) * gh * 0.72f
        val b1 = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), -hw, z)
        val b2 = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), hw, z)
        drawLine(netColor, b1, b2, netW)
        drawLine(netColor, p.toScreen(gx, -hw, z * 1.25f), b1, netW)
        drawLine(netColor, p.toScreen(gx, hw, z * 1.25f), b2, netW)
    }

    val postW = (p.scale * 0.24f).coerceIn(2.8f, 7.5f)
    drawLine(Color(0xFFE2E8F0), frontTopB, backTopB, postW * 0.55f)
    drawLine(Color(0xFFE2E8F0), frontTopF, backTopF, postW * 0.55f)
    drawLine(Color(0xFFCBD5E1), backTopB, backBottomB, postW * 0.5f)
    drawLine(Color(0xFFCBD5E1), backTopF, backBottomF, postW * 0.5f)
    drawLine(Color(0xFFCBD5E1), backTopB, backTopF, postW * 0.5f)
    drawLine(Color(0xFFCBD5E1), frontBottomB, backBottomB, postW * 0.45f)
    drawLine(Color(0xFFCBD5E1), frontBottomF, backBottomF, postW * 0.45f)

    drawLine(Color.White, frontBottomB, frontTopB, postW, cap = StrokeCap.Round)
    drawLine(Color.White, frontBottomF, frontTopF, postW, cap = StrokeCap.Round)
    drawLine(Color.White, frontTopB, frontTopF, postW, cap = StrokeCap.Round)
}

private fun DrawScope.drawStickmanPlayer(
    projector: PitchProjector,
    player: SimPlayer,
    kit: KitDesign,
    isControlled: Boolean,
    isNextSwitch: Boolean,
    isPassTarget: Boolean,
    isCareerStar: Boolean,
    activeChargeRatio: Float
) {
    val gScale = projector.groundScale(player.y)
    val basePos = projector.toScreen(player.x, player.y, 0f)

    if (isControlled || isCareerStar) {
        val ringColor = if (isCareerStar) BroadcastGold else ElectricLime
        val ringR = gScale * 1.05f
        drawOval(
            color = ringColor.copy(alpha = 0.22f),
            topLeft = Offset(basePos.x - ringR, basePos.y - ringR * 0.62f),
            size = Size(ringR * 2f, ringR * 1.24f)
        )
        val staminaFrac = (player.stamina / 100f).coerceIn(0f, 1f)
        val staminaColor = when {
            staminaFrac > 0.55f -> ringColor
            staminaFrac > 0.28f -> BroadcastGold
            else -> Color(0xFFEF4444)
        }
        drawArc(
            color = staminaColor,
            startAngle = -90f,
            sweepAngle = 360f * staminaFrac,
            useCenter = false,
            topLeft = Offset(basePos.x - ringR, basePos.y - ringR * 0.62f),
            size = Size(ringR * 2f, ringR * 1.24f),
            style = Stroke(width = (gScale * 0.15f).coerceAtLeast(2.2f))
        )
        val ax = basePos.x + cos(player.facingAngle) * ringR * 1.15f
        val ay = basePos.y + sin(player.facingAngle) * ringR * 0.72f
        drawCircle(ringColor, radius = (gScale * 0.20f).coerceAtLeast(2.6f), center = Offset(ax, ay))

        if (activeChargeRatio > 0.05f) {
            val barW = gScale * 2.4f
            val barH = (gScale * 0.34f).coerceAtLeast(4f)
            val barX = basePos.x - barW / 2f
            val barY = basePos.y + ringR * 0.85f
            drawRoundRect(
                color = Color(0xBB0B132B),
                topLeft = Offset(barX, barY),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f)
            )
            drawRect(
                color = Color(0x66FFFFFF),
                topLeft = Offset(barX + barW * 0.68f, barY),
                size = Size(barW * 0.20f, barH)
            )
            val fillColor = when {
                activeChargeRatio in 0.68f..0.88f -> ElectricLime
                activeChargeRatio > 0.88f -> Color(0xFFEF4444)
                else -> BroadcastCyan
            }
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(barX, barY),
                size = Size(barW * activeChargeRatio.coerceIn(0f, 1f), barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f)
            )
        }
    } else if (isPassTarget) {
        val ringR = gScale * 0.85f
        drawOval(
            color = Color(0xAAFFFFFF),
            topLeft = Offset(basePos.x - ringR, basePos.y - ringR * 0.55f),
            size = Size(ringR * 2f, ringR * 1.1f),
            style = Stroke(width = 1.8f)
        )
    } else if (isNextSwitch) {
        val ringR = gScale * 0.82f
        drawOval(
            color = BroadcastCyan.copy(alpha = 0.65f),
            topLeft = Offset(basePos.x - ringR, basePos.y - ringR * 0.52f),
            size = Size(ringR * 2f, ringR * 1.04f),
            style = Stroke(width = 1.6f)
        )
    }

    val shadowR = gScale * 0.82f
    drawOval(
        color = Color(0x5A0A1405),
        topLeft = Offset(basePos.x - shadowR * 0.7f, basePos.y - shadowR * 0.36f),
        size = Size(shadowR * 1.65f, shadowR * 0.88f)
    )

    val heightPx = gScale * 2.35f
    val headR = heightPx * 0.23f
    val torsoH = heightPx * 0.35f
    val torsoW = heightPx * 0.29f
    val limbW = (heightPx * 0.115f).coerceAtLeast(2.2f)

    val facingCos = cos(player.facingAngle)
    val sideDir = if (facingCos >= 0f) 1f else -1f

    val stride = when (player.animState) {
        AnimationState.RUN, AnimationState.SPRINT -> sin(player.runCyclePhase) * heightPx * 0.24f
        AnimationState.KICK, AnimationState.PASS -> heightPx * 0.28f
        AnimationState.SLIDE_TACKLE -> heightPx * 0.38f
        AnimationState.GK_DIVE -> heightPx * 0.35f
        else -> 0f
    }
    val bounce = when (player.animState) {
        AnimationState.RUN, AnimationState.SPRINT -> abs(cos(player.runCyclePhase)) * heightPx * 0.06f
        AnimationState.CELEBRATE -> abs(sin(player.runCyclePhase * 1.4f)) * heightPx * 0.28f
        else -> 0f
    }

    val bodyTiltDeg = when (player.animState) {
        AnimationState.SLIDE_TACKLE -> -44f * sideDir
        AnimationState.STUMBLE -> -28f * sideDir
        AnimationState.GK_DIVE -> 58f * sign(player.vy.takeIf { abs(it) > 0.1f } ?: 1f)
        AnimationState.SPRINT -> 11f * sideDir
        else -> 0f
    }

    val hipCenter = Offset(basePos.x, basePos.y - heightPx * 0.33f - bounce)
    val shoulderCenter = Offset(hipCenter.x, hipCenter.y - torsoH)
    val headCenter = Offset(shoulderCenter.x, shoulderCenter.y - headR * 1.02f)

    val isGk = player.role == PositionRole.GK
    val jerseyColor = if (isGk) Color(0xFF14181F) else kit.primaryColor
    val secondaryColor = if (isGk) Color(0xFF334155) else kit.secondaryColor
    val stickLimbColor = Color(0xFF111318)
    val bootColor = Color(0xFF0B0D10)

    rotate(degrees = bodyTiltDeg, pivot = hipCenter) {
        val hipL = Offset(hipCenter.x - torsoW * 0.22f, hipCenter.y)
        val hipR = Offset(hipCenter.x + torsoW * 0.22f, hipCenter.y)
        val footL = Offset(hipL.x - stride * 0.68f, basePos.y - bounce * 0.35f - max(0f, -stride) * 0.25f)
        val footR = Offset(hipR.x + stride * 0.78f, basePos.y - bounce * 0.35f - max(0f, stride) * 0.35f)

        drawLine(stickLimbColor, hipL, footL, strokeWidth = limbW, cap = StrokeCap.Round)
        drawLine(stickLimbColor, hipR, footR, strokeWidth = limbW, cap = StrokeCap.Round)
        drawCircle(bootColor, radius = limbW * 0.62f, center = footL)
        drawCircle(bootColor, radius = limbW * 0.62f, center = footR)

        drawRoundRect(
            color = if (isGk) Color(0xFF14181F) else kit.shortsColor,
            topLeft = Offset(hipCenter.x - torsoW * 0.48f, hipCenter.y - torsoH * 0.22f),
            size = Size(torsoW * 0.96f, torsoH * 0.32f),
            cornerRadius = CornerRadius(limbW * 0.5f, limbW * 0.5f)
        )

        val armSwing = stride * 0.75f
        val armRaise = when (player.animState) {
            AnimationState.THROW_IN -> -torsoH * 0.95f
            AnimationState.CELEBRATE -> -torsoH * 0.85f
            else -> torsoH * 0.52f
        }
        val shoulderL = Offset(shoulderCenter.x - torsoW * 0.48f, shoulderCenter.y + torsoH * 0.14f)
        val handL = if (player.animState == AnimationState.THROW_IN) {
            Offset(headCenter.x - headR * 0.35f, shoulderL.y + armRaise)
        } else {
            Offset(shoulderL.x - limbW * 0.85f + armSwing * 0.55f, shoulderL.y + armRaise)
        }
        drawLine(stickLimbColor, shoulderL, handL, strokeWidth = limbW * 0.85f, cap = StrokeCap.Round)

        val torsoTopLeft = Offset(shoulderCenter.x - torsoW * 0.5f, shoulderCenter.y)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(jerseyColor, jerseyColor.copy(alpha = 0.88f)),
                startY = torsoTopLeft.y,
                endY = torsoTopLeft.y + torsoH
            ),
            topLeft = torsoTopLeft,
            size = Size(torsoW, torsoH * 0.86f),
            cornerRadius = CornerRadius(torsoW * 0.32f, torsoW * 0.32f)
        )

        if (!isGk) {
            when (kit.pattern) {
                KitPattern.VERTICAL_STRIPES -> {
                    drawRect(
                        color = secondaryColor,
                        topLeft = Offset(shoulderCenter.x - torsoW * 0.14f, shoulderCenter.y + 1f),
                        size = Size(torsoW * 0.28f, torsoH * 0.82f)
                    )
                }
                KitPattern.HOOPS -> {
                    drawRect(
                        color = secondaryColor,
                        topLeft = Offset(torsoTopLeft.x, shoulderCenter.y + torsoH * 0.28f),
                        size = Size(torsoW, torsoH * 0.24f)
                    )
                }
                KitPattern.SASH -> {
                    drawLine(
                        color = secondaryColor,
                        start = Offset(torsoTopLeft.x + 2f, torsoTopLeft.y + 2f),
                        end = Offset(torsoTopLeft.x + torsoW - 2f, torsoTopLeft.y + torsoH * 0.8f),
                        strokeWidth = torsoW * 0.22f
                    )
                }
                KitPattern.SOLID -> Unit
            }
        }

        val shoulderR = Offset(shoulderCenter.x + torsoW * 0.48f, shoulderCenter.y + torsoH * 0.14f)
        val handR = if (player.animState == AnimationState.THROW_IN) {
            Offset(headCenter.x + headR * 0.35f, shoulderR.y + armRaise)
        } else {
            Offset(shoulderR.x + limbW * 0.85f - armSwing * 0.55f, shoulderR.y + armRaise)
        }
        drawLine(stickLimbColor, shoulderR, handR, strokeWidth = limbW * 0.85f, cap = StrokeCap.Round)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF475569), Color(0xFF0F131A), Color(0xFF05070A)),
                center = Offset(headCenter.x - headR * 0.28f, headCenter.y - headR * 0.28f),
                radius = headR * 1.4f
            ),
            radius = headR,
            center = headCenter
        )
        drawCircle(
            color = Color(0xCCFFFFFF),
            radius = (headR * 0.20f).coerceAtLeast(1.4f),
            center = Offset(headCenter.x - headR * 0.34f, headCenter.y - headR * 0.34f)
        )
    }

    if (isControlled || isCareerStar) {
        val triColor = if (isCareerStar) BroadcastGold else Color(0xFF1F2937)
        val triRim = if (isCareerStar) Color.White else ElectricLime
        val triH = gScale * 0.58f
        val triW = gScale * 0.52f
        val tipY = headCenter.y - headR - gScale * 0.32f
        val triPath = Path().apply {
            moveTo(headCenter.x, tipY)
            lineTo(headCenter.x - triW * 0.5f, tipY - triH)
            lineTo(headCenter.x + triW * 0.5f, tipY - triH)
            close()
        }
        drawPath(triPath, triColor)
        drawPath(triPath, triRim, style = Stroke(width = 1.6f))
    }

    if (player.yellowCards > 0) {
        drawRect(
            color = BroadcastGold,
            topLeft = Offset(headCenter.x + headR * 0.85f, headCenter.y - headR),
            size = Size(5f, 7f)
        )
    }
}

private fun DrawScope.drawSoccerBall(
    p: PitchProjector,
    ball: SimBall,
    trail: List<Pair<Float, Float>>
) {
    val groundPos = p.toScreen(ball.x, ball.y, 0f)
    val ballPos = p.toScreen(ball.x, ball.y, ball.z)
    val r = (p.groundScale(ball.y) * 0.42f).coerceIn(4.5f, 12.5f)

    if (trail.size >= 2) {
        trail.forEachIndexed { idx, (tx, ty) ->
            val alpha = ((idx + 1).toFloat() / trail.size) * 0.25f
            val tp = p.toScreen(tx, ty, ball.z * 0.6f)
            drawCircle(Color.White.copy(alpha = alpha), radius = r * (0.45f + 0.4f * (idx.toFloat() / trail.size)), center = tp)
        }
    }

    val shadowScale = (1f - (ball.z / 9f)).coerceIn(0.45f, 1f)
    drawOval(
        color = Color(0x66060D03),
        topLeft = Offset(groundPos.x - r * shadowScale, groundPos.y - r * 0.55f * shadowScale),
        size = Size(r * 2.0f * shadowScale, r * 1.05f * shadowScale)
    )

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFFE2E8F0), Color(0xFF94A3B8)),
            center = Offset(ballPos.x - r * 0.28f, ballPos.y - r * 0.28f),
            radius = r * 1.55f
        ),
        radius = r,
        center = ballPos
    )

    rotate(degrees = (ball.rollAngle * 57.3f) % 360f, pivot = ballPos) {
        drawCircle(Color(0xFF0F172A), radius = r * 0.29f, center = ballPos)
        for (i in 0 until 5) {
            val a = i * (2f * PI.toFloat() / 5f)
            val px = ballPos.x + cos(a) * r * 0.72f
            val py = ballPos.y + sin(a) * r * 0.72f
            drawCircle(Color(0xFF1E293B), radius = r * 0.19f, center = Offset(px, py))
        }
    }

    drawCircle(
        color = Color(0x770F172A),
        radius = r,
        center = ballPos,
        style = Stroke(width = 1.1f)
    )
}
