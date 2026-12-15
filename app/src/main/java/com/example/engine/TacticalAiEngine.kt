package com.example.engine

import com.example.model.Difficulty
import com.example.model.Formation
import com.example.model.IndividualInstruction
import com.example.model.LineGroup
import com.example.model.PositionRole
import com.example.model.TacticalBuildUp
import com.example.model.TacticalMentality
import com.example.model.TacticalPressStyle
import com.example.model.TeamTactics
import kotlin.math.*
import kotlin.random.Random

data class AiDecision(
    val moveX: Float,
    val moveY: Float,
    val sprint: Boolean,
    val kick: AiKickCommand? = null,
    val attemptTackle: Boolean = false,
    val attemptSlide: Boolean = false
)

data class AiKickCommand(
    val type: KickType,
    val targetX: Float,
    val targetY: Float,
    val power: Float,
    val finesse: Boolean = false
)

class TacticalAiEngine(private val random: Random = Random.Default) {

    /**
     * Computes tactical targets and decisions for ALL AI players on both teams,
     * strictly preventing ball-swarming and enforcing formation discipline.
     */
    fun computeDecisions(
        players: List<SimPlayer>,
        ball: SimBall,
        homeFormation: Formation,
        awayFormation: Formation,
        homeMentality: TacticalMentality,
        awayMentality: TacticalMentality,
        homeTactics: TeamTactics = TeamTactics(),
        awayTactics: TeamTactics = TeamTactics(),
        controlledPlayerId: String?,
        humanPressing: Boolean,
        difficulty: Difficulty,
        pitchConfig: PitchConfig = PitchConfig()
    ): Map<String, AiDecision> {
        val owner = ball.ownerId?.let { id -> players.find { it.id == id } }
        val homeHasBall = owner?.side == TeamSide.HOME || (owner == null && ball.lastTouchSide == TeamSide.HOME)
        val awayHasBall = owner?.side == TeamSide.AWAY || (owner == null && ball.lastTouchSide == TeamSide.AWAY)

        val homePresserId = selectPrimaryPresser(players, ball, TeamSide.HOME, controlledPlayerId, homeHasBall, pitchConfig)
        val awayPresserId = selectPrimaryPresser(players, ball, TeamSide.AWAY, controlledPlayerId, awayHasBall, pitchConfig)

        val homeTacticalSecondary = if ((humanPressing || homeTactics.pressStyle in listOf(TacticalPressStyle.HIGH_PRESS, TacticalPressStyle.PRESS_AFTER_LOSS)) && !homeHasBall) {
            selectSecondaryPresser(players, ball, TeamSide.HOME, controlledPlayerId, homePresserId)
        } else null
        val awayTacticalSecondary = if (awayTactics.pressStyle in listOf(TacticalPressStyle.HIGH_PRESS, TacticalPressStyle.PRESS_AFTER_LOSS) && !awayHasBall) {
            selectSecondaryPresser(players, ball, TeamSide.AWAY, controlledPlayerId, awayPresserId)
        } else null

        val result = HashMap<String, AiDecision>(players.size)

        for (p in players) {
            if (p.isSentOff || p.id == controlledPlayerId) continue

            val isHome = p.side == TeamSide.HOME
            val formation = if (isHome) homeFormation else awayFormation
            val mentality = if (isHome) homeMentality else awayMentality
            val tactics = if (isHome) homeTactics else awayTactics
            val teamHasBall = if (isHome) homeHasBall else awayHasBall
            val isPresser = (p.id == (if (isHome) homePresserId else awayPresserId)) ||
                (p.id == (if (isHome) homeTacticalSecondary else awayTacticalSecondary))

            val decision = if (p.role == PositionRole.GK) {
                decideGoalkeeper(p, ball, players, difficulty, pitchConfig)
            } else if (owner?.id == p.id) {
                decideBallCarrier(p, ball, players, tactics, difficulty, pitchConfig)
            } else {
                decideOutfieldOffBall(
                    player = p,
                    ball = ball,
                    players = players,
                    owner = owner,
                    formation = formation,
                    mentality = mentality,
                    tactics = tactics,
                    teamHasBall = teamHasBall,
                    isPresser = isPresser,
                    difficulty = difficulty,
                    pitchConfig = pitchConfig
                )
            }
            result[p.id] = decision
        }

        return result
    }

    /**
     * Reverse-engineered from Stickman Soccer 2014 Automatic Running Mode:
     * steers the human player smoothly when the user isn't touching the analog stick.
     */
    fun computeAutoAssistDecision(
        player: SimPlayer,
        ball: SimBall,
        players: List<SimPlayer>,
        tactics: TeamTactics,
        difficulty: Difficulty,
        pitchConfig: PitchConfig
    ): AiDecision {
        return if (ball.ownerId == player.id) {
            decideBallCarrier(player, ball, players, tactics, difficulty, pitchConfig).copy(kick = null)
        } else {
            val interceptX = (ball.x + ball.vx * 0.16f).coerceIn(-pitchConfig.halfLength, pitchConfig.halfLength)
            val interceptY = (ball.y + ball.vy * 0.16f).coerceIn(-pitchConfig.halfWidth, pitchConfig.halfWidth)
            val dist = hypot(interceptX - player.x, interceptY - player.y)
            steerToTarget(player, interceptX, interceptY, sprint = dist > 3.8f, deadzone = 0.25f)
        }
    }

    private fun selectPrimaryPresser(
        players: List<SimPlayer>,
        ball: SimBall,
        side: TeamSide,
        controlledPlayerId: String?,
        teamHasBall: Boolean,
        pitchConfig: PitchConfig
    ): String? {
        if (teamHasBall && ball.ownerId != null) return null
        val candidates = players.filter {
            it.side == side && !it.isSentOff && it.role != PositionRole.GK && it.id != controlledPlayerId
        }
        // Prefer midfielders/forwards over CBs unless ball is deep in own box
        val thirdMark = pitchConfig.halfLength * 0.38f
        val ballInOwnThird = if (side == TeamSide.HOME) ball.x < -thirdMark else ball.x > thirdMark
        return candidates.minByOrNull { p ->
            val d = hypot(p.x - ball.x, p.y - ball.y)
            val rolePenalty = if (p.role == PositionRole.CB && !ballInOwnThird) 9.5f else 0f
            d + rolePenalty
        }?.id
    }

    private fun selectSecondaryPresser(
        players: List<SimPlayer>,
        ball: SimBall,
        side: TeamSide,
        controlledPlayerId: String?,
        primaryId: String?
    ): String? {
        return players.filter {
            it.side == side && !it.isSentOff && it.role != PositionRole.GK &&
                it.id != controlledPlayerId && it.id != primaryId
        }.minByOrNull { hypot(it.x - ball.x, it.y - ball.y) }?.id
    }

    private fun decideGoalkeeper(
        gk: SimPlayer,
        ball: SimBall,
        players: List<SimPlayer>,
        difficulty: Difficulty,
        pitchConfig: PitchConfig
    ): AiDecision {
        val ownGoalX = if (gk.side == TeamSide.HOME) -pitchConfig.halfLength else pitchConfig.halfLength
        val attackDir = if (gk.side == TeamSide.HOME) 1f else -1f

        // If GK has ball, distribute cleanly to an open defender or midfielder
        if (ball.ownerId == gk.id) {
            val teammates = players.filter { it.side == gk.side && it.id != gk.id && !it.isSentOff }
            val safeTarget = teammates
                .filter { (it.x - gk.x) * attackDir > 6f }
                .maxByOrNull { t ->
                    val nearestOpp = players.filter { it.side != gk.side }.minOfOrNull { hypot(it.x - t.x, it.y - t.y) } ?: 15f
                    nearestOpp - abs(t.x - gk.x) * 0.18f
                }
            val kick = if (safeTarget != null && random.nextFloat() < 0.80f) {
                AiKickCommand(KickType.PASS, safeTarget.x + attackDir * 2.5f, safeTarget.y, 0.65f)
            } else {
                AiKickCommand(KickType.CLEARANCE, gk.x + attackDir * (pitchConfig.halfLength * 0.65f), (random.nextFloat() - 0.5f) * (pitchConfig.halfWidth * 0.6f), 0.88f)
            }
            gk.aiState = AiState.GK_POSITION
            return AiDecision(0f, 0f, false, kick)
        }

        // Check if ball is heading fast toward own goal -> dive/intercept!
        val ballHeadingToGoal = (ball.vx * attackDir < -5f) && abs(ball.x - ownGoalX) < 30f
        if (ballHeadingToGoal) {
            val timeToLine = abs((ownGoalX + attackDir * 1.4f - ball.x) / ball.vx.coerceAtLeast(-40f).let { if (abs(it) < 0.1f) -0.1f else it })
            val predictedY = (ball.y + ball.vy * timeToLine.coerceIn(0f, 1.4f)).coerceIn(-pitchConfig.halfGoalWidth - 0.4f, pitchConfig.halfGoalWidth + 0.4f)
            val targetX = ownGoalX + attackDir * 1.5f
            gk.aiState = AiState.GK_POSITION
            gk.aiTargetX = targetX
            gk.aiTargetY = predictedY

            val dx = targetX - gk.x
            val dy = predictedY - gk.y
            val dist = hypot(dx, dy)
            if (dist > 0.6f && abs(ball.x - ownGoalX) < 16f && gk.animTimer <= 0f && abs(dy) > 1.0f) {
                gk.animState = AnimationState.GK_DIVE
                gk.animTimer = 0.42f
            }
            val dirX = if (dist > 0.2f) dx / dist else 0f
            val dirY = if (dist > 0.2f) dy / dist else 0f
            return AiDecision(dirX, dirY, sprint = true)
        }

        // Sweep loose ball inside own penalty box if nobody owns it and GK is closest
        val ballInOwnBox = abs(ball.y) < pitchConfig.halfPenaltyAreaWidth - 1.5f &&
            (ball.x - ownGoalX) * attackDir < pitchConfig.penaltyAreaLength - 1.2f
        if (ball.ownerId == null && ballInOwnBox) {
            val gkDist = hypot(ball.x - gk.x, ball.y - gk.y)
            val closestOutfield = players.filter { it.side == gk.side && it.role != PositionRole.GK && !it.isSentOff }
                .minOfOrNull { hypot(it.x - ball.x, it.y - ball.y) } ?: 99f
            if (gkDist <= closestOutfield + 1.5f) {
                gk.aiState = AiState.GK_SWEEP
                gk.aiTargetX = ball.x
                gk.aiTargetY = ball.y
                val dx = ball.x - gk.x
                val dy = ball.y - gk.y
                val d = hypot(dx, dy).coerceAtLeast(0.01f)
                return AiDecision(dx / d, dy / d, sprint = true)
            }
        }

        // Standard angle-bisecting goal positioning
        val angleToBall = atan2(ball.y, (ball.x - ownGoalX) * attackDir)
        val guardRadius = (1.8f + ((ball.x - ownGoalX) * attackDir / pitchConfig.pitchLength) * 3.4f).coerceIn(1.5f, 5.2f)
        val targetX = ownGoalX + attackDir * guardRadius
        val targetY = (sin(angleToBall) * (pitchConfig.halfGoalWidth * 0.8f)).coerceIn(-pitchConfig.halfGoalWidth + 0.4f, pitchConfig.halfGoalWidth - 0.4f)

        gk.aiState = AiState.GK_POSITION
        gk.aiTargetX = targetX
        gk.aiTargetY = targetY
        return steerToTarget(gk, targetX, targetY, sprint = false, deadzone = 0.35f)
    }

    private fun decideBallCarrier(
        carrier: SimPlayer,
        ball: SimBall,
        players: List<SimPlayer>,
        tactics: TeamTactics,
        difficulty: Difficulty,
        pitchConfig: PitchConfig
    ): AiDecision {
        val attackDir = if (carrier.side == TeamSide.HOME) 1f else -1f
        val oppGoalX = if (carrier.side == TeamSide.HOME) pitchConfig.halfLength else -pitchConfig.halfLength
        val distToGoal = hypot(oppGoalX - carrier.x, carrier.y)

        val opponents = players.filter { it.side != carrier.side && !it.isSentOff }
        val teammates = players.filter { it.side == carrier.side && it.id != carrier.id && !it.isSentOff && it.role != PositionRole.GK }
        val nearestOppDist = opponents.minOfOrNull { hypot(it.x - carrier.x, it.y - carrier.y) } ?: 25f

        // 1. Shoot if inside range with viable angle
        val shootMaxDist = pitchConfig.halfLength * 0.47f
        val inShootingRange = distToGoal < shootMaxDist && abs(carrier.y) < pitchConfig.halfWidth * 0.48f
        if (inShootingRange && (distToGoal < shootMaxDist * 0.68f || random.nextFloat() < 0.22f * difficulty.reactionScale)) {
            val aimY = if (carrier.y > 0f) -(pitchConfig.halfGoalWidth * 0.66f) else (pitchConfig.halfGoalWidth * 0.66f)
            val power = (0.62f + (distToGoal / 28f) * 0.36f).coerceIn(0.6f, 0.98f)
            val finesse = distToGoal in 12f..23f && carrier.profile.attributes.shooting >= 74
            return AiDecision(
                moveX = 0f,
                moveY = 0f,
                sprint = false,
                kick = AiKickCommand(KickType.SHOT, oppGoalX, aimY, power, finesse)
            )
        }

        // 2. Cross if wide in attacking final third
        val inCrossZone = (oppGoalX - carrier.x) * attackDir < pitchConfig.halfLength * 0.40f && abs(carrier.y) > pitchConfig.halfWidth * 0.48f
        val strikerInBox = teammates.any { abs(oppGoalX - it.x) < pitchConfig.penaltyAreaLength + 2f && abs(it.y) < pitchConfig.halfPenaltyAreaWidth * 0.6f }
        if (inCrossZone && strikerInBox && random.nextFloat() < 0.38f) {
            val target = teammates.firstOrNull { abs(oppGoalX - it.x) < pitchConfig.penaltyAreaLength + 2f && abs(it.y) < pitchConfig.halfPenaltyAreaWidth * 0.6f }
            if (target != null) {
                return AiDecision(
                    0f, 0f, false,
                    AiKickCommand(KickType.CROSS, target.x + attackDir * 2f, target.y, 0.72f)
                )
            }
        }

        // 3. Evaluate passing / through ball driven by TeamTactics.buildUp
        val underPressure = nearestOppDist < 3.4f
        val buildUpPassRate = when (tactics.buildUp) {
            TacticalBuildUp.POSSESSION -> 0.085f
            TacticalBuildUp.FAST_COUNTER -> 0.062f
            TacticalBuildUp.LONG_BALL -> 0.055f
            TacticalBuildUp.BALANCED -> 0.045f
        }
        val wantsPass = underPressure || random.nextFloat() < (buildUpPassRate * difficulty.reactionScale)
        if (wantsPass) {
            val bestPassTarget = findBestPassOption(carrier, teammates, opponents, attackDir, tactics.buildUp)
            if (bestPassTarget != null) {
                val dist = hypot(bestPassTarget.x - carrier.x, bestPassTarget.y - carrier.y)
                val isThrough = (bestPassTarget.aiState == AiState.MAKE_RUN || tactics.buildUp == TacticalBuildUp.FAST_COUNTER) &&
                    (bestPassTarget.x - carrier.x) * attackDir > 6f
                val leadX = bestPassTarget.x + bestPassTarget.vx * 0.35f + (if (isThrough) attackDir * 4.5f else 0f)
                val leadY = bestPassTarget.y + bestPassTarget.vy * 0.35f
                val power = ((dist / 32f) + 0.24f).coerceIn(0.28f, 0.92f)
                return AiDecision(
                    0f, 0f, false,
                    AiKickCommand(if (isThrough) KickType.THROUGH_BALL else KickType.PASS, leadX, leadY, power)
                )
            } else if (underPressure && (carrier.x * attackDir < -15f)) {
                return AiDecision(
                    0f, 0f, false,
                    AiKickCommand(KickType.CLEARANCE, carrier.x + attackDir * 35f, carrier.y * 0.5f, 0.88f)
                )
            }
        }

        // 4. Smart dribble toward open space / opponent goal avoiding nearest opponent
        val goalVecX = (oppGoalX - carrier.x)
        val goalVecY = (0f - carrier.y) * 0.45f
        val gMag = hypot(goalVecX, goalVecY).coerceAtLeast(1f)
        var steerX = goalVecX / gMag
        var steerY = goalVecY / gMag

        val closestOpp = opponents.minByOrNull { hypot(it.x - carrier.x, it.y - carrier.y) }
        if (closestOpp != null) {
            val ox = carrier.x - closestOpp.x
            val oy = carrier.y - closestOpp.y
            val od = hypot(ox, oy)
            if (od < 6.5f && od > 0.1f) {
                val weight = ((6.5f - od) / 6.5f) * 1.15f
                steerX += (ox / od) * weight
                steerY += (oy / od) * weight
            }
        }

        val sMag = hypot(steerX, steerY).coerceAtLeast(0.01f)
        return AiDecision(
            moveX = steerX / sMag,
            moveY = steerY / sMag,
            sprint = nearestOppDist > 4.5f && carrier.stamina > 25f
        )
    }

    private fun decideOutfieldOffBall(
        player: SimPlayer,
        ball: SimBall,
        players: List<SimPlayer>,
        owner: SimPlayer?,
        formation: Formation,
        mentality: TacticalMentality,
        tactics: TeamTactics,
        teamHasBall: Boolean,
        isPresser: Boolean,
        difficulty: Difficulty,
        pitchConfig: PitchConfig
    ): AiDecision {
        val attackDir = if (player.side == TeamSide.HOME) 1f else -1f
        val ownGoalX = if (player.side == TeamSide.HOME) -pitchConfig.halfLength else pitchConfig.halfLength
        val slot = formation.slots.getOrElse(player.slotIndex) { formation.slots.last() }
        val instruction = tactics.slotInstructions[player.slotIndex] ?: IndividualInstruction.DEFAULT

        // Compute dynamic tactical anchor from formation + ball shift + mentality + TeamTactics
        val ballNormX = ((ball.x / pitchConfig.halfLength) * 0.5f + 0.5f).coerceIn(0f, 1f)
        val ballNormY = ((ball.y / pitchConfig.halfWidth) * 0.5f + 0.5f).coerceIn(0f, 1f)

        val directedBaseX = if (player.side == TeamSide.HOME) slot.baseX else (1f - slot.baseX)
        val rawBaseY = if (player.side == TeamSide.HOME) slot.baseY else (1f - slot.baseY)
        // Offensive width stretches wingers & fullbacks away from centerline when in possession
        val widthMult = if (teamHasBall) tactics.offensiveWidth else 0.92f
        val directedBaseY = (0.5f + (rawBaseY - 0.5f) * widthMult).coerceIn(0.06f, 0.94f)

        val depthBias = ((tactics.defensiveDepth - 1.0f) * 0.14f + tactics.pressStyle.pressDistBonus) * attackDir
        val xShift = (ballNormX - 0.5f) * 0.24f + mentality.lineOffset * attackDir + depthBias +
            (if (teamHasBall) 0.055f * attackDir else -0.045f * attackDir)
        val yShift = (ballNormY - 0.5f) * 0.22f

        var anchorX = ((directedBaseX + xShift).coerceIn(0.08f, 0.92f) - 0.5f) * pitchConfig.pitchLength
        var anchorY = ((directedBaseY + yShift).coerceIn(0.07f, 0.93f) - 0.5f) * pitchConfig.pitchWidth

        if (instruction == IndividualInstruction.STAY_BACK) {
            anchorX = if (player.side == TeamSide.HOME) min(anchorX, -4f) else max(anchorX, 4f)
        }

        // Respect offside line in attack!
        if (teamHasBall) {
            val oppLineX = computeOpponentSecondLastLineX(players, player.side, pitchConfig)
            if (player.side == TeamSide.HOME) {
                val maxSafeX = max(oppLineX - 0.8f, ball.x)
                anchorX = min(anchorX, maxSafeX)
            } else {
                val minSafeX = min(oppLineX + 0.8f, ball.x)
                anchorX = max(anchorX, minSafeX)
            }
        }

        // OUT OF POSSESSION
        if (!teamHasBall) {
            if (isPresser) {
                player.aiState = AiState.PRESS_BALL
                val interceptX = (ball.x + ball.vx * 0.16f).coerceIn(-pitchConfig.halfLength, pitchConfig.halfLength)
                val interceptY = (ball.y + ball.vy * 0.16f).coerceIn(-pitchConfig.halfWidth, pitchConfig.halfWidth)
                player.aiTargetX = interceptX
                player.aiTargetY = interceptY

                val distToBall = hypot(ball.x - player.x, ball.y - player.y)
                val tackleTrigger = owner != null && distToBall < 1.65f && player.tackleCooldown <= 0f &&
                    random.nextFloat() < 0.14f * difficulty.pressScale
                val slideTrigger = owner != null && distToBall in 1.7f..2.6f && player.tackleCooldown <= 0f &&
                    random.nextFloat() < 0.015f * difficulty.pressScale

                val steer = steerToTarget(player, interceptX, interceptY, sprint = distToBall > 3.5f, deadzone = 0.2f)
                return steer.copy(attemptTackle = tackleTrigger, attemptSlide = slideTrigger)
            }

            // Pass-line interception (CGGame::StickOnUserPassline / Intercept)
            if (ball.ownerId == null && ball.passInFlightFromSide != null && ball.passInFlightFromSide != player.side) {
                val futureX = (ball.x + ball.vx * 0.35f).coerceIn(-pitchConfig.halfLength, pitchConfig.halfLength)
                val futureY = (ball.y + ball.vy * 0.35f).coerceIn(-pitchConfig.halfWidth, pitchConfig.halfWidth)
                val dFuture = hypot(futureX - player.x, futureY - player.y)
                if (dFuture < 9.5f && difficulty.reactionScale >= 0.85f) {
                    player.aiState = AiState.INTERCEPT
                    player.aiTargetX = futureX
                    player.aiTargetY = futureY
                    return steerToTarget(player, futureX, futureY, sprint = true, deadzone = 0.2f)
                }
            }

            // Shot-blocking line protection: if opponent carrier is in shooting range, closest CB/CDM steps onto shot lane
            if (owner != null && (player.role == PositionRole.CB || player.role == PositionRole.CDM)) {
                val ownerDistGoal = hypot(ownGoalX - owner.x, owner.y)
                if (ownerDistGoal < pitchConfig.halfLength * 0.45f && hypot(player.x - owner.x, player.y - owner.y) < 12f) {
                    val blockX = owner.x + (ownGoalX - owner.x) * 0.28f
                    val blockY = owner.y * 0.75f
                    player.aiState = AiState.COVER_SPACE
                    player.aiTargetX = blockX
                    player.aiTargetY = blockY
                    return steerToTarget(player, blockX, blockY, sprint = true, deadzone = 0.35f)
                }
            }

            // Defenders mark dangerous opponents inside defensive zone or hold compact line
            if (player.role.line == LineGroup.DEFENSE || player.role == PositionRole.CDM) {
                val nearbyAttacker = players.filter { it.side != player.side && !it.isSentOff && it.role != PositionRole.GK }
                    .minByOrNull { hypot(it.x - anchorX, it.y - anchorY) }
                if (nearbyAttacker != null && hypot(nearbyAttacker.x - anchorX, nearbyAttacker.y - anchorY) < 9.5f) {
                    val markX = nearbyAttacker.x - attackDir * 2.2f
                    val markY = nearbyAttacker.y * 0.92f
                    player.aiState = AiState.MARK_OPPONENT
                    player.aiTargetX = markX
                    player.aiTargetY = markY
                    return steerToTarget(player, markX, markY, sprint = hypot(markX - player.x, markY - player.y) > 6f)
                }
            }

            player.aiState = AiState.COVER_SPACE
            player.aiTargetX = anchorX
            player.aiTargetY = anchorY
            val dist = hypot(anchorX - player.x, anchorY - player.y)
            return steerToTarget(player, anchorX, anchorY, sprint = dist > 9f)
        }

        // IN POSSESSION — Role-based attacking movement
        if (ball.ownerId == null && isPresser) {
            player.aiState = AiState.INTERCEPT
            player.aiTargetX = ball.x
            player.aiTargetY = ball.y
            return steerToTarget(player, ball.x, ball.y, sprint = true, deadzone = 0.2f)
        }

        if (player.giveAndGoTimer > 0f) {
            val runX = (player.x + attackDir * 12f).coerceIn(-pitchConfig.halfLength + 4f, pitchConfig.halfLength - 4f)
            val runY = (player.y * 0.85f).coerceIn(-pitchConfig.halfWidth + 3f, pitchConfig.halfWidth - 3f)
            player.aiState = AiState.MAKE_RUN
            player.aiTargetX = runX
            player.aiTargetY = runY
            return steerToTarget(player, runX, runY, sprint = true)
        }

        when {
            player.role in listOf(PositionRole.ST, PositionRole.LW, PositionRole.RW) || instruction == IndividualInstruction.GET_IN_BEHIND -> {
                val oppLineX = computeOpponentSecondLastLineX(players, player.side, pitchConfig)
                val counterMode = tactics.buildUp in listOf(TacticalBuildUp.FAST_COUNTER, TacticalBuildUp.LONG_BALL)
                val carrierIsBehind = owner != null && (oppLineX - owner.x) * attackDir > (if (counterMode) 4f else 6f)
                if ((carrierIsBehind || instruction == IndividualInstruction.GET_IN_BEHIND) && hypot(player.x - ball.x, player.y - ball.y) > 7f) {
                    val runX = if (player.side == TeamSide.HOME) (oppLineX - 0.6f) else (oppLineX + 0.6f)
                    val wingWidth = (pitchConfig.halfWidth * 0.50f * tactics.offensiveWidth).coerceIn(8f, pitchConfig.halfWidth - 4f)
                    val runY = when (player.role) {
                        PositionRole.LW -> if (player.side == TeamSide.HOME) -wingWidth else wingWidth
                        PositionRole.RW -> if (player.side == TeamSide.HOME) wingWidth else -wingWidth
                        else -> (anchorY + sin((ball.x * 0.2f)) * 4f).coerceIn(-10f, 10f)
                    }
                    player.aiState = AiState.MAKE_RUN
                    player.aiTargetX = runX
                    player.aiTargetY = runY
                    return steerToTarget(player, runX, runY, sprint = true)
                }
                player.aiState = AiState.SUPPORT_ATTACK
                player.aiTargetX = anchorX
                player.aiTargetY = anchorY
                return steerToTarget(player, anchorX, anchorY, sprint = false)
            }
            player.role in listOf(PositionRole.LB, PositionRole.RB) && instruction != IndividualInstruction.STAY_BACK -> {
                val sameFlank = (player.y * ball.y > 0f) && (ball.x * attackDir > -5f)
                val maxFlankX = pitchConfig.halfLength - 10f
                val maxFlankY = pitchConfig.halfWidth - 6f
                val targetX = if (sameFlank) (ball.x + attackDir * 9f).coerceIn(-maxFlankX, maxFlankX) else anchorX
                val targetY = if (sameFlank) (if (anchorY < 0f) -maxFlankY else maxFlankY) else anchorY
                player.aiState = if (sameFlank) AiState.MAKE_RUN else AiState.HOLD_FORMATION
                player.aiTargetX = targetX
                player.aiTargetY = targetY
                return steerToTarget(player, targetX, targetY, sprint = sameFlank)
            }
            player.role in listOf(PositionRole.CAM, PositionRole.CM) || instruction == IndividualInstruction.FREE_ROAM -> {
                val supportSpread = if (tactics.buildUp == TacticalBuildUp.POSSESSION) 6.5f else 9.5f
                val maxMidX = pitchConfig.halfLength - 9f
                val maxMidY = pitchConfig.halfWidth - 4f
                val triX = (anchorX * 0.55f + (ball.x + attackDir * 6f) * 0.45f).coerceIn(-maxMidX, maxMidX)
                val triY = (anchorY * 0.65f + (ball.y + (if (anchorY > ball.y) supportSpread else -supportSpread)) * 0.35f).coerceIn(-maxMidY, maxMidY)
                player.aiState = AiState.SUPPORT_ATTACK
                player.aiTargetX = triX
                player.aiTargetY = triY
                return steerToTarget(player, triX, triY, sprint = false)
            }
            else -> {
                // StickOnUserPassline avoidance: step out of direct carrier-to-goal shadow to offer clean triangle
                val adjustedY = if (owner != null && owner.side == player.side && owner.id != player.id) {
                    val oppGoalX = if (player.side == TeamSide.HOME) pitchConfig.halfLength else -pitchConfig.halfLength
                    val shadowDist = pointToSegmentDistance(anchorX, anchorY, owner.x, owner.y, oppGoalX, 0f)
                    if (shadowDist < 2.4f) {
                        (anchorY + (if (anchorY >= owner.y) 3.8f else -3.8f)).coerceIn(-pitchConfig.halfWidth + 3f, pitchConfig.halfWidth - 3f)
                    } else anchorY
                } else anchorY
                player.aiState = AiState.HOLD_FORMATION
                player.aiTargetX = anchorX
                player.aiTargetY = adjustedY
                return steerToTarget(player, anchorX, adjustedY, sprint = false)
            }
        }
    }

    private fun findBestPassOption(
        carrier: SimPlayer,
        teammates: List<SimPlayer>,
        opponents: List<SimPlayer>,
        attackDir: Float,
        buildUp: TacticalBuildUp = TacticalBuildUp.BALANCED
    ): SimPlayer? {
        var best: SimPlayer? = null
        var bestScore = Float.NEGATIVE_INFINITY

        for (t in teammates) {
            val dist = hypot(t.x - carrier.x, t.y - carrier.y)
            if (dist < 4.5f || dist > (if (buildUp == TacticalBuildUp.LONG_BALL) 46f else 38f)) continue

            val laneClearance = opponents.minOfOrNull { opp ->
                pointToSegmentDistance(opp.x, opp.y, carrier.x, carrier.y, t.x, t.y)
            } ?: 10f
            if (laneClearance < 1.35f && buildUp != TacticalBuildUp.LONG_BALL) continue

            val forwardGain = (t.x - carrier.x) * attackDir
            val spaceAroundTarget = opponents.minOfOrNull { hypot(it.x - t.x, it.y - t.y) } ?: 12f
            val runBonus = if (t.aiState == AiState.MAKE_RUN) 6.5f else 0f
            val forwardWeight = when (buildUp) {
                TacticalBuildUp.POSSESSION -> 0.25f
                TacticalBuildUp.FAST_COUNTER -> 0.95f
                TacticalBuildUp.LONG_BALL -> 1.15f
                TacticalBuildUp.BALANCED -> 0.55f
            }

            val score = forwardGain * forwardWeight +
                spaceAroundTarget.coerceAtMost(10f) * 1.1f +
                laneClearance.coerceAtMost(6f) * 1.4f +
                runBonus -
                (dist * (if (buildUp == TacticalBuildUp.POSSESSION) 0.25f else 0.14f))

            if (score > bestScore) {
                bestScore = score
                best = t
            }
        }
        return best
    }

    private fun computeOpponentSecondLastLineX(players: List<SimPlayer>, attackingSide: TeamSide, pitchConfig: PitchConfig): Float {
        val defenderXs = players.filter { it.side != attackingSide && !it.isSentOff }
            .map { it.x }
        return if (attackingSide == TeamSide.HOME) {
            defenderXs.sortedDescending().getOrElse(1) { pitchConfig.halfLength - 5f }
        } else {
            defenderXs.sorted().getOrElse(1) { -pitchConfig.halfLength + 5f }
        }
    }

    private fun steerToTarget(
        player: SimPlayer,
        targetX: Float,
        targetY: Float,
        sprint: Boolean,
        deadzone: Float = 0.65f
    ): AiDecision {
        val dx = targetX - player.x
        val dy = targetY - player.y
        val dist = hypot(dx, dy)
        if (dist <= deadzone) {
            return AiDecision(0f, 0f, false)
        }
        val scale = (dist / 2.2f).coerceIn(0.35f, 1.0f)
        return AiDecision((dx / dist) * scale, (dy / dist) * scale, sprint && player.stamina > 18f)
    }

    private fun pointToSegmentDistance(
        px: Float, py: Float,
        ax: Float, ay: Float,
        bx: Float, by: Float
    ): Float {
        val abx = bx - ax
        val aby = by - ay
        val lenSq = abx * abx + aby * aby
        if (lenSq < 0.0001f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0f, 1f)
        val cx = ax + t * abx
        val cy = ay + t * aby
        return hypot(px - cx, py - cy)
    }
}
