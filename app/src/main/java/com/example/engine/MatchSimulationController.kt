package com.example.engine

import com.example.model.*
import kotlin.math.*
import kotlin.random.Random

class MatchSimulationController(
    private val homeClub: Club,
    private val awayClub: Club,
    private val homeKitUsed: KitDesign,
    private val awayKitUsed: KitDesign,
    private val matchSettings: MatchSettings,
    private val humanSide: TeamSide = TeamSide.HOME,
    private val isKnockout: Boolean = false,
    private val playerCareerLockId: String? = null,
    private val random: Random = Random.Default
) {
    private val physics = PhysicsEngine(random)
    private val ai = TacticalAiEngine(random)

    private var homeFormation = homeClub.formation
    private var awayFormation = awayClub.formation
    private var homeMentality = homeClub.mentality
    private var awayMentality = awayClub.mentality
    private var homeTactics = homeClub.tactics
    private var awayTactics = awayClub.tactics

    private val players = mutableListOf<SimPlayer>()
    private val homeBench = mutableListOf<PlayerProfile>()
    private val awayBench = mutableListOf<PlayerProfile>()
    private var homeSubsUsed = 0
    private var awaySubsUsed = 0

    private val ball = SimBall()
    private var phase = MatchPhase.KICKOFF
    private var half = 1
    private var halfElapsedSec = 0f
    private var stoppageSec = 0f
    private var phaseTimer = 1.0f
    private var restartSide = TeamSide.HOME
    private var restartX = 0f
    private var restartY = 0f
    private var phaseBanner: String? = "PONTAPÉ INICIAL"
    private var lastScorerText: String? = null

    private var controlledPlayerId: String? = null
    private var lastHomeToucherId: String? = null
    private var lastHomeAssistId: String? = null
    private var lastAwayToucherId: String? = null
    private var lastAwayAssistId: String? = null

    // Offside snapshot captured at moment of pass
    private var offsideFlaggedPlayerIds = emptySet<String>()

    private var stats = MatchStats()
    private val events = mutableListOf<MatchEvent>()

    private var cameraX = 0f
    private var cameraY = 0f
    private var possessionSampleAccum = 0f
    private var activeChargeRatio = 0f
    private val ballTrail = ArrayDeque<Pair<Float, Float>>(6)

    // Instant Goal Replay circular buffer (up to ~2.5s at 60Hz)
    private data class ReplayFrame(
        val players: List<SimPlayer>,
        val ball: SimBall,
        val camX: Float,
        val camY: Float,
        val trail: List<Pair<Float, Float>>
    )
    private val replayBuffer = ArrayDeque<ReplayFrame>(150)
    private var replayClip: List<ReplayFrame> = emptyList()
    private var isReplayActive = false
    private var replayCursor = 0
    private var replayTickToggle = false

    // Penalty shootout tracking
    private val shootoutHomeResults = mutableListOf<Boolean>()
    private val shootoutAwayResults = mutableListOf<Boolean>()
    private var shootoutTurnSide = TeamSide.HOME
    private var shootoutKickReady = false

    private var accumulator = 0f

    init {
        initSquads()
        setupKickoff(TeamSide.HOME)
    }

    private fun initSquads() {
        players.clear()
        homeBench.clear()
        awayBench.clear()

        val homeStarters = pickBestEleven(homeClub)
        homeBench.addAll(homeClub.squad.filter { p -> homeStarters.none { it.id == p.id } })
        homeStarters.forEachIndexed { idx, prof ->
            val slot = homeFormation.slots[idx]
            players.add(
                SimPlayer(
                    id = prof.id,
                    profile = prof,
                    side = TeamSide.HOME,
                    slotIndex = idx,
                    role = slot.role,
                    x = (slot.baseX - 0.5f) * PitchConstants.PITCH_LENGTH,
                    y = (slot.baseY - 0.5f) * PitchConstants.PITCH_WIDTH
                )
            )
        }

        val awayStarters = pickBestEleven(awayClub)
        awayBench.addAll(awayClub.squad.filter { p -> awayStarters.none { it.id == p.id } })
        awayStarters.forEachIndexed { idx, prof ->
            val slot = awayFormation.slots[idx]
            players.add(
                SimPlayer(
                    id = prof.id,
                    profile = prof,
                    side = TeamSide.AWAY,
                    slotIndex = idx,
                    role = slot.role,
                    x = ((1f - slot.baseX) - 0.5f) * PitchConstants.PITCH_LENGTH,
                    y = ((1f - slot.baseY) - 0.5f) * PitchConstants.PITCH_WIDTH
                )
            )
        }

        controlledPlayerId = playerCareerLockId
            ?: players.firstOrNull { it.side == humanSide && it.role == PositionRole.ST }?.id
            ?: players.firstOrNull { it.side == humanSide && it.role != PositionRole.GK }?.id
    }

    private fun pickBestEleven(club: Club): List<PlayerProfile> {
        val remaining = club.squad.toMutableList()
        val chosen = mutableListOf<PlayerProfile>()
        for (slot in club.formation.slots) {
            val best = remaining.minByOrNull { p ->
                val exactMatch = if (p.primaryRole == slot.role) 0 else if (p.primaryRole.line == slot.role.line) 12 else 35
                exactMatch - p.attributes.overall
            } ?: break
            chosen.add(best)
            remaining.remove(best)
        }
        return chosen
    }

    fun setTactics(
        side: TeamSide,
        formation: Formation,
        mentality: TacticalMentality,
        tactics: TeamTactics = if (side == TeamSide.HOME) homeTactics else awayTactics
    ) {
        if (side == TeamSide.HOME) {
            homeFormation = formation
            homeMentality = mentality
            homeTactics = tactics
        } else {
            awayFormation = formation
            awayMentality = mentality
            awayTactics = tactics
        }
    }

    fun performSubstitution(side: TeamSide, outPlayerId: String, inProfile: PlayerProfile): Boolean {
        val subsUsed = if (side == TeamSide.HOME) homeSubsUsed else awaySubsUsed
        if (subsUsed >= 5) return false
        val idx = players.indexOfFirst { it.id == outPlayerId && it.side == side }
        if (idx == -1) return false
        val old = players[idx]
        if (old.isSentOff) return false

        val bench = if (side == TeamSide.HOME) homeBench else awayBench
        if (!bench.removeAll { it.id == inProfile.id }) return false

        players[idx] = SimPlayer(
            id = inProfile.id,
            profile = inProfile,
            side = side,
            slotIndex = old.slotIndex,
            role = old.role,
            x = old.x,
            y = old.y,
            facingAngle = old.facingAngle,
            stamina = 100f
        )
        if (controlledPlayerId == outPlayerId) {
            controlledPlayerId = inProfile.id
        }
        if (side == TeamSide.HOME) homeSubsUsed++ else awaySubsUsed++
        events.add(MatchEvent(currentMinute(), side, inProfile.name, old.profile.name, MatchEventType.SUBSTITUTION))
        return true
    }

    fun startSecondHalf() {
        if (phase != MatchPhase.HALFTIME) return
        half = 2
        halfElapsedSec = 0f
        stoppageSec = 0f
        setupKickoff(TeamSide.AWAY)
    }

    fun startPenaltyShootout() {
        phase = MatchPhase.PENALTY_SHOOTOUT
        shootoutHomeResults.clear()
        shootoutAwayResults.clear()
        shootoutTurnSide = TeamSide.HOME
        setupPenaltySpot(TeamSide.HOME, isShootout = true)
    }

    fun step(frameDeltaSec: Float, input: InputState): MatchSnapshot {
        val clampedDelta = frameDeltaSec.coerceIn(0f, 0.05f)
        activeChargeRatio = input.activeChargeRatio
        accumulator += clampedDelta

        var consumedInput = input
        while (accumulator >= PitchConstants.FIXED_DT) {
            stepFixed(PitchConstants.FIXED_DT, consumedInput)
            // Single-frame trigger actions shouldn't repeat across sub-steps
            consumedInput = consumedInput.copy(
                passAction = null,
                shootAction = null,
                throughAction = null,
                crossAction = null,
                switchRequested = false,
                standTackleRequested = false,
                slideTackleRequested = false
            )
            accumulator -= PitchConstants.FIXED_DT
        }

        // Smooth camera damping (independent of sub-stepping)
        if (!isReplayActive) {
            val lookAheadX = (ball.vx * 0.35f).coerceIn(-8f, 8f)
            val lookAheadY = (ball.vy * 0.25f).coerceIn(-5f, 5f)
            val targetCamX = (ball.x + lookAheadX).coerceIn(-PitchConstants.HALF_LENGTH + 14f, PitchConstants.HALF_LENGTH - 14f)
            val targetCamY = (ball.y + lookAheadY).coerceIn(-PitchConstants.HALF_WIDTH + 9f, PitchConstants.HALF_WIDTH - 9f)
            val camAlpha = 1f - exp(-5.2f * clampedDelta)
            cameraX += (targetCamX - cameraX) * camAlpha
            cameraY += (targetCamY - cameraY) * camAlpha
        }

        return buildSnapshot()
    }

    private fun stepFixed(dt: Float, input: InputState) {
        when (phase) {
            MatchPhase.PRE_MATCH, MatchPhase.HALFTIME, MatchPhase.FULLTIME -> return
            MatchPhase.GOAL_CELEBRATION -> {
                if (isReplayActive) {
                    // Slow-motion playback (~0.5x speed)
                    replayTickToggle = !replayTickToggle
                    if (replayTickToggle) {
                        replayCursor++
                    }
                    if (replayCursor >= replayClip.size || input.passAction != null || input.shootAction != null) {
                        isReplayActive = false
                        replayClip = emptyList()
                        replayBuffer.clear()
                        setupKickoff(restartSide)
                    }
                    return
                }

                phaseTimer -= dt
                for (p in players) {
                    if (p.side == restartSide.opposite()) {
                        val dirX = if (p.id == ball.lastTouchPlayerId) cos(p.runCyclePhase * 0.2f) else 0.4f
                        val dirY = sin(p.slotIndex + p.runCyclePhase * 0.3f)
                        physics.stepPlayerMovement(p, dirX, dirY, wantsSprint = true, dt = dt)
                        p.animState = AnimationState.CELEBRATE
                    } else {
                        physics.stepPlayerMovement(p, 0f, 0f, false, dt)
                    }
                }
                physics.stepBallPhysics(ball, dt)
                if (phaseTimer <= 0f) {
                    if (replayBuffer.size >= 30) {
                        replayClip = replayBuffer.toList()
                        replayCursor = 0
                        replayTickToggle = false
                        isReplayActive = true
                        phaseBanner = "REPLAY DO GOL"
                    } else {
                        setupKickoff(restartSide)
                    }
                }
                return
            }
            MatchPhase.KICKOFF -> {
                phaseTimer -= dt
                if (phaseTimer <= 0f) {
                    phase = MatchPhase.LIVE
                    phaseBanner = null
                    // Kickoff tap
                    val kicker = players.firstOrNull { it.side == restartSide && it.role == PositionRole.ST }
                        ?: players.firstOrNull { it.side == restartSide && it.role != PositionRole.GK }
                    if (kicker != null) {
                        val mate = players.firstOrNull { it.side == restartSide && it.id != kicker.id && it.role != PositionRole.GK }
                        if (mate != null) {
                            physics.executeKick(kicker, ball, KickType.PASS, mate.x, mate.y, 0.4f)
                        }
                    }
                }
                return
            }
            MatchPhase.THROW_IN, MatchPhase.CORNER_KICK, MatchPhase.GOAL_KICK, MatchPhase.FREE_KICK -> {
                handleSetPiecePhase(dt, input)
                return
            }
            MatchPhase.PENALTY_KICK, MatchPhase.PENALTY_SHOOTOUT -> {
                handlePenaltyPhase(dt, input)
                return
            }
            MatchPhase.LIVE -> Unit
        }

        // Update match clock
        halfElapsedSec += dt
        val halfTarget = matchSettings.halfDurationSeconds.toFloat()
        if (halfElapsedSec >= halfTarget && stoppageSec == 0f) {
            stoppageSec = (2f + random.nextInt(3)).coerceAtMost(5f) * (halfTarget / 45f)
            phaseBanner = "+${max(1, (stoppageSec * 45f / halfTarget).roundToInt())} MIN ACRÉSCIMOS"
        }
        if (halfElapsedSec >= halfTarget + stoppageSec) {
            if (half == 1) {
                phase = MatchPhase.HALFTIME
                phaseBanner = "INTERVALO"
                return
            } else {
                if (isKnockout && stats.homeGoals == stats.awayGoals) {
                    startPenaltyShootout()
                } else {
                    phase = MatchPhase.FULLTIME
                    phaseBanner = "FIM DE JOGO"
                }
                return
            }
        }

        // Possession stats sampling
        possessionSampleAccum += dt
        if (possessionSampleAccum >= 0.25f) {
            possessionSampleAccum = 0f
            val side = ball.ownerId?.let { id -> players.find { it.id == id }?.side } ?: ball.lastTouchSide
            if (side == TeamSide.HOME) {
                stats = stats.copy(homePossessionTicks = stats.homePossessionTicks + 1)
            } else if (side == TeamSide.AWAY) {
                stats = stats.copy(awayPossessionTicks = stats.awayPossessionTicks + 1)
            }
        }

        // Player switch logic (manual or automatic when ball is loose/air)
        if (playerCareerLockId == null) {
            val currentCtrl = players.find { it.id == controlledPlayerId }
            val owner = ball.ownerId?.let { id -> players.find { it.id == id } }
            if (owner != null && owner.side == humanSide) {
                controlledPlayerId = owner.id
            } else if (input.switchRequested || currentCtrl == null || currentCtrl.isSentOff) {
                switchToBestHumanPlayer(preferSecond = input.switchRequested)
            } else if (matchSettings.autoSwitchOnAirBalls && ball.ownerId == null && ball.z > 0.7f) {
                val closest = players.filter { it.side == humanSide && !it.isSentOff && it.role != PositionRole.GK }
                    .minByOrNull { hypot(it.x - ball.x, it.y - ball.y) }
                if (closest != null) controlledPlayerId = closest.id
            }
        }

        // Compute AI decisions
        val aiDecisions = ai.computeDecisions(
            players = players,
            ball = ball,
            homeFormation = homeFormation,
            awayFormation = awayFormation,
            homeMentality = homeMentality,
            awayMentality = awayMentality,
            homeTactics = homeTactics,
            awayTactics = awayTactics,
            controlledPlayerId = controlledPlayerId,
            humanPressing = input.press,
            difficulty = matchSettings.difficulty
        )

        // Apply movement & actions for all players
        for (p in players) {
            if (p.id == controlledPlayerId) {
                handleHumanPlayerStep(p, input, dt)
            } else {
                p.isShielding = false
                val dec = aiDecisions[p.id] ?: AiDecision(0f, 0f, false)
                physics.stepPlayerMovement(p, dec.moveX, dec.moveY, dec.sprint, dt)
                if (dec.kick != null && ball.ownerId == p.id) {
                    applyAiKick(p, dec.kick)
                }
                if (dec.attemptTackle) {
                    attemptTackle(p, slide = false)
                } else if (dec.attemptSlide) {
                    attemptTackle(p, slide = true)
                }
            }
        }

        physics.resolvePlayerCollisions(players)

        val postHit = physics.stepBallPhysics(ball, dt)
        if (postHit != null) {
            phaseBanner = "NA TRAVE!"
        }

        // Record ball motion trail when moving fast
        if (hypot(ball.vx, ball.vy) > 13.5f) {
            ballTrail.addLast(ball.x to ball.y)
            while (ballTrail.size > 6) ballTrail.removeFirst()
        } else if (ballTrail.isNotEmpty()) {
            ballTrail.removeFirst()
        }

        physics.processBallControlAndDribble(
            players = players,
            ball = ball,
            dt = dt,
            onGkSave = { gk, parried ->
                stats = if (gk.side == TeamSide.HOME) {
                    stats.copy(homeSaves = stats.homeSaves + 1)
                } else {
                    stats.copy(awaySaves = stats.awaySaves + 1)
                }
                events.add(MatchEvent(currentMinute(), gk.side, gk.profile.name, null, MatchEventType.SAVE))
                phaseBanner = if (parried) "ESPALMOU O GOLEIRO!" else "DEFESA SEGURA!"
            },
            onTouch = { toucher ->
                handleBallTouch(toucher)
            }
        )

        // Record frame into instant goal replay ring buffer
        replayBuffer.addLast(
            ReplayFrame(
                players = players.map { it.copy() },
                ball = ball.copy(),
                camX = cameraX,
                camY = cameraY,
                trail = ballTrail.toList()
            )
        )
        while (replayBuffer.size > 150) replayBuffer.removeFirst()

        checkGoalAndOutOfBounds()
    }

    private fun handleHumanPlayerStep(player: SimPlayer, input: InputState, dt: Float) {
        val hasBall = ball.ownerId == player.id
        var moveX = input.moveX
        var moveY = input.moveY
        var sprint = input.sprint
        val moveMag = hypot(moveX, moveY)

        // Shielding (protect ball with body) when holding Dribble slowly, or directional Skill Cut when moving
        player.isShielding = input.skillDribble && hasBall && moveMag < 0.45f
        if (input.skillDribble && hasBall && moveMag >= 0.45f) {
            sprint = true
            if (player.skillBurstTimer <= 0f) {
                player.skillBurstTimer = 0.42f
                // Quick agility directional cut nudge
                val moveAngle = atan2(moveY, moveX)
                player.vx += cos(moveAngle) * 2.2f
                player.vy += sin(moveAngle) * 2.2f
                // Momentarily wrong-foot closest pressing defender within 2.4m
                val nearbyOpp = players.firstOrNull {
                    it.side != player.side && !it.isSentOff && hypot(it.x - player.x, it.y - player.y) < 2.4f
                }
                if (nearbyOpp != null && player.profile.attributes.dribbling > nearbyOpp.profile.attributes.defending - 6) {
                    nearbyOpp.touchCooldown = 0.38f
                }
            }
        }

        // Hold Press while defending without ball assists closing down ball carrier
        if (input.press && !hasBall && moveMag < 0.15f) {
            val dx = ball.x - player.x
            val dy = ball.y - player.y
            val d = hypot(dx, dy).coerceAtLeast(0.01f)
            moveX = dx / d
            moveY = dy / d
            sprint = d > 3f
        }

        physics.stepPlayerMovement(player, moveX, moveY, sprint, dt)

        val canKickBall = hasBall || (hypot(ball.x - player.x, ball.y - player.y) < 1.85f && ball.z < 2.2f && player.touchCooldown <= 0f)
        val aimAngle = if (moveMag > 0.2f) {
            atan2(input.moveY, input.moveX)
        } else {
            player.facingAngle
        }

        if (canKickBall) {
            when {
                input.shootAction != null -> {
                    val oppGoalX = if (player.side == TeamSide.HOME) PitchConstants.HALF_LENGTH else -PitchConstants.HALF_LENGTH
                    val goalBiasY = (sin(aimAngle) * 3.4f).coerceIn(-3.3f, 3.3f)
                    val kickType = when {
                        ball.z > 1.25f -> KickType.HEADER
                        ball.z in 0.45f..1.25f -> KickType.VOLLEY
                        input.shootAction.chip -> KickType.CHIP_SHOT
                        input.shootAction.lowDriven || (input.sprint && input.shootAction.power > 0.78f && !input.shootAction.finesse) -> KickType.LOW_DRIVEN_SHOT
                        else -> KickType.SHOT
                    }
                    when (kickType) {
                        KickType.VOLLEY -> phaseBanner = "VOLEIO!"
                        KickType.CHIP_SHOT -> phaseBanner = "CAVADINHA!"
                        KickType.LOW_DRIVEN_SHOT -> phaseBanner = "CHUTE RASTEIRO!"
                        KickType.SHOT -> if (input.shootAction.power in 0.68f..0.88f) phaseBanner = "CHUTE CALIBRADO!"
                        else -> Unit
                    }
                    physics.executeKick(player, ball, kickType, oppGoalX, goalBiasY, input.shootAction.power, input.shootAction.finesse)
                    recordShot(player.side, abs(goalBiasY) < PitchConstants.HALF_GOAL_WIDTH + 0.5f)
                }
                input.passAction != null -> {
                    val target = findDirectedTeammate(player, aimAngle, input.passAction.power)
                    if (target != null) {
                        val tx = target.x + target.vx * 0.3f
                        val ty = target.y + target.vy * 0.3f
                        snapshotOffsideOnPass(player)
                        physics.executeKick(player, ball, KickType.PASS, tx, ty, input.passAction.power)
                    } else {
                        val tx = player.x + cos(aimAngle) * (12f + input.passAction.power * 16f)
                        val ty = player.y + sin(aimAngle) * (12f + input.passAction.power * 16f)
                        snapshotOffsideOnPass(player)
                        physics.executeKick(player, ball, KickType.PASS, tx, ty, input.passAction.power)
                    }
                    player.giveAndGoTimer = 1.9f
                    recordPassAttempt(player.side)
                }
                input.throughAction != null -> {
                    val target = findDirectedTeammate(player, aimAngle, 0.8f)
                    val attackDir = if (player.side == TeamSide.HOME) 1f else -1f
                    val tx = if (target != null) target.x + attackDir * 7.5f else player.x + cos(aimAngle) * 24f
                    val ty = if (target != null) target.y + target.vy * 0.4f else player.y + sin(aimAngle) * 24f
                    snapshotOffsideOnPass(player)
                    physics.executeKick(player, ball, KickType.THROUGH_BALL, tx, ty, input.throughAction.power)
                    recordPassAttempt(player.side)
                }
                input.crossAction != null -> {
                    val oppGoalX = if (player.side == TeamSide.HOME) PitchConstants.HALF_LENGTH - 11f else -PitchConstants.HALF_LENGTH + 11f
                    val striker = players.firstOrNull {
                        it.side == player.side && it.id != player.id && it.role != PositionRole.GK &&
                            abs(it.x - oppGoalX) < 16f
                    }
                    val tx = striker?.x ?: oppGoalX
                    val ty = striker?.y ?: 0f
                    val crossType = if (input.crossAction.power < 0.45f) KickType.LOW_CROSS else KickType.CROSS
                    snapshotOffsideOnPass(player)
                    physics.executeKick(player, ball, crossType, tx, ty, input.crossAction.power)
                    recordPassAttempt(player.side)
                }
            }
        } else {
            // Defending actions
            if (input.standTackleRequested) {
                attemptTackle(player, slide = false)
            } else if (input.slideTackleRequested) {
                attemptTackle(player, slide = true)
            }
        }
    }

    private fun applyAiKick(player: SimPlayer, cmd: AiKickCommand) {
        if (cmd.type in listOf(KickType.PASS, KickType.THROUGH_BALL, KickType.CROSS, KickType.LOW_CROSS)) {
            snapshotOffsideOnPass(player)
            recordPassAttempt(player.side)
        } else if (cmd.type in listOf(KickType.SHOT, KickType.CHIP_SHOT, KickType.LOW_DRIVEN_SHOT, KickType.VOLLEY)) {
            recordShot(player.side, abs(cmd.targetY) < PitchConstants.HALF_GOAL_WIDTH + 0.4f)
        }
        physics.executeKick(player, ball, cmd.type, cmd.targetX, cmd.targetY, cmd.power, cmd.finesse)
    }

    private fun snapshotOffsideOnPass(passer: SimPlayer) {
        val oppSecondLastX = computeSecondLastDefenderX(passer.side)
        val flagged = mutableSetOf<String>()
        for (p in players) {
            if (p.side != passer.side || p.id == passer.id || p.isSentOff || p.role == PositionRole.GK) continue
            val inOppHalf = if (passer.side == TeamSide.HOME) p.x > 0.2f else p.x < -0.2f
            val aheadOfBall = if (passer.side == TeamSide.HOME) p.x > ball.x + 0.3f else p.x < ball.x - 0.3f
            val aheadOfDef = if (passer.side == TeamSide.HOME) p.x > oppSecondLastX + 0.35f else p.x < oppSecondLastX - 0.35f
            if (inOppHalf && aheadOfBall && aheadOfDef) {
                flagged.add(p.id)
            }
        }
        offsideFlaggedPlayerIds = flagged
    }

    private fun computeSecondLastDefenderX(attackingSide: TeamSide): Float {
        val xs = players.filter { it.side != attackingSide && !it.isSentOff }.map { it.x }
        return if (attackingSide == TeamSide.HOME) {
            xs.sortedDescending().getOrElse(1) { PitchConstants.HALF_LENGTH - 4f }
        } else {
            xs.sorted().getOrElse(1) { -PitchConstants.HALF_LENGTH + 4f }
        }
    }

    private fun handleBallTouch(toucher: SimPlayer) {
        // Check offside if receiving own team's pass
        if (toucher.id in offsideFlaggedPlayerIds && ball.passInFlightFromSide == toucher.side) {
            offsideFlaggedPlayerIds = emptySet()
            stats = if (toucher.side == TeamSide.HOME) {
                stats.copy(homeOffsides = stats.homeOffsides + 1)
            } else {
                stats.copy(awayOffsides = stats.awayOffsides + 1)
            }
            triggerFreeKick(toucher.side.opposite(), toucher.x, toucher.y, banner = "IMPEDIMENTO!")
            return
        }
        offsideFlaggedPlayerIds = emptySet()

        if (ball.passInFlightFromSide == toucher.side) {
            stats = if (toucher.side == TeamSide.HOME) {
                stats.copy(homePassesCompleted = stats.homePassesCompleted + 1)
            } else {
                stats.copy(awayPassesCompleted = stats.awayPassesCompleted + 1)
            }
        }

        if (toucher.side == TeamSide.HOME) {
            if (lastHomeToucherId != toucher.id) {
                lastHomeAssistId = lastHomeToucherId
                lastHomeToucherId = toucher.id
            }
        } else {
            if (lastAwayToucherId != toucher.id) {
                lastAwayAssistId = lastAwayToucherId
                lastAwayToucherId = toucher.id
            }
        }
    }

    private fun attemptTackle(tackler: SimPlayer, slide: Boolean) {
        if (tackler.tackleCooldown > 0f || tackler.stunTimer > 0f) return
        tackler.tackleCooldown = if (slide) 1.25f else 0.7f

        if (slide) {
            val lungeSpeed = 11.5f
            tackler.vx = cos(tackler.facingAngle) * lungeSpeed
            tackler.vy = sin(tackler.facingAngle) * lungeSpeed
            tackler.animState = AnimationState.SLIDE_TACKLE
            tackler.animTimer = 0.45f
            tackler.stunTimer = 0.42f
        } else {
            tackler.animState = AnimationState.KICK
            tackler.animTimer = 0.25f
        }

        val reach = if (slide) 1.95f else 1.45f
        val distBall = hypot(ball.x - tackler.x, ball.y - tackler.y)
        val oppCarrier = ball.ownerId?.let { id -> players.find { it.id == id && it.side != tackler.side } }

        val defSkill = (tackler.profile.attributes.defending - 40) / 59f
        if (distBall < reach) {
            // Cleanly won the ball!
            ball.ownerId = null
            ball.vx = cos(tackler.facingAngle) * (if (slide) 9f else 5.5f)
            ball.vy = sin(tackler.facingAngle) * (if (slide) 9f else 5.5f)
            ball.vz = 0.5f
            ball.lastTouchPlayerId = tackler.id
            ball.lastTouchSide = tackler.side
            stats = if (tackler.side == TeamSide.HOME) {
                stats.copy(homeTackles = stats.homeTackles + 1)
            } else {
                stats.copy(awayTackles = stats.awayTackles + 1)
            }
            if (oppCarrier != null) {
                oppCarrier.stunTimer = 0.28f
                oppCarrier.animState = AnimationState.STUMBLE
                oppCarrier.animTimer = 0.28f
            }
            return
        }

        // Missed ball — check if we clipped an opponent -> Foul!
        val victim = players.firstOrNull {
            it.side != tackler.side && !it.isSentOff && hypot(it.x - tackler.x, it.y - tackler.y) < (reach * 0.92f)
        }
        if (victim != null) {
            val foulProb = (if (slide) 0.72f else 0.38f) * (1.15f - defSkill * 0.45f)
            if (random.nextFloat() < foulProb) {
                callFoul(tackler, victim, slide)
            }
        }
    }

    private fun callFoul(offender: SimPlayer, victim: SimPlayer, severeSlide: Boolean) {
        stats = if (offender.side == TeamSide.HOME) {
            stats.copy(homeFouls = stats.homeFouls + 1)
        } else {
            stats.copy(awayFouls = stats.awayFouls + 1)
        }
        victim.stunTimer = 0.65f
        victim.animState = AnimationState.STUMBLE
        victim.animTimer = 0.65f

        // Card decision
        val cardRoll = random.nextFloat()
        val isYellow = severeSlide && cardRoll < 0.62f || (!severeSlide && cardRoll < 0.22f)
        if (isYellow) {
            offender.yellowCards++
            if (offender.yellowCards >= 2) {
                offender.isSentOff = true
                stats = if (offender.side == TeamSide.HOME) stats.copy(homeReds = stats.homeReds + 1) else stats.copy(awayReds = stats.awayReds + 1)
                events.add(MatchEvent(currentMinute(), offender.side, offender.profile.name, null, MatchEventType.RED_CARD))
                phaseBanner = "CARTÃO VERMELHO! ${offender.profile.name}"
            } else {
                stats = if (offender.side == TeamSide.HOME) stats.copy(homeYellows = stats.homeYellows + 1) else stats.copy(awayYellows = stats.awayYellows + 1)
                events.add(MatchEvent(currentMinute(), offender.side, offender.profile.name, null, MatchEventType.YELLOW_CARD))
                phaseBanner = "CARTÃO AMARELO: ${offender.profile.name}"
            }
        }

        // Penalty if foul happened inside offender's own penalty area
        val insideOffenderBox = abs(victim.y) <= PitchConstants.HALF_PENALTY_AREA_WIDTH &&
            if (offender.side == TeamSide.HOME) {
                victim.x <= -PitchConstants.HALF_LENGTH + PitchConstants.PENALTY_AREA_LENGTH
            } else {
                victim.x >= PitchConstants.HALF_LENGTH - PitchConstants.PENALTY_AREA_LENGTH
            }

        if (insideOffenderBox) {
            setupPenaltySpot(victim.side, isShootout = false)
        } else {
            triggerFreeKick(victim.side, victim.x, victim.y, banner = phaseBanner ?: "FALTA!")
        }
    }

    private fun checkGoalAndOutOfBounds() {
        // 1. Goal check
        if (abs(ball.y) < PitchConstants.HALF_GOAL_WIDTH && ball.z < PitchConstants.GOAL_HEIGHT) {
            if (ball.x > PitchConstants.HALF_LENGTH + 0.15f) {
                onGoalScored(TeamSide.HOME)
                return
            } else if (ball.x < -PitchConstants.HALF_LENGTH - 0.15f) {
                onGoalScored(TeamSide.AWAY)
                return
            }
        }

        // 2. Endlines (Corner vs Goal Kick)
        if (ball.x > PitchConstants.HALF_LENGTH + 0.3f || ball.x < -PitchConstants.HALF_LENGTH - 0.3f) {
            val endSide = if (ball.x > 0f) TeamSide.AWAY else TeamSide.HOME // defending team of that goal
            val lastSide = ball.lastTouchSide ?: endSide
            if (lastSide == endSide) {
                // Corner kick for attacking team
                val atkSide = endSide.opposite()
                stats = if (atkSide == TeamSide.HOME) stats.copy(homeCorners = stats.homeCorners + 1) else stats.copy(awayCorners = stats.awayCorners + 1)
                phase = MatchPhase.CORNER_KICK
                restartSide = atkSide
                restartX = if (ball.x > 0f) PitchConstants.HALF_LENGTH - 0.4f else -PitchConstants.HALF_LENGTH + 0.4f
                restartY = if (ball.y > 0f) PitchConstants.HALF_WIDTH - 0.4f else -PitchConstants.HALF_WIDTH + 0.4f
                placeBallAtRestart(restartX, restartY)
                phaseTimer = 1.2f
                phaseBanner = "ESCANTEIO"
            } else {
                // Goal kick for defending team
                phase = MatchPhase.GOAL_KICK
                restartSide = endSide
                restartX = if (endSide == TeamSide.HOME) -PitchConstants.HALF_LENGTH + 5.5f else PitchConstants.HALF_LENGTH - 5.5f
                restartY = if (ball.y > 0f) 4.5f else -4.5f
                placeBallAtRestart(restartX, restartY)
                phaseTimer = 1.1f
                phaseBanner = "TIRO DE META"
            }
            return
        }

        // 3. Touchlines (Throw-in)
        if (abs(ball.y) > PitchConstants.HALF_WIDTH + 0.3f) {
            val throwSide = (ball.lastTouchSide ?: TeamSide.HOME).opposite()
            phase = MatchPhase.THROW_IN
            restartSide = throwSide
            restartX = ball.x.coerceIn(-PitchConstants.HALF_LENGTH + 1.5f, PitchConstants.HALF_LENGTH - 1.5f)
            restartY = if (ball.y > 0f) PitchConstants.HALF_WIDTH - 0.2f else -PitchConstants.HALF_WIDTH + 0.2f
            placeBallAtRestart(restartX, restartY)
            phaseTimer = 1.0f
            phaseBanner = "LATERAL"
        }
    }

    private fun onGoalScored(scoringSide: TeamSide) {
        ball.netRippleTimer = 1.25f
        ball.netRippleSide = scoringSide.opposite()

        val scorerId = if (scoringSide == TeamSide.HOME) {
            players.find { it.id == ball.lastTouchPlayerId && it.side == TeamSide.HOME }?.id ?: lastHomeToucherId
        } else {
            players.find { it.id == ball.lastTouchPlayerId && it.side == TeamSide.AWAY }?.id ?: lastAwayToucherId
        }
        val scorer = players.find { it.id == scorerId }
            ?: players.firstOrNull { it.side == scoringSide && it.role == PositionRole.ST }
        val assistId = if (scoringSide == TeamSide.HOME) lastHomeAssistId else lastAwayAssistId
        val assister = players.find { it.id == assistId && it.id != scorer?.id && it.side == scoringSide }

        stats = if (scoringSide == TeamSide.HOME) {
            stats.copy(homeGoals = stats.homeGoals + 1)
        } else {
            stats.copy(awayGoals = stats.awayGoals + 1)
        }

        val scorerName = scorer?.profile?.name ?: if (scoringSide == TeamSide.HOME) homeClub.shortName else awayClub.shortName
        events.add(MatchEvent(currentMinute(), scoringSide, scorerName, assister?.profile?.name, MatchEventType.GOAL))

        lastScorerText = "$scorerName ${currentMinute()}'"
        phaseBanner = "GOOOOL! $scorerName"
        phase = MatchPhase.GOAL_CELEBRATION
        phaseTimer = 1.25f
        isReplayActive = false
        restartSide = scoringSide.opposite()
    }

    private fun setupKickoff(kickoffSide: TeamSide) {
        phase = MatchPhase.KICKOFF
        restartSide = kickoffSide
        restartX = 0f
        restartY = 0f
        placeBallAtRestart(0f, 0f)
        phaseTimer = 1.0f
        phaseBanner = if (half == 1 && halfElapsedSec < 1f) "1º TEMPO" else if (half == 2 && halfElapsedSec < 1f) "2º TEMPO" else "REINÍCIO"

        for (p in players) {
            if (p.isSentOff) continue
            val formation = if (p.side == TeamSide.HOME) homeFormation else awayFormation
            val slot = formation.slots.getOrElse(p.slotIndex) { formation.slots.last() }
            val rawX = if (p.side == TeamSide.HOME) slot.baseX else (1f - slot.baseX)
            val rawY = if (p.side == TeamSide.HOME) slot.baseY else (1f - slot.baseY)
            var px = (rawX - 0.5f) * PitchConstants.PITCH_LENGTH
            val py = (rawY - 0.5f) * PitchConstants.PITCH_WIDTH
            // Keep everyone in their own half
            px = if (p.side == TeamSide.HOME) px.coerceAtMost(-1.8f) else px.coerceAtLeast(1.8f)
            if (p.side == kickoffSide && p.role == PositionRole.ST) {
                px = if (p.side == TeamSide.HOME) -0.9f else 0.9f
                p.y = 0f
            } else {
                p.y = py
            }
            p.x = px
            p.vx = 0f
            p.vy = 0f
            p.animState = AnimationState.IDLE
            p.facingAngle = if (p.side == TeamSide.HOME) 0f else PI.toFloat()
        }
    }

    private fun triggerFreeKick(awardedSide: TeamSide, x: Float, y: Float, banner: String) {
        phase = MatchPhase.FREE_KICK
        restartSide = awardedSide
        restartX = x.coerceIn(-PitchConstants.HALF_LENGTH + 3f, PitchConstants.HALF_LENGTH - 3f)
        restartY = y.coerceIn(-PitchConstants.HALF_WIDTH + 2f, PitchConstants.HALF_WIDTH - 2f)
        placeBallAtRestart(restartX, restartY)
        phaseTimer = 1.15f
        phaseBanner = banner
    }

    private fun setupPenaltySpot(takingSide: TeamSide, isShootout: Boolean) {
        phase = if (isShootout) MatchPhase.PENALTY_SHOOTOUT else MatchPhase.PENALTY_KICK
        restartSide = takingSide
        val goalX = if (takingSide == TeamSide.HOME) PitchConstants.HALF_LENGTH else -PitchConstants.HALF_LENGTH
        val dir = if (takingSide == TeamSide.HOME) 1f else -1f
        restartX = goalX - dir * 11f
        restartY = 0f
        placeBallAtRestart(restartX, 0f)
        phaseTimer = 1.4f
        shootoutKickReady = true
        phaseBanner = if (isShootout) "DISPUTA DE PÊNALTIS" else "PÊNALTI!"

        // Place taker, GK, and push everyone else outside penalty box
        val taker = players.filter { it.side == takingSide && !it.isSentOff && it.role != PositionRole.GK }
            .maxByOrNull { it.profile.attributes.shooting }
        val gk = players.firstOrNull { it.side == takingSide.opposite() && it.role == PositionRole.GK }

        if (taker != null) {
            taker.x = restartX - dir * 1.4f
            taker.y = 0f
            taker.vx = 0f
            taker.vy = 0f
            taker.facingAngle = if (takingSide == TeamSide.HOME) 0f else PI.toFloat()
            if (takingSide == humanSide && playerCareerLockId == null) {
                controlledPlayerId = taker.id
            }
        }
        if (gk != null) {
            gk.x = goalX - dir * 0.45f
            gk.y = 0f
            gk.vx = 0f
            gk.vy = 0f
            gk.facingAngle = if (takingSide == TeamSide.HOME) PI.toFloat() else 0f
        }
        for (p in players) {
            if (p.id != taker?.id && p.id != gk?.id && !p.isSentOff) {
                p.x = goalX - dir * (PitchConstants.PENALTY_AREA_LENGTH + 3.5f + (p.slotIndex % 4) * 2.5f)
                p.y = ((p.slotIndex - 5) * 4.2f).coerceIn(-25f, 25f)
                p.vx = 0f
                p.vy = 0f
            }
        }
    }

    private fun handleSetPiecePhase(dt: Float, input: InputState) {
        val taker = players.filter { it.side == restartSide && !it.isSentOff && (phase != MatchPhase.GOAL_KICK || it.role == PositionRole.GK) }
            .minByOrNull { hypot(it.x - restartX, it.y - restartY) }

        if (taker != null) {
            taker.x = restartX - (if (restartSide == TeamSide.HOME) 0.8f else -0.8f)
            taker.y = restartY
            taker.vx = 0f
            taker.vy = 0f
            if (restartSide == humanSide && playerCareerLockId == null) {
                controlledPlayerId = taker.id
            }
        }

        // Gently move non-takers into sensible positions
        for (p in players) {
            if (p.id != taker?.id && !p.isSentOff) {
                physics.stepPlayerMovement(p, 0f, 0f, false, dt)
            }
        }

        phaseTimer -= dt
        val humanTriggered = restartSide == humanSide && (input.passAction != null || input.crossAction != null || input.shootAction != null)

        if (phaseTimer <= 0f || humanTriggered) {
            if (taker != null) {
                val attackDir = if (restartSide == TeamSide.HOME) 1f else -1f
                val mate = players.filter { it.side == restartSide && it.id != taker.id && !it.isSentOff && it.role != PositionRole.GK }
                    .minByOrNull { hypot(it.x - (taker.x + attackDir * 14f), it.y - taker.y * 0.6f) }
                val aimX = if (humanTriggered && hypot(input.moveX, input.moveY) > 0.2f) {
                    taker.x + input.moveX * 22f
                } else {
                    mate?.x ?: (taker.x + attackDir * 16f)
                }
                val aimY = if (humanTriggered && hypot(input.moveX, input.moveY) > 0.2f) {
                    taker.y + input.moveY * 22f
                } else {
                    mate?.y ?: 0f
                }
                val kickType = if (phase == MatchPhase.CORNER_KICK) KickType.CROSS else KickType.PASS
                physics.executeKick(taker, ball, kickType, aimX, aimY, 0.72f)
                recordPassAttempt(restartSide)
            }
            phase = MatchPhase.LIVE
            phaseBanner = null
        }
    }

    private fun handlePenaltyPhase(dt: Float, input: InputState) {
        val isShootout = phase == MatchPhase.PENALTY_SHOOTOUT
        val takingSide = restartSide
        val dir = if (takingSide == TeamSide.HOME) 1f else -1f
        val goalX = if (takingSide == TeamSide.HOME) PitchConstants.HALF_LENGTH else -PitchConstants.HALF_LENGTH

        val taker = players.filter { it.side == takingSide && !it.isSentOff && it.role != PositionRole.GK }
            .maxByOrNull { it.profile.attributes.shooting }
        val gk = players.firstOrNull { it.side == takingSide.opposite() && it.role == PositionRole.GK }

        if (shootoutKickReady) {
            phaseTimer -= dt
            val humanShoot = takingSide == humanSide && input.shootAction != null
            val aiReady = (takingSide != humanSide || !isShootout) && phaseTimer <= 0f

            if (humanShoot || aiReady || (isShootout && phaseTimer <= -1.2f)) {
                shootoutKickReady = false
                if (taker != null) {
                    val aimY = if (humanShoot && abs(input.moveY) > 0.15f) {
                        (input.moveY * 3.3f).coerceIn(-3.3f, 3.3f)
                    } else {
                        if (random.nextBoolean()) 2.7f else -2.7f
                    }
                    val power = input.shootAction?.power ?: (0.76f + random.nextFloat() * 0.2f)
                    physics.executeKick(taker, ball, KickType.SHOT, goalX, aimY, power, finesse = true)
                    recordShot(takingSide, true)
                }
                if (gk != null) {
                    val diveDir = if (takingSide.opposite() == humanSide && abs(input.moveY) > 0.2f) {
                        sign(input.moveY)
                    } else {
                        if (random.nextBoolean()) 1f else -1f
                    }
                    gk.vy = diveDir * 6.2f
                    gk.animState = AnimationState.GK_DIVE
                    gk.animTimer = 0.65f
                }
                phaseTimer = 1.8f
            }
            return
        }

        // Ball is in flight during penalty!
        if (gk != null) {
            gk.y = (gk.y + gk.vy * dt).coerceIn(-PitchConstants.HALF_GOAL_WIDTH, PitchConstants.HALF_GOAL_WIDTH)
            gk.vy *= exp(-2.5f * dt)
            // GK save collision check
            if (hypot(ball.x - gk.x, ball.y - gk.y) < 1.35f && ball.z < 2.3f) {
                ball.vx = -ball.vx * 0.4f
                ball.vy = (ball.y - gk.y) * 5f
                ball.vz = 2.5f
                if (isShootout) {
                    finishShootoutKick(scored = false)
                } else {
                    phase = MatchPhase.LIVE
                    phaseBanner = "DEFENDEU O GOLEIRO!"
                }
                return
            }
        }

        physics.stepBallPhysics(ball, dt)
        val scored = abs(ball.y) < PitchConstants.HALF_GOAL_WIDTH &&
            ((takingSide == TeamSide.HOME && ball.x > PitchConstants.HALF_LENGTH) ||
                (takingSide == TeamSide.AWAY && ball.x < -PitchConstants.HALF_LENGTH))

        if (scored) {
            if (isShootout) {
                finishShootoutKick(scored = true)
            } else {
                onGoalScored(takingSide)
            }
            return
        }

        phaseTimer -= dt
        if (phaseTimer <= 0f) {
            if (isShootout) {
                finishShootoutKick(scored = false)
            } else {
                phase = MatchPhase.LIVE
                phaseBanner = null
            }
        }
    }

    private fun finishShootoutKick(scored: Boolean) {
        if (shootoutTurnSide == TeamSide.HOME) {
            shootoutHomeResults.add(scored)
        } else {
            shootoutAwayResults.add(scored)
        }
        phaseBanner = if (scored) "GOL DE PÊNALTI!" else "PERDEU!"

        // Check shootout winner (best of 5, then sudden death)
        val hTaken = shootoutHomeResults.size
        val aTaken = shootoutAwayResults.size
        val hGoals = shootoutHomeResults.count { it }
        val aGoals = shootoutAwayResults.count { it }

        val decided = if (hTaken <= 5 && aTaken <= 5) {
            val hRem = 5 - hTaken
            val aRem = 5 - aTaken
            (hGoals > aGoals + aRem) || (aGoals > hGoals + hRem) || (hTaken == 5 && aTaken == 5 && hGoals != aGoals)
        } else {
            hTaken == aTaken && hGoals != aGoals
        }

        if (decided) {
            phase = MatchPhase.FULLTIME
            phaseBanner = if (hGoals > aGoals) "${homeClub.shortName} VENCE NOS PÊNALTIS!" else "${awayClub.shortName} VENCE NOS PÊNALTIS!"
            return
        }

        shootoutTurnSide = shootoutTurnSide.opposite()
        setupPenaltySpot(shootoutTurnSide, isShootout = true)
    }

    private fun placeBallAtRestart(x: Float, y: Float) {
        ball.x = x
        ball.y = y
        ball.z = 0f
        ball.vx = 0f
        ball.vy = 0f
        ball.vz = 0f
        ball.spin = 0f
        ball.ownerId = null
        ball.passInFlightFromSide = null
    }

    private fun switchToBestHumanPlayer(preferSecond: Boolean) {
        val candidates = players.filter { it.side == humanSide && !it.isSentOff && it.role != PositionRole.GK }
            .sortedBy { hypot(it.x - ball.x, it.y - ball.y) }
        if (candidates.isEmpty()) return
        controlledPlayerId = if (preferSecond && candidates.first().id == controlledPlayerId && candidates.size > 1) {
            candidates[1].id
        } else {
            candidates.first().id
        }
    }

    private fun findDirectedTeammate(passer: SimPlayer, aimAngle: Float, power: Float): SimPlayer? {
        val aimX = cos(aimAngle)
        val aimY = sin(aimAngle)
        val idealDist = 8f + power * 26f
        return players
            .filter { it.side == passer.side && it.id != passer.id && !it.isSentOff }
            .mapNotNull { mate ->
                val dx = mate.x - passer.x
                val dy = mate.y - passer.y
                val dist = hypot(dx, dy)
                if (dist < 2f || dist > 46f) return@mapNotNull null
                val dot = (dx / dist) * aimX + (dy / dist) * aimY
                if (dot < 0.35f) return@mapNotNull null
                val score = dot * 25f - abs(dist - idealDist) * 0.45f
                mate to score
            }
            .maxByOrNull { it.second }?.first
    }

    private fun recordPassAttempt(side: TeamSide) {
        stats = if (side == TeamSide.HOME) {
            stats.copy(homePasses = stats.homePasses + 1)
        } else {
            stats.copy(awayPasses = stats.awayPasses + 1)
        }
    }

    private fun recordShot(side: TeamSide, onTarget: Boolean) {
        stats = if (side == TeamSide.HOME) {
            stats.copy(
                homeShots = stats.homeShots + 1,
                homeShotsOnTarget = stats.homeShotsOnTarget + (if (onTarget) 1 else 0)
            )
        } else {
            stats.copy(
                awayShots = stats.awayShots + 1,
                awayShotsOnTarget = stats.awayShotsOnTarget + (if (onTarget) 1 else 0)
            )
        }
    }

    private fun currentMinute(): Int {
        val halfTarget = matchSettings.halfDurationSeconds.toFloat().coerceAtLeast(30f)
        val halfMin = ((halfElapsedSec / halfTarget) * 45f).toInt().coerceIn(0, 48)
        return (if (half == 1) halfMin else 45 + halfMin).coerceIn(1, 95)
    }

    private fun buildSnapshot(): MatchSnapshot {
        val halfTarget = matchSettings.halfDurationSeconds.toFloat().coerceAtLeast(30f)
        val baseMin = ((halfElapsedSec.coerceAtMost(halfTarget) / halfTarget) * 45f).toInt()
        val displayMin = if (half == 1) baseMin else 45 + baseMin
        val totalFootballSeconds = (((half - 1) * 45f * 60f) + (halfElapsedSec.coerceAtMost(halfTarget) / halfTarget) * 45f * 60f).toInt()
        val stopMin = if (halfElapsedSec > halfTarget) {
            ((halfElapsedSec - halfTarget) / halfTarget * 45f).toInt().coerceAtLeast(1)
        } else 0

        val ctrl = players.find { it.id == controlledPlayerId }
        val nextSwitch = if (ball.ownerId != controlledPlayerId) {
            players.filter { it.side == humanSide && !it.isSentOff && it.role != PositionRole.GK && it.id != controlledPlayerId }
                .minByOrNull { hypot(it.x - ball.x, it.y - ball.y) }?.id
        } else null
        val passCand = if (ctrl != null && ball.ownerId == ctrl.id) {
            findDirectedTeammate(ctrl, ctrl.facingAngle, 0.55f)?.id
        } else null

        val activeReplayFrame = if (isReplayActive && replayClip.isNotEmpty()) {
            replayClip[replayCursor.coerceIn(0, replayClip.lastIndex)]
        } else null

        val renderPlayers = activeReplayFrame?.players ?: players.map { it.copy() }
        val renderBall = activeReplayFrame?.ball ?: ball.copy()
        val renderCamX = activeReplayFrame?.camX ?: cameraX
        val renderCamY = activeReplayFrame?.camY ?: cameraY
        val renderTrail = activeReplayFrame?.trail ?: ballTrail.toList()

        return MatchSnapshot(
            homeClub = homeClub,
            awayClub = awayClub,
            homeKitUsed = homeKitUsed,
            awayKitUsed = awayKitUsed,
            players = renderPlayers,
            ball = renderBall,
            phase = phase,
            half = half,
            matchMinute = displayMin,
            matchClockSeconds = totalFootballSeconds,
            stoppageMinutes = stopMin,
            phaseBanner = phaseBanner,
            lastScorerText = lastScorerText,
            controlledPlayerId = controlledPlayerId,
            nextSwitchCandidateId = nextSwitch,
            passTargetCandidateId = passCand,
            activeChargeRatio = activeChargeRatio,
            ballTrail = renderTrail,
            isReplayActive = isReplayActive,
            humanSide = humanSide,
            stats = stats,
            events = events.toList(),
            cameraX = renderCamX,
            cameraY = renderCamY,
            cameraZoom = matchSettings.cameraZoom,
            restartSide = restartSide,
            restartX = restartX,
            restartY = restartY,
            homeBench = homeBench.toList(),
            awayBench = awayBench.toList(),
            homeSubsUsed = homeSubsUsed,
            awaySubsUsed = awaySubsUsed,
            isExtraTimeOrPenaltiesAllowed = isKnockout,
            shootoutHomeResults = shootoutHomeResults.toList(),
            shootoutAwayResults = shootoutAwayResults.toList(),
            shootoutTurnSide = shootoutTurnSide,
            playerCareerLockId = playerCareerLockId
        )
    }

    private fun TeamSide.opposite(): TeamSide = if (this == TeamSide.HOME) TeamSide.AWAY else TeamSide.HOME
}
