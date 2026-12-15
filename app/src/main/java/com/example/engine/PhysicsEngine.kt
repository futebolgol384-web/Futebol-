package com.example.engine

import com.example.model.PositionRole
import kotlin.math.*
import kotlin.random.Random

enum class KickType {
    PASS, THROUGH_BALL, CROSS, LOW_CROSS, SHOT, CHIP_SHOT, LOW_DRIVEN_SHOT, VOLLEY, CLEARANCE, HEADER
}

class PhysicsEngine(
    private val random: Random = Random.Default,
    private val pitchConfig: PitchConfig = PitchConfig()
) {

    fun stepPlayerMovement(
        player: SimPlayer,
        desiredDirX: Float,
        desiredDirY: Float,
        wantsSprint: Boolean,
        dt: Float,
        unlimitedStamina: Boolean = false
    ) {
        if (player.isSentOff) {
            player.vx = 0f
            player.vy = 0f
            return
        }

        if (player.touchCooldown > 0f) player.touchCooldown = (player.touchCooldown - dt).coerceAtLeast(0f)
        if (player.tackleCooldown > 0f) player.tackleCooldown = (player.tackleCooldown - dt).coerceAtLeast(0f)
        if (player.giveAndGoTimer > 0f) player.giveAndGoTimer = (player.giveAndGoTimer - dt).coerceAtLeast(0f)
        if (player.skillBurstTimer > 0f) player.skillBurstTimer = (player.skillBurstTimer - dt).coerceAtLeast(0f)
        if (player.animTimer > 0f) {
            player.animTimer = (player.animTimer - dt).coerceAtLeast(0f)
            if (player.animTimer == 0f && player.animState in listOf(
                    AnimationState.KICK, AnimationState.PASS, AnimationState.SLIDE_TACKLE, AnimationState.GK_DIVE, AnimationState.STUMBLE
                )
            ) {
                player.animState = AnimationState.IDLE
            }
        }

        if (player.stunTimer > 0f) {
            player.stunTimer = (player.stunTimer - dt).coerceAtLeast(0f)
            // Friction while stumbling or sliding
            val friction = exp(-4.8f * dt)
            player.vx *= friction
            player.vy *= friction
            player.x = (player.x + player.vx * dt).coerceIn(-pitchConfig.halfLength - 2.2f, pitchConfig.halfLength + 2.2f)
            player.y = (player.y + player.vy * dt).coerceIn(-pitchConfig.halfWidth - 2.2f, pitchConfig.halfWidth + 2.2f)
            return
        }

        val mag = hypot(desiredDirX, desiredDirY)
        val normX = if (mag > 0.05f) desiredDirX / mag else 0f
        val normY = if (mag > 0.05f) desiredDirY / mag else 0f
        val inputStrength = mag.coerceIn(0f, 1f)

        val paceNorm = (player.profile.attributes.pace - 40) / 59f
        val accelNorm = (player.profile.attributes.acceleration - 40) / 59f
        val staminaNorm = (player.profile.attributes.stamina - 40) / 59f

        val baseWalkSpeed = 4.6f + paceNorm * 1.4f
        val maxSprintSpeed = 7.4f + paceNorm * 2.15f
        val canSprint = wantsSprint && (unlimitedStamina || player.stamina > 6f) && inputStrength > 0.25f

        val staminaFactor = 0.72f + 0.28f * (player.stamina / 100f)
        val dribblePenalty = if (player.animState == AnimationState.KICK) 0.85f else 1.0f
        val skillBoost = if (player.skillBurstTimer > 0f) 1.18f else 1.0f
        val targetMaxSpeed = (if (canSprint) maxSprintSpeed else baseWalkSpeed) * staminaFactor * dribblePenalty * skillBoost * inputStrength

        // Stamina update
        if (unlimitedStamina) {
            player.stamina = 100f
        } else if (canSprint) {
            val drainRate = 11.5f - staminaNorm * 4.5f
            player.stamina = (player.stamina - drainRate * dt).coerceAtLeast(0f)
        } else {
            val regenRate = if (inputStrength < 0.1f) 9.5f else 4.2f
            player.stamina = (player.stamina + regenRate * dt).coerceAtMost(100f)
        }

        val desiredVx = normX * targetMaxSpeed
        val desiredVy = normY * targetMaxSpeed

        // Smooth acceleration & realistic turning inertia
        val accelRate = 14f + accelNorm * 12f
        val decelRate = 11f
        val blend = if (inputStrength > 0.05f) (1f - exp(-accelRate * dt)) else (1f - exp(-decelRate * dt))

        player.vx += (desiredVx - player.vx) * blend
        player.vy += (desiredVy - player.vy) * blend

        val maxBoundX = if (pitchConfig.hasPerimeterWalls) pitchConfig.halfLength - 0.5f else pitchConfig.halfLength + 2.2f
        val maxBoundY = if (pitchConfig.hasPerimeterWalls) pitchConfig.halfWidth - 0.5f else pitchConfig.halfWidth + 2.2f
        player.x = (player.x + player.vx * dt).coerceIn(-maxBoundX, maxBoundX)
        player.y = (player.y + player.vy * dt).coerceIn(-maxBoundY, maxBoundY)

        val speed = hypot(player.vx, player.vy)
        if (speed > 0.35f) {
            val targetAngle = atan2(player.vy, player.vx)
            player.facingAngle = lerpAngle(player.facingAngle, targetAngle, (1f - exp(-14f * dt)))
            player.runCyclePhase += speed * dt * 2.1f
        }

        if (player.animTimer <= 0f) {
            player.animState = when {
                speed < 0.45f -> AnimationState.IDLE
                canSprint && speed > 5.8f -> AnimationState.SPRINT
                else -> AnimationState.RUN
            }
        }
    }

    fun resolvePlayerCollisions(players: List<SimPlayer>) {
        val minSep = PitchConstants.PLAYER_RADIUS * 2f
        val n = players.size
        for (i in 0 until n) {
            val a = players[i]
            if (a.isSentOff) continue
            for (j in i + 1 until n) {
                val b = players[j]
                if (b.isSentOff) continue
                val dx = b.x - a.x
                val dy = b.y - a.y
                val distSq = dx * dx + dy * dy
                if (distSq < minSep * minSep && distSq > 0.0001f) {
                    val dist = sqrt(distSq)
                    val overlap = minSep - dist
                    val nx = dx / dist
                    val ny = dy / dist
                    val physA = a.profile.attributes.physical.toFloat()
                    val physB = b.profile.attributes.physical.toFloat()
                    val ratioA = physB / (physA + physB)
                    val ratioB = 1f - ratioA

                    a.x -= nx * overlap * ratioA
                    a.y -= ny * overlap * ratioA
                    b.x += nx * overlap * ratioB
                    b.y += ny * overlap * ratioB

                    // Momentum exchange on collision
                    val relVx = b.vx - a.vx
                    val relVy = b.vy - a.vy
                    val sepVel = relVx * nx + relVy * ny
                    if (sepVel < 0f) {
                        val impulse = -sepVel * 0.45f
                        a.vx -= nx * impulse * ratioA
                        a.vy -= ny * impulse * ratioA
                        b.vx += nx * impulse * ratioB
                        b.vy += ny * impulse * ratioB
                    }
                }
            }
        }
    }

    fun stepBallPhysics(ball: SimBall, dt: Float): BallStepResult {
        if (ball.netRippleTimer > 0f) {
            ball.netRippleTimer = (ball.netRippleTimer - dt).coerceAtLeast(0f)
        }

        var groundBounced = false
        var fenceHit = false
        var postCollision: GoalPostCollision? = null

        // Magnus curve force perpendicular to velocity when airborne or struck hard
        val horizSpeed = hypot(ball.vx, ball.vy)
        if (horizSpeed > 1.5f && abs(ball.spin) > 0.05f) {
            val perpX = -ball.vy / horizSpeed
            val perpY = ball.vx / horizSpeed
            val magnusAcc = ball.spin * horizSpeed * 0.14f
            ball.vx += perpX * magnusAcc * dt
            ball.vy += perpY * magnusAcc * dt
            ball.spin *= exp(-0.8f * dt)
        }

        // Integrate position
        ball.x += ball.vx * dt
        ball.y += ball.vy * dt
        ball.z += ball.vz * dt

        if (ball.z > 0.02f || ball.vz > 0f) {
            ball.vz -= PitchConstants.GRAVITY * dt
            val airDrag = exp(-PitchConstants.AIR_DRAG_PER_SEC * dt)
            ball.vx *= airDrag
            ball.vy *= airDrag

            if (ball.z <= 0f) {
                ball.z = 0f
                if (abs(ball.vz) > 1.3f) {
                    if (abs(ball.vz) > 2.4f) groundBounced = true
                    ball.vz = -ball.vz * pitchConfig.bounceRestitution
                    // Surface spin bite on bounce
                    ball.vx *= 0.90f
                    ball.vy *= 0.90f
                } else {
                    ball.vz = 0f
                }
            }
        } else {
            ball.z = 0f
            ball.vz = 0f
            val grassDrag = exp(-pitchConfig.surfaceFriction * dt)
            ball.vx *= grassDrag
            ball.vy *= grassDrag
            if (hypot(ball.vx, ball.vy) < 0.08f) {
                ball.vx = 0f
                ball.vy = 0f
            }
        }

        ball.rollAngle += horizSpeed * dt * 2.4f

        // Street Soccer cage wall collisions (touchlines & non-goal endlines bounce back)
        if (pitchConfig.hasPerimeterWalls) {
            val wallY = pitchConfig.halfWidth - PitchConstants.BALL_PHYSICS_RADIUS
            if (ball.y > wallY) {
                ball.y = wallY
                if (ball.vy > 0f) {
                    ball.vy = -ball.vy * 0.78f
                    fenceHit = true
                }
            } else if (ball.y < -wallY) {
                ball.y = -wallY
                if (ball.vy < 0f) {
                    ball.vy = -ball.vy * 0.78f
                    fenceHit = true
                }
            }

            if (abs(ball.y) >= pitchConfig.halfGoalWidth || ball.z >= pitchConfig.goalHeight) {
                val wallX = pitchConfig.halfLength - PitchConstants.BALL_PHYSICS_RADIUS
                if (ball.x > wallX) {
                    ball.x = wallX
                    if (ball.vx > 0f) {
                        ball.vx = -ball.vx * 0.78f
                        fenceHit = true
                    }
                } else if (ball.x < -wallX) {
                    ball.x = -wallX
                    if (ball.vx < 0f) {
                        ball.vx = -ball.vx * 0.78f
                        fenceHit = true
                    }
                }
            }
        }

        // Goalpost collisions (4 posts at x = +-halfLength, y = +-halfGoalWidth)
        val postPositions = arrayOf(
            -pitchConfig.halfLength to -pitchConfig.halfGoalWidth,
            -pitchConfig.halfLength to pitchConfig.halfGoalWidth,
            pitchConfig.halfLength to -pitchConfig.halfGoalWidth,
            pitchConfig.halfLength to pitchConfig.halfGoalWidth
        )
        val postHitDist = PitchConstants.POST_RADIUS + PitchConstants.BALL_PHYSICS_RADIUS
        for ((px, py) in postPositions) {
            if (ball.z <= pitchConfig.goalHeight + PitchConstants.BALL_PHYSICS_RADIUS) {
                val dx = ball.x - px
                val dy = ball.y - py
                val d = hypot(dx, dy)
                if (d < postHitDist && d > 0.001f) {
                    val nx = dx / d
                    val ny = dy / d
                    ball.x = px + nx * postHitDist
                    ball.y = py + ny * postHitDist
                    val vn = ball.vx * nx + ball.vy * ny
                    if (vn < 0f) {
                        ball.vx -= 1.72f * vn * nx
                        ball.vy -= 1.72f * vn * ny
                    }
                    postCollision = GoalPostCollision(px, py)
                    break
                }
            }
        }

        // Crossbar collision
        if (abs(ball.y) < pitchConfig.halfGoalWidth &&
            abs(ball.z - pitchConfig.goalHeight) < postHitDist &&
            abs(abs(ball.x) - pitchConfig.halfLength) < postHitDist
        ) {
            val sideSign = if (ball.x > 0f) 1f else -1f
            ball.vx = -abs(ball.vx) * sideSign * 0.65f
            ball.vz = -ball.vz * 0.65f
            if (postCollision == null) {
                postCollision = GoalPostCollision(sideSign * pitchConfig.halfLength, ball.y)
            }
        }

        // Inside goal net damping (prevent ball flying out back of net)
        if (abs(ball.y) < pitchConfig.halfGoalWidth && ball.z < pitchConfig.goalHeight) {
            if (ball.x > pitchConfig.halfLength) {
                if (ball.x > pitchConfig.halfLength + pitchConfig.goalDepth - 0.3f) {
                    ball.x = pitchConfig.halfLength + pitchConfig.goalDepth - 0.3f
                    ball.vx = -abs(ball.vx) * 0.25f
                }
                ball.vx *= exp(-4.5f * dt)
                ball.vy *= exp(-4.5f * dt)
            } else if (ball.x < -pitchConfig.halfLength) {
                if (ball.x < -pitchConfig.halfLength - pitchConfig.goalDepth + 0.3f) {
                    ball.x = -pitchConfig.halfLength - pitchConfig.goalDepth + 0.3f
                    ball.vx = abs(ball.vx) * 0.25f
                }
                ball.vx *= exp(-4.5f * dt)
                ball.vy *= exp(-4.5f * dt)
            }
        }

        return BallStepResult(
            postHit = postCollision,
            groundBounced = groundBounced,
            fenceHit = fenceHit
        )
    }

    /**
     * Loose ball control & realistic dribble touch system.
     * The ball is NEVER glued to the player; instead the player nudges it smoothly ahead
     * with touch separation influenced by ballControl, dribbling, and defender pressure.
     */
    fun processBallControlAndDribble(
        players: List<SimPlayer>,
        ball: SimBall,
        dt: Float,
        onGkSave: ((SimPlayer, Boolean) -> Unit)? = null,
        onTouch: (SimPlayer) -> Unit
    ) {
        val currentOwner = ball.ownerId?.let { id -> players.find { it.id == id && !it.isSentOff } }

        // If owner drifted too far or ball is high, release loose possession
        if (currentOwner != null) {
            val d = hypot(ball.x - currentOwner.x, ball.y - currentOwner.y)
            if (d > PitchConstants.BALL_CONTROL_RADIUS * 1.65f || ball.z > 1.7f || currentOwner.stunTimer > 0f) {
                ball.ownerId = null
            }
        }

        val ballSpeed = hypot(ball.vx, ball.vy)

        // Check nearby players who can claim or intercept the ball
        var bestClaimant: SimPlayer? = null
        var bestScore = Float.NEGATIVE_INFINITY

        for (p in players) {
            if (p.isSentOff || p.stunTimer > 0f || p.touchCooldown > 0f) continue
            val dx = ball.x - p.x
            val dy = ball.y - p.y
            val dist = hypot(dx, dy)
            val reach = if (p.role == PositionRole.GK && isInsideOwnBox(p)) 1.55f else PitchConstants.BALL_CONTROL_RADIUS
            if (dist > reach || ball.z > (if (p.role == PositionRole.GK) 2.3f else 1.55f)) continue

            val controlAttr = (p.profile.attributes.ballControl + p.profile.attributes.dribbling) * 0.5f
            val defAttr = p.profile.attributes.defending.toFloat()
            val isSameSide = (p.id == ball.ownerId)
            val score = (reach - dist) * 18f +
                (if (isSameSide) 8f else 0f) +
                (controlAttr * 0.14f) +
                (if (p.side != ball.lastTouchSide) defAttr * 0.12f else 0f) -
                (ballSpeed * 0.35f)

            if (score > bestScore) {
                bestScore = score
                bestClaimant = p
            }
        }

        if (bestClaimant != null) {
            // Goalkeeper Parry vs Clean Catch on incoming fast shots
            if (bestClaimant.id != ball.ownerId && bestClaimant.role == PositionRole.GK && ballSpeed > 14f) {
                val gkSkill = ((bestClaimant.profile.attributes.defending + bestClaimant.profile.attributes.positioning) * 0.5f - 40f) / 59f
                val parryThreshold = 19.5f + gkSkill * 6f
                bestClaimant.animState = AnimationState.GK_DIVE
                bestClaimant.animTimer = 0.45f
                if (ballSpeed > parryThreshold) {
                    // Parry/Deflect shot wide away from goal mouth (rebound!)
                    val deflectSide = if (bestClaimant.side == TeamSide.HOME) 1f else -1f
                    val outY = if (ball.y >= 0f) 1f else -1f
                    val parryAngle = atan2(outY * 0.85f, deflectSide * 0.55f)
                    ball.vx = cos(parryAngle) * ballSpeed * 0.44f
                    ball.vy = sin(parryAngle) * ballSpeed * 0.44f
                    ball.vz = 2.6f
                    ball.ownerId = null
                    bestClaimant.touchCooldown = 0.28f
                    ball.lastTouchPlayerId = bestClaimant.id
                    ball.lastTouchSide = bestClaimant.side
                    onGkSave?.invoke(bestClaimant, true)
                    onTouch(bestClaimant)
                    return
                } else {
                    onGkSave?.invoke(bestClaimant, false)
                }
            }

            // Outfield blocker / heavy first touch on powerful shots
            if (bestClaimant.id != ball.ownerId && ballSpeed > 18f && bestClaimant.role != PositionRole.GK) {
                val trapChance = ((bestClaimant.profile.attributes.ballControl - 35) / 65f).coerceIn(0.25f, 0.92f)
                if (random.nextFloat() > trapChance) {
                    val angle = atan2(ball.vy, ball.vx) + (random.nextFloat() - 0.5f) * 1.1f
                    ball.vx = cos(angle) * ballSpeed * 0.46f
                    ball.vy = sin(angle) * ballSpeed * 0.46f
                    ball.vz = 1.6f
                    bestClaimant.touchCooldown = 0.22f
                    ball.lastTouchPlayerId = bestClaimant.id
                    ball.lastTouchSide = bestClaimant.side
                    onTouch(bestClaimant)
                    return
                }
            }

            if (ball.ownerId != bestClaimant.id) {
                ball.ownerId = bestClaimant.id
                ball.lastTouchPlayerId = bestClaimant.id
                ball.lastTouchSide = bestClaimant.side
                ball.passInFlightFromSide = null
                onTouch(bestClaimant)
            }

            // Apply realistic dribble touch (ball stays ahead of feet, NOT glued!)
            applyDribbleNudge(bestClaimant, ball, players, dt)
        }
    }

    private fun applyDribbleNudge(
        carrier: SimPlayer,
        ball: SimBall,
        players: List<SimPlayer>,
        dt: Float
    ) {
        val controlNorm = ((carrier.profile.attributes.ballControl - 40) / 59f).coerceIn(0f, 1f)
        val dribbleNorm = ((carrier.profile.attributes.dribbling - 40) / 59f).coerceIn(0f, 1f)
        val carrierSpeed = hypot(carrier.vx, carrier.vy)

        val nearestOpponentDist = players
            .filter { it.side != carrier.side && !it.isSentOff }
            .minOfOrNull { hypot(it.x - carrier.x, it.y - carrier.y) } ?: 20f
        val pressureFactor = if (nearestOpponentDist < 2.4f && !carrier.isShielding) 1.25f else 1.0f

        val baseLead = if (carrier.isShielding) 0.42f else 0.58f
        val leadDist = (baseLead + (carrierSpeed / 10f) * (0.48f - dribbleNorm * 0.18f)) * pressureFactor
        val targetBallX = carrier.x + cos(carrier.facingAngle) * leadDist
        val targetBallY = carrier.y + sin(carrier.facingAngle) * leadDist

        val dx = targetBallX - ball.x
        val dy = targetBallY - ball.y

        carrier.dribbleTouchPhase += (1.8f + carrierSpeed * 0.85f) * dt
        val stiffness = 10.5f + controlNorm * 8.5f
        val desiredBallVx = carrier.vx * 1.03f + dx * stiffness
        val desiredBallVy = carrier.vy * 1.03f + dy * stiffness

        val blend = 1f - exp(-(9.5f + controlNorm * 7f) * dt)
        ball.vx += (desiredBallVx - ball.vx) * blend
        ball.vy += (desiredBallVy - ball.vy) * blend
        if (ball.z > 0.1f && ball.vz < 0f) {
            ball.vz *= 0.7f
        }
    }

    fun executeKick(
        kicker: SimPlayer,
        ball: SimBall,
        kickType: KickType,
        targetX: Float,
        targetY: Float,
        power: Float,
        finesse: Boolean = false
    ) {
        val clampedPower = power.coerceIn(0.18f, 1.0f)
        val dx = targetX - ball.x
        val dy = targetY - ball.y
        val dist = hypot(dx, dy).coerceAtLeast(0.5f)
        val baseAngle = atan2(dy, dx)

        val passSkill = (kicker.profile.attributes.passing - 40) / 59f
        val shootSkill = (kicker.profile.attributes.shooting - 40) / 59f

        // Body orientation & balance penalty when kicking awkwardly away from facing direction
        val bodyAlign = cos(kicker.facingAngle) * cos(baseAngle) + sin(kicker.facingAngle) * sin(baseAngle)
        val balancePenalty = if (bodyAlign < 0.25f) 1.45f else 1.0f

        val maxErrorRad = when (kickType) {
            KickType.PASS -> (1f - passSkill) * 0.12f * balancePenalty
            KickType.THROUGH_BALL -> (1f - passSkill) * 0.15f * balancePenalty
            KickType.CROSS, KickType.LOW_CROSS -> (1f - passSkill) * 0.17f
            KickType.SHOT, KickType.LOW_DRIVEN_SHOT -> (1f - shootSkill) * (if (finesse) 0.10f else 0.16f) * balancePenalty
            KickType.CHIP_SHOT -> (1f - shootSkill) * 0.14f
            KickType.VOLLEY -> (1f - shootSkill) * 0.19f
            KickType.HEADER -> (1f - shootSkill) * 0.21f
            KickType.CLEARANCE -> 0.28f
        }
        val finalAngle = baseAngle + (random.nextFloat() - 0.5f) * 2f * maxErrorRad

        val speed: Float
        val liftVz: Float
        var spin = 0f

        when (kickType) {
            KickType.PASS -> {
                speed = (10.5f + clampedPower * 13.5f + passSkill * 2.5f).coerceIn(9f, 25f)
                liftVz = if (dist > 24f && clampedPower > 0.65f) 4.2f else 0.55f
                ball.passInFlightFromSide = kicker.side
                ball.passOriginX = kicker.x
            }
            KickType.THROUGH_BALL -> {
                speed = (13.5f + clampedPower * 13.5f).coerceIn(12f, 26f)
                liftVz = if (clampedPower > 0.7f) 5.5f else 1.1f
                spin = if (dy > 0f) -1.2f else 1.2f
                ball.passInFlightFromSide = kicker.side
                ball.passOriginX = kicker.x
            }
            KickType.CROSS -> {
                speed = (14.0f + clampedPower * 10.5f).coerceIn(13f, 24f)
                liftVz = 6.8f + clampedPower * 3.2f
                spin = if (kicker.y < 0f) 2.6f else -2.6f
                ball.passInFlightFromSide = kicker.side
                ball.passOriginX = kicker.x
            }
            KickType.LOW_CROSS -> {
                speed = (17.0f + clampedPower * 9.5f).coerceIn(15f, 26f)
                liftVz = 0.8f
                spin = if (kicker.y < 0f) 1.8f else -1.8f
                ball.passInFlightFromSide = kicker.side
                ball.passOriginX = kicker.x
            }
            KickType.SHOT -> {
                val isTimedSweetSpot = clampedPower in 0.68f..0.88f
                val timedBonus = if (isTimedSweetSpot) 1.15f else 1.0f
                val baseShot = if (finesse) 20.5f + clampedPower * 11f else 22.5f + clampedPower * 15f
                speed = (baseShot + shootSkill * 4.5f) * timedBonus
                liftVz = if (finesse) 3.4f + clampedPower * 2.4f else 2.1f + clampedPower * 4.2f
                if (finesse || isTimedSweetSpot) {
                    spin = if (targetY < ball.y) -4.6f else 4.6f
                }
                ball.passInFlightFromSide = null
            }
            KickType.LOW_DRIVEN_SHOT -> {
                speed = 25f + clampedPower * 12f + shootSkill * 4f
                liftVz = 0.7f
                ball.passInFlightFromSide = null
            }
            KickType.CHIP_SHOT -> {
                speed = 14.5f + clampedPower * 6.5f
                liftVz = 8.4f + clampedPower * 2.2f
                ball.passInFlightFromSide = null
            }
            KickType.VOLLEY -> {
                speed = 24f + clampedPower * 13f + shootSkill * 5f
                liftVz = 2.6f + clampedPower * 2.4f
                spin = if (targetY < ball.y) -3.4f else 3.4f
                ball.passInFlightFromSide = null
            }
            KickType.HEADER -> {
                speed = 16.5f + clampedPower * 10f
                liftVz = 1.4f
                ball.passInFlightFromSide = null
            }
            KickType.CLEARANCE -> {
                speed = 23f + clampedPower * 8f
                liftVz = 7.5f
                ball.passInFlightFromSide = null
            }
        }

        ball.vx = cos(finalAngle) * speed
        ball.vy = sin(finalAngle) * speed
        ball.vz = liftVz
        ball.spin = spin
        ball.ownerId = null
        ball.lastTouchPlayerId = kicker.id
        ball.lastTouchSide = kicker.side

        kicker.facingAngle = finalAngle
        kicker.touchCooldown = 0.24f
        kicker.animState = if (kickType in listOf(KickType.SHOT, KickType.LOW_DRIVEN_SHOT, KickType.CHIP_SHOT, KickType.VOLLEY, KickType.CLEARANCE)) {
            AnimationState.KICK
        } else {
            AnimationState.PASS
        }
        kicker.animTimer = 0.28f
    }

    private fun isInsideOwnBox(p: SimPlayer): Boolean {
        val inY = abs(p.y) <= pitchConfig.halfPenaltyAreaWidth
        return if (p.side == TeamSide.HOME) {
            inY && p.x <= -pitchConfig.halfLength + pitchConfig.penaltyAreaLength
        } else {
            inY && p.x >= pitchConfig.halfLength - pitchConfig.penaltyAreaLength
        }
    }

    private fun lerpAngle(current: Float, target: Float, t: Float): Float {
        var diff = (target - current) % (2f * PI.toFloat())
        if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
        if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
        return current + diff * t.coerceIn(0f, 1f)
    }
}

data class GoalPostCollision(val postX: Float, val postY: Float)

data class BallStepResult(
    val postHit: GoalPostCollision? = null,
    val groundBounced: Boolean = false,
    val fenceHit: Boolean = false
)
