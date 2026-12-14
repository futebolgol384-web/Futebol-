package com.example.ui.match

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.*
import com.example.engine.*
import com.example.model.KitDesign
import com.example.model.KitPattern
import com.example.model.PositionRole
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.BroadcastGold
import com.example.ui.theme.ElectricLime
import kotlin.math.*

@Composable
fun StickmanPitchCanvas(
    snapshot: MatchSnapshot,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // Landscape-first Stickman Soccer framing (and clean adaptive fit in portrait)
        val isLandscape = w >= h
        val visibleSpanMeters = if (isLandscape) 64f / snapshot.cameraZoom else 56f / snapshot.cameraZoom
        val scale = (w / visibleSpanMeters).coerceIn(7f, 28f)

        val projector = PitchProjector(
            screenCenterX = w * 0.5f,
            screenCenterY = h * (if (isLandscape) 0.50f else 0.44f),
            camX = snapshot.cameraX,
            camY = snapshot.cameraY,
            scale = scale
        )

        // 1. Outer grass surround
        drawRect(color = Color(0xFF4C801B))

        // 2. Checkered Stickman Soccer mowed turf & sunlight glow
        drawCheckeredTurf(projector, snapshot)

        // 3. Crisp bright white pitch lines
        drawPitchLines(projector)

        // 4. Depth-sorted Goals, Stickman Players, and Ball
        val depthItems = mutableListOf<Pair<Float, () -> Unit>>()

        depthItems.add(-0.1f to {
            drawGoalStructure(
                projector,
                isLeft = true,
                netRipple = if (snapshot.ball.netRippleSide == TeamSide.HOME) snapshot.ball.netRippleTimer else 0f
            )
        })
        depthItems.add(0.1f to {
            drawGoalStructure(
                projector,
                isLeft = false,
                netRipple = if (snapshot.ball.netRippleSide == TeamSide.AWAY) snapshot.ball.netRippleTimer else 0f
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

        // 5. Subtle stadium edge vignette matching reference screenshot
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0x400A1405)),
                center = Offset(w * 0.5f, h * 0.48f),
                radius = max(w, h) * 0.78f
            )
        )
    }
}

private class PitchProjector(
    private val screenCenterX: Float,
    private val screenCenterY: Float,
    private val camX: Float,
    private val camY: Float,
    val scale: Float
) {
    private val ySquash = 0.84f

    fun toScreen(wx: Float, wy: Float, wz: Float = 0f): Offset {
        val relY = wy - camY
        val perspective = 1f + (relY / 85f).coerceIn(-0.18f, 0.22f)
        val sx = screenCenterX + (wx - camX) * scale * perspective
        val sy = screenCenterY + relY * scale * ySquash - wz * scale * 0.92f
        return Offset(sx, sy)
    }

    fun groundScale(wy: Float): Float {
        val relY = wy - camY
        return scale * (1f + (relY / 85f).coerceIn(-0.18f, 0.22f))
    }
}

private fun DrawScope.drawCheckeredTurf(p: PitchProjector, snapshot: MatchSnapshot) {
    val stadium = snapshot.homeClub.stadium
    val lightGrass = Color(stadium.turfTintLightArgb)
    val darkGrass = Color(stadium.turfTintDarkArgb)

    // Outer turf apron
    val apronPadX = 8f
    val apronPadY = 6.5f
    val tlApron = p.toScreen(-PitchConstants.HALF_LENGTH - apronPadX, -PitchConstants.HALF_WIDTH - apronPadY)
    val trApron = p.toScreen(PitchConstants.HALF_LENGTH + apronPadX, -PitchConstants.HALF_WIDTH - apronPadY)
    val brApron = p.toScreen(PitchConstants.HALF_LENGTH + apronPadX, PitchConstants.HALF_WIDTH + apronPadY)
    val blApron = p.toScreen(-PitchConstants.HALF_LENGTH - apronPadX, PitchConstants.HALF_WIDTH + apronPadY)

    val apronPath = Path().apply {
        moveTo(tlApron.x, tlApron.y)
        lineTo(trApron.x, trApron.y)
        lineTo(brApron.x, brApron.y)
        lineTo(blApron.x, blApron.y)
        close()
    }
    drawPath(apronPath, darkGrass)

    // Classic Stickman Soccer 2014 checkerboard mowed squares (14 cols x 9 rows)
    val cols = 14
    val rows = 9
    val colW = PitchConstants.PITCH_LENGTH / cols
    val rowH = PitchConstants.PITCH_WIDTH / rows

    for (c in 0 until cols) {
        val x0 = -PitchConstants.HALF_LENGTH + c * colW
        val x1 = x0 + colW
        for (r in 0 until rows) {
            val y0 = -PitchConstants.HALF_WIDTH + r * rowH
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

    // Warm sunlit center sheen
    val midCenter = p.toScreen(0f, 0f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x26FFFBE0), Color.Transparent),
            center = midCenter,
            radius = p.scale * 46f
        ),
        radius = p.scale * 46f,
        center = midCenter
    )
}

private fun DrawScope.drawPitchLines(p: PitchProjector) {
    val lineColor = Color(0xF5FFFFFF)
    val lineW = (p.scale * 0.16f).coerceIn(2.2f, 4.8f)

    fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
        drawLine(lineColor, p.toScreen(x1, y1), p.toScreen(x2, y2), strokeWidth = lineW)
    }

    // Outer boundary
    line(-PitchConstants.HALF_LENGTH, -PitchConstants.HALF_WIDTH, PitchConstants.HALF_LENGTH, -PitchConstants.HALF_WIDTH)
    line(PitchConstants.HALF_LENGTH, -PitchConstants.HALF_WIDTH, PitchConstants.HALF_LENGTH, PitchConstants.HALF_WIDTH)
    line(PitchConstants.HALF_LENGTH, PitchConstants.HALF_WIDTH, -PitchConstants.HALF_LENGTH, PitchConstants.HALF_WIDTH)
    line(-PitchConstants.HALF_LENGTH, PitchConstants.HALF_WIDTH, -PitchConstants.HALF_LENGTH, -PitchConstants.HALF_WIDTH)

    // Halfway line
    line(0f, -PitchConstants.HALF_WIDTH, 0f, PitchConstants.HALF_WIDTH)

    // Center circle & spot
    drawProjectedArc(p, 0f, 0f, PitchConstants.CENTER_CIRCLE_RADIUS, 0f, (2f * PI).toFloat(), lineColor, lineW)
    drawCircle(lineColor, radius = lineW * 1.4f, center = p.toScreen(0f, 0f))

    // Left Penalty Box & 6-yard Box
    val lx = -PitchConstants.HALF_LENGTH
    line(lx, -PitchConstants.HALF_PENALTY_AREA_WIDTH, lx + PitchConstants.PENALTY_AREA_LENGTH, -PitchConstants.HALF_PENALTY_AREA_WIDTH)
    line(lx + PitchConstants.PENALTY_AREA_LENGTH, -PitchConstants.HALF_PENALTY_AREA_WIDTH, lx + PitchConstants.PENALTY_AREA_LENGTH, PitchConstants.HALF_PENALTY_AREA_WIDTH)
    line(lx + PitchConstants.PENALTY_AREA_LENGTH, PitchConstants.HALF_PENALTY_AREA_WIDTH, lx, PitchConstants.HALF_PENALTY_AREA_WIDTH)

    line(lx, -PitchConstants.HALF_GOAL_AREA_WIDTH, lx + PitchConstants.GOAL_AREA_LENGTH, -PitchConstants.HALF_GOAL_AREA_WIDTH)
    line(lx + PitchConstants.GOAL_AREA_LENGTH, -PitchConstants.HALF_GOAL_AREA_WIDTH, lx + PitchConstants.GOAL_AREA_LENGTH, PitchConstants.HALF_GOAL_AREA_WIDTH)
    line(lx + PitchConstants.GOAL_AREA_LENGTH, PitchConstants.HALF_GOAL_AREA_WIDTH, lx, PitchConstants.HALF_GOAL_AREA_WIDTH)

    // Right Penalty Box & 6-yard Box
    val rx = PitchConstants.HALF_LENGTH
    line(rx, -PitchConstants.HALF_PENALTY_AREA_WIDTH, rx - PitchConstants.PENALTY_AREA_LENGTH, -PitchConstants.HALF_PENALTY_AREA_WIDTH)
    line(rx - PitchConstants.PENALTY_AREA_LENGTH, -PitchConstants.HALF_PENALTY_AREA_WIDTH, rx - PitchConstants.PENALTY_AREA_LENGTH, PitchConstants.HALF_PENALTY_AREA_WIDTH)
    line(rx - PitchConstants.PENALTY_AREA_LENGTH, PitchConstants.HALF_PENALTY_AREA_WIDTH, rx, PitchConstants.HALF_PENALTY_AREA_WIDTH)

    line(rx, -PitchConstants.HALF_GOAL_AREA_WIDTH, rx - PitchConstants.GOAL_AREA_LENGTH, -PitchConstants.HALF_GOAL_AREA_WIDTH)
    line(rx - PitchConstants.GOAL_AREA_LENGTH, -PitchConstants.HALF_GOAL_AREA_WIDTH, rx - PitchConstants.GOAL_AREA_LENGTH, PitchConstants.HALF_GOAL_AREA_WIDTH)
    line(rx - PitchConstants.GOAL_AREA_LENGTH, PitchConstants.HALF_GOAL_AREA_WIDTH, rx, PitchConstants.HALF_GOAL_AREA_WIDTH)

    // Penalty spots & arcs
    drawCircle(lineColor, radius = lineW * 1.3f, center = p.toScreen(-PitchConstants.PENALTY_SPOT_X, 0f))
    drawCircle(lineColor, radius = lineW * 1.3f, center = p.toScreen(PitchConstants.PENALTY_SPOT_X, 0f))
    drawProjectedArc(p, -PitchConstants.PENALTY_SPOT_X, 0f, 9.15f, -0.92f, 0.92f, lineColor, lineW)
    drawProjectedArc(p, PitchConstants.PENALTY_SPOT_X, 0f, 9.15f, PI.toFloat() - 0.92f, PI.toFloat() + 0.92f, lineColor, lineW)

    // Corner arcs
    drawProjectedArc(p, -PitchConstants.HALF_LENGTH, -PitchConstants.HALF_WIDTH, PitchConstants.CORNER_ARC_RADIUS, 0f, (PI / 2).toFloat(), lineColor, lineW)
    drawProjectedArc(p, PitchConstants.HALF_LENGTH, -PitchConstants.HALF_WIDTH, PitchConstants.CORNER_ARC_RADIUS, (PI / 2).toFloat(), PI.toFloat(), lineColor, lineW)
    drawProjectedArc(p, PitchConstants.HALF_LENGTH, PitchConstants.HALF_WIDTH, PitchConstants.CORNER_ARC_RADIUS, PI.toFloat(), (1.5 * PI).toFloat(), lineColor, lineW)
    drawProjectedArc(p, -PitchConstants.HALF_LENGTH, PitchConstants.HALF_WIDTH, PitchConstants.CORNER_ARC_RADIUS, (1.5 * PI).toFloat(), (2 * PI).toFloat(), lineColor, lineW)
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
    isLeft: Boolean,
    netRipple: Float
) {
    val gx = if (isLeft) -PitchConstants.HALF_LENGTH else PitchConstants.HALF_LENGTH
    val backX = if (isLeft) gx - PitchConstants.GOAL_DEPTH else gx + PitchConstants.GOAL_DEPTH
    val hw = PitchConstants.HALF_GOAL_WIDTH
    val gh = PitchConstants.GOAL_HEIGHT

    val rippleOffset = if (netRipple > 0f) sin(netRipple * 28f) * 0.30f * netRipple else 0f

    val frontTopB = p.toScreen(gx, -hw, gh)
    val frontBottomB = p.toScreen(gx, -hw, 0f)
    val frontTopF = p.toScreen(gx, hw, gh)
    val frontBottomF = p.toScreen(gx, hw, 0f)

    val backTopB = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), -hw, gh * 0.72f)
    val backBottomB = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), -hw, 0f)
    val backTopF = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), hw, gh * 0.72f)
    val backBottomF = p.toScreen(backX + (if (isLeft) -rippleOffset else rippleOffset), hw, 0f)

    // Goal interior shadow
    val shadowPath = Path().apply {
        moveTo(frontBottomB.x, frontBottomB.y)
        lineTo(backBottomB.x, backBottomB.y)
        lineTo(backBottomF.x, backBottomF.y)
        lineTo(frontBottomF.x, frontBottomF.y)
        close()
    }
    drawPath(shadowPath, Color(0x44000000))

    // Dense silver net mesh matching reference screenshot
    val netColor = Color(0xAAE2E8F0)
    val netW = (p.scale * 0.055f).coerceAtLeast(1f)
    for (i in 0..8) {
        val t = i / 8f
        val y = -hw + t * PitchConstants.GOAL_WIDTH
        val ft = p.toScreen(gx, y, gh)
        val bt = p.toScreen(backX, y, gh * 0.72f)
        val bb = p.toScreen(backX, y, 0f)
        drawLine(netColor, ft, bt, netW)
        drawLine(netColor, bt, bb, netW)
    }
    for (j in 0..5) {
        val z = (j / 5f) * gh * 0.72f
        val b1 = p.toScreen(backX, -hw, z)
        val b2 = p.toScreen(backX, hw, z)
        drawLine(netColor, b1, b2, netW)
        // Side net horizontal ribs
        drawLine(netColor, p.toScreen(gx, -hw, z * 1.25f), b1, netW)
        drawLine(netColor, p.toScreen(gx, hw, z * 1.25f), b2, netW)
    }

    // White angled side-supports & back frame
    val postW = (p.scale * 0.24f).coerceIn(2.8f, 7.5f)
    drawLine(Color(0xFFE2E8F0), frontTopB, backTopB, postW * 0.55f)
    drawLine(Color(0xFFE2E8F0), frontTopF, backTopF, postW * 0.55f)
    drawLine(Color(0xFFCBD5E1), backTopB, backBottomB, postW * 0.5f)
    drawLine(Color(0xFFCBD5E1), backTopF, backBottomF, postW * 0.5f)
    drawLine(Color(0xFFCBD5E1), backTopB, backTopF, postW * 0.5f)
    drawLine(Color(0xFFCBD5E1), frontBottomB, backBottomB, postW * 0.45f)
    drawLine(Color(0xFFCBD5E1), frontBottomF, backBottomF, postW * 0.45f)

    // Main front white goalposts & crossbar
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

    // 1. Ground ring & EA FC tactical indicators
    if (isControlled || isCareerStar) {
        val ringColor = if (isCareerStar) BroadcastGold else ElectricLime
        val ringR = gScale * 1.05f
        drawOval(
            color = ringColor.copy(alpha = 0.22f),
            topLeft = Offset(basePos.x - ringR, basePos.y - ringR * 0.62f),
            size = Size(ringR * 2f, ringR * 1.24f)
        )
        // Stamina arc around active player (EA FC style)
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
        // Aim direction arrow dot on ring
        val ax = basePos.x + cos(player.facingAngle) * ringR * 1.15f
        val ay = basePos.y + sin(player.facingAngle) * ringR * 0.72f
        drawCircle(ringColor, radius = (gScale * 0.20f).coerceAtLeast(2.6f), center = Offset(ax, ay))

        // EA FC Power Charge Bar right below player when charging a pass/shot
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
            // Sweet-spot tick (0.68..0.88)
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

    // 2. Soft dark oval shadow directly under feet (matching reference)
    val shadowR = gScale * 0.82f
    drawOval(
        color = Color(0x5A0A1405),
        topLeft = Offset(basePos.x - shadowR * 0.7f, basePos.y - shadowR * 0.36f),
        size = Size(shadowR * 1.65f, shadowR * 0.88f)
    )

    // 3. Stickman proportions matching Stickman Soccer 2014 screenshot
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
        AnimationState.CELEBRATE -> abs(sin(player.runCyclePhase * 1.4f)) * heightPx * 0.14f
        else -> 0f
    }

    val bodyTiltDeg = when (player.animState) {
        AnimationState.SLIDE_TACKLE -> -44f * sideDir
        AnimationState.GK_DIVE -> 58f * sign(player.vy.takeIf { abs(it) > 0.1f } ?: 1f)
        AnimationState.SPRINT -> 11f * sideDir
        else -> 0f
    }

    val hipCenter = Offset(basePos.x, basePos.y - heightPx * 0.33f - bounce)
    val shoulderCenter = Offset(hipCenter.x, hipCenter.y - torsoH)
    val headCenter = Offset(shoulderCenter.x, shoulderCenter.y - headR * 1.02f)

    // Goalkeeper wears sleek dark kit like the reference screenshot; outfielders wear team kit
    val isGk = player.role == PositionRole.GK
    val jerseyColor = if (isGk) Color(0xFF14181F) else kit.primaryColor
    val secondaryColor = if (isGk) Color(0xFF334155) else kit.secondaryColor
    val stickLimbColor = Color(0xFF111318) // Iconic black stickman arms & legs!
    val bootColor = Color(0xFF0B0D10)

    rotate(degrees = bodyTiltDeg, pivot = hipCenter) {
        // Articulated Black Stickman Legs
        val hipL = Offset(hipCenter.x - torsoW * 0.22f, hipCenter.y)
        val hipR = Offset(hipCenter.x + torsoW * 0.22f, hipCenter.y)
        val footL = Offset(hipL.x - stride * 0.68f, basePos.y - bounce * 0.35f - max(0f, -stride) * 0.25f)
        val footR = Offset(hipR.x + stride * 0.78f, basePos.y - bounce * 0.35f - max(0f, stride) * 0.35f)

        drawLine(stickLimbColor, hipL, footL, strokeWidth = limbW, cap = StrokeCap.Round)
        drawLine(stickLimbColor, hipR, footR, strokeWidth = limbW, cap = StrokeCap.Round)
        drawCircle(bootColor, radius = limbW * 0.62f, center = footL)
        drawCircle(bootColor, radius = limbW * 0.62f, center = footR)

        // Shorts
        drawRoundRect(
            color = if (isGk) Color(0xFF14181F) else kit.shortsColor,
            topLeft = Offset(hipCenter.x - torsoW * 0.48f, hipCenter.y - torsoH * 0.22f),
            size = Size(torsoW * 0.96f, torsoH * 0.32f),
            cornerRadius = CornerRadius(limbW * 0.5f, limbW * 0.5f)
        )

        // Back Black Stickman Arm
        val armSwing = stride * 0.75f
        val armRaise = if (player.animState == AnimationState.CELEBRATE) -torsoH * 0.85f else torsoH * 0.52f
        val shoulderL = Offset(shoulderCenter.x - torsoW * 0.48f, shoulderCenter.y + torsoH * 0.14f)
        val handL = Offset(shoulderL.x - limbW * 0.85f + armSwing * 0.55f, shoulderL.y + armRaise)
        drawLine(stickLimbColor, shoulderL, handL, strokeWidth = limbW * 0.85f, cap = StrokeCap.Round)

        // Compact Shaded Team Torso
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

        // Front Black Stickman Arm
        val shoulderR = Offset(shoulderCenter.x + torsoW * 0.48f, shoulderCenter.y + torsoH * 0.14f)
        val handR = Offset(shoulderR.x + limbW * 0.85f - armSwing * 0.55f, shoulderR.y + armRaise)
        drawLine(stickLimbColor, shoulderR, handR, strokeWidth = limbW * 0.85f, cap = StrokeCap.Round)

        // Iconic Glossy Black 3D Stickman Sphere Head with White Specular Highlight!
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF475569), Color(0xFF0F131A), Color(0xFF05070A)),
                center = Offset(headCenter.x - headR * 0.28f, headCenter.y - headR * 0.28f),
                radius = headR * 1.4f
            ),
            radius = headR,
            center = headCenter
        )
        // Specular highlight dot on top-left of glossy head (exact Stickman Soccer 2014 detail)
        drawCircle(
            color = Color(0xCCFFFFFF),
            radius = (headR * 0.20f).coerceAtLeast(1.4f),
            center = Offset(headCenter.x - headR * 0.34f, headCenter.y - headR * 0.34f)
        )
    }

    // 4. Floating 3D Inverted Triangle Marker above controlled player (exact match to screenshot!)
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

    // Subtle motion speed trail
    if (trail.size >= 2) {
        trail.forEachIndexed { idx, (tx, ty) ->
            val alpha = ((idx + 1).toFloat() / trail.size) * 0.25f
            val tp = p.toScreen(tx, ty, ball.z * 0.6f)
            drawCircle(Color.White.copy(alpha = alpha), radius = r * (0.45f + 0.4f * (idx.toFloat() / trail.size)), center = tp)
        }
    }

    // Ground shadow
    val shadowScale = (1f - (ball.z / 9f)).coerceIn(0.45f, 1f)
    drawOval(
        color = Color(0x66060D03),
        topLeft = Offset(groundPos.x - r * shadowScale, groundPos.y - r * 0.55f * shadowScale),
        size = Size(r * 2.0f * shadowScale, r * 1.05f * shadowScale)
    )

    // Ball sphere
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFFE2E8F0), Color(0xFF94A3B8)),
            center = Offset(ballPos.x - r * 0.28f, ballPos.y - r * 0.28f),
            radius = r * 1.55f
        ),
        radius = r,
        center = ballPos
    )

    // Classic pentagon patches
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
