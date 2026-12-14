package com.example.ui.match

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ActionTrigger
import com.example.engine.InputState
import com.example.model.ControlSettings
import com.example.ui.theme.*
import kotlin.math.hypot

/**
 * Multi-touch mobile game controls:
 * - Left 360-degree responsive virtual analog stick
 * - Right contextual Attack (Pass, Shoot, Through, Cross, Sprint, Dribble) & Defense (Press, Tackle, Slide, Switch) buttons
 * - Supports simultaneous touches + customizable scale, opacity, and offset
 */
@Composable
fun TouchControlsOverlay(
    isAttacking: Boolean,
    controlSettings: ControlSettings,
    onInputUpdate: (InputState) -> Unit,
    modifier: Modifier = Modifier
) {
    var moveX by remember { mutableFloatStateOf(0f) }
    var moveY by remember { mutableFloatStateOf(0f) }
    var isSprinting by remember { mutableStateOf(false) }
    var isPressing by remember { mutableStateOf(false) }
    var isDribbling by remember { mutableStateOf(false) }
    var shotModifier by remember { mutableIntStateOf(0) } // 0 = Normal, 1 = Finesse, 2 = Chip
    var activeChargeRatio by remember { mutableFloatStateOf(0f) }

    // Single-frame triggers queued until next tick
    var queuedPass by remember { mutableStateOf<ActionTrigger?>(null) }
    var queuedShoot by remember { mutableStateOf<ActionTrigger?>(null) }
    var queuedThrough by remember { mutableStateOf<ActionTrigger?>(null) }
    var queuedCross by remember { mutableStateOf<ActionTrigger?>(null) }
    var queuedSwitch by remember { mutableStateOf(false) }
    var queuedStandTackle by remember { mutableStateOf(false) }
    var queuedSlideTackle by remember { mutableStateOf(false) }

    // Push live input state whenever continuous inputs or triggers change
    LaunchedEffect(
        moveX, moveY, isSprinting, isPressing, isDribbling, activeChargeRatio,
        queuedPass, queuedShoot, queuedThrough, queuedCross,
        queuedSwitch, queuedStandTackle, queuedSlideTackle
    ) {
        onInputUpdate(
            InputState(
                moveX = moveX,
                moveY = moveY,
                sprint = isSprinting,
                press = isPressing,
                skillDribble = isDribbling,
                activeChargeRatio = activeChargeRatio,
                passAction = queuedPass,
                shootAction = queuedShoot,
                throughAction = queuedThrough,
                crossAction = queuedCross,
                switchRequested = queuedSwitch,
                standTackleRequested = queuedStandTackle,
                slideTackleRequested = queuedSlideTackle
            )
        )
        // Consume one-shot triggers after dispatching
        if (queuedPass != null) queuedPass = null
        if (queuedShoot != null) queuedShoot = null
        if (queuedThrough != null) queuedThrough = null
        if (queuedCross != null) queuedCross = null
        if (queuedSwitch) queuedSwitch = false
        if (queuedStandTackle) queuedStandTackle = false
        if (queuedSlideTackle) queuedSlideTackle = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .alpha(controlSettings.opacity)
    ) {
        // LEFT: 360 Analog Stick
        VirtualAnalogStick(
            sizeDp = (132f * controlSettings.analogScale).dp,
            onMove = { dx, dy ->
                moveX = dx
                moveY = dy
            },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = controlSettings.analogOffsetX.dp, y = controlSettings.analogOffsetY.dp)
                .testTag("virtual_analog_stick")
        )

        // RIGHT: Contextual Action Cluster
        val btnScale = controlSettings.buttonsScale
        val btnSize = (56f * btnScale).dp
        val largeBtnSize = (64f * btnScale).dp

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = controlSettings.buttonsOffsetX.dp, y = controlSettings.buttonsOffsetY.dp)
                .width((212f * btnScale).dp)
                .height((168f * btnScale).dp)
        ) {
            // SPRINT (Always available at top-right)
            HoldActionButton(
                label = "CORRER",
                color = BroadcastGold,
                size = btnSize,
                isActive = isSprinting,
                onHoldChanged = { isSprinting = it },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("btn_sprint")
            )

            if (isAttacking) {
                // DRIBBLE / SHIELD (hold) + tap cycles FINESSE / CHIP shot modifier
                HoldActionButton(
                    label = when (shotModifier) {
                        1 -> "COLOC."
                        2 -> "CAVAD."
                        else -> "DRIBLE"
                    },
                    color = BroadcastCyan,
                    size = (50f * btnScale).dp,
                    isActive = isDribbling || shotModifier != 0,
                    onHoldChanged = { holding ->
                        isDribbling = holding
                        if (holding) shotModifier = (shotModifier + 1) % 3
                    },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (16f * btnScale).dp, y = (4f * btnScale).dp)
                        .testTag("btn_dribble")
                )

                // CROSS (Left-middle)
                ChargeActionButton(
                    label = "CRUZ.",
                    color = Color(0xFF38BDF8),
                    size = btnSize,
                    onCharging = { activeChargeRatio = it },
                    onRelease = { power -> activeChargeRatio = 0f; queuedCross = ActionTrigger(power) },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(y = (8f * btnScale).dp)
                        .testTag("btn_cross")
                )

                // THROUGH BALL (Top-center)
                ChargeActionButton(
                    label = "LANÇ.",
                    color = Color(0xFFA855F7),
                    size = btnSize,
                    onCharging = { activeChargeRatio = it },
                    onRelease = { power -> activeChargeRatio = 0f; queuedThrough = ActionTrigger(power) },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(x = (-6f * btnScale).dp)
                        .testTag("btn_through")
                )

                // PASS (Bottom-center)
                ChargeActionButton(
                    label = "PASSE",
                    color = ElectricLime,
                    size = largeBtnSize,
                    onCharging = { activeChargeRatio = it },
                    onRelease = { power -> activeChargeRatio = 0f; queuedPass = ActionTrigger(power) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(x = (-10f * btnScale).dp)
                        .testTag("btn_pass")
                )

                // SHOOT (Bottom-right)
                ChargeActionButton(
                    label = when (shotModifier) {
                        1 -> "COLOC."
                        2 -> "CAVAD."
                        else -> "CHUTE"
                    },
                    color = BroadcastCrimson,
                    size = largeBtnSize,
                    onCharging = { activeChargeRatio = it },
                    onRelease = { power ->
                        activeChargeRatio = 0f
                        queuedShoot = ActionTrigger(
                            power = power,
                            finesse = shotModifier == 1,
                            chip = shotModifier == 2,
                            lowDriven = isSprinting && power > 0.78f && shotModifier == 0
                        )
                        shotModifier = 0
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .testTag("btn_shoot")
                )
            } else {
                // DEFENSE CLUSTER
                // SWITCH PLAYER (Top-center)
                TapActionButton(
                    label = "TROCAR",
                    color = BroadcastCyan,
                    size = btnSize,
                    onTap = { queuedSwitch = true },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(x = (-14f * btnScale).dp)
                        .testTag("btn_switch")
                )

                // SLIDE TACKLE (Center-left)
                TapActionButton(
                    label = "CARRINHO",
                    color = BroadcastOrange,
                    size = btnSize,
                    onTap = { queuedSlideTackle = true },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(y = (14f * btnScale).dp)
                        .testTag("btn_slide_tackle")
                )

                // PRESS (Bottom-center)
                HoldActionButton(
                    label = "PRESSÃO",
                    color = ElectricLime,
                    size = largeBtnSize,
                    isActive = isPressing,
                    onHoldChanged = { isPressing = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(x = (-10f * btnScale).dp)
                        .testTag("btn_press")
                )

                // STAND TACKLE (Bottom-right)
                TapActionButton(
                    label = "DESARME",
                    color = BroadcastCrimson,
                    size = largeBtnSize,
                    onTap = { queuedStandTackle = true },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .testTag("btn_tackle")
                )
            }
        }
    }
}

@Composable
private fun VirtualAnalogStick(
    sizeDp: Dp,
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(sizeDp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxRadius = (size.width / 2f) * 0.72f

                    fun updateFromPos(pos: Offset) {
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val dist = hypot(dx, dy)
                        val clamped = dist.coerceAtMost(maxRadius)
                        val nx = if (dist > 4f) (dx / dist) * (clamped / maxRadius) else 0f
                        val ny = if (dist > 4f) (dy / dist) * (clamped / maxRadius) else 0f
                        knobOffset = if (dist > 1f) Offset((dx / dist) * clamped, (dy / dist) * clamped) else Offset.Zero
                        onMove(nx, ny)
                    }

                    updateFromPos(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            knobOffset = Offset.Zero
                            onMove(0f, 0f)
                            break
                        }
                        change.consume()
                        updateFromPos(change.position)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f - 4f
            drawCircle(
                color = Color(0x3D0B132B),
                radius = r,
                center = c
            )
            drawCircle(
                color = Color(0x88FFFFFF),
                radius = r,
                center = c,
                style = Stroke(width = 2.5f)
            )
            // Subtle directional ticks
            drawCircle(
                color = Color(0x33FFFFFF),
                radius = r * 0.55f,
                center = c,
                style = Stroke(width = 1.5f)
            )
            // Inner thumb nub
            val nubCenter = c + knobOffset
            drawCircle(
                color = ElectricLime.copy(alpha = 0.88f),
                radius = r * 0.36f,
                center = nubCenter
            )
            drawCircle(
                color = Color.White,
                radius = r * 0.36f,
                center = nubCenter,
                style = Stroke(width = 2f)
            )
        }
    }
}

@Composable
private fun ChargeActionButton(
    label: String,
    color: Color,
    size: Dp,
    onCharging: (Float) -> Unit,
    onRelease: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    var charge by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            charge = 0.25f
            onCharging(charge)
            while (isPressed) {
                kotlinx.coroutines.delay(16L)
                charge = (charge + 0.028f).coerceAtMost(1.0f)
                onCharging(charge)
            }
        } else {
            charge = 0f
            onCharging(0f)
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (isPressed) color.copy(alpha = 0.92f) else Color(0x660B132B))
            .border(
                width = if (isPressed) 3.dp else 2.dp,
                color = if (isPressed) Color.White else color,
                shape = CircleShape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            val finalPower = charge.coerceIn(0.25f, 1.0f)
                            isPressed = false
                            onRelease(finalPower)
                            break
                        }
                        change.consume()
                    }
                }
            }
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (isPressed) StadiumObsidian else Color.White
            )
            if (isPressed) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .width(size * 0.55f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x55000000))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(charge)
                            .background(Color.White)
                    )
                }
            }
        }
    }
}

@Composable
private fun HoldActionButton(
    label: String,
    color: Color,
    size: Dp,
    isActive: Boolean,
    onHoldChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (isActive) color.copy(alpha = 0.88f) else Color(0x660B132B))
            .border(2.dp, if (isActive) Color.White else color, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onHoldChanged(true)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            onHoldChanged(false)
                            break
                        }
                        change.consume()
                    }
                }
            }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = if (isActive) StadiumObsidian else Color.White
        )
    }
}

@Composable
private fun TapActionButton(
    label: String,
    color: Color,
    size: Dp,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (pressed) color.copy(alpha = 0.9f) else Color(0x660B132B))
            .border(2.dp, if (pressed) Color.White else color, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onTap()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            pressed = false
                            break
                        }
                        change.consume()
                    }
                }
            }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = if (pressed) StadiumObsidian else Color.White
        )
    }
}
