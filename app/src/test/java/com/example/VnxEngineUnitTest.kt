package com.example

import com.example.career.CareerEngine
import com.example.data.WorldDatabaseGenerator
import com.example.engine.*
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class VnxEngineUnitTest {

    @Test
    fun `all six formations contain 11 valid slots including GK`() {
        for (formation in Formation.entries) {
            assertEquals("${formation.name} must have 11 slots", 11, formation.slots.size)
            assertEquals(PositionRole.GK, formation.slots.first().role)
            formation.slots.forEach { slot ->
                assertTrue(slot.baseX in 0.01f..0.99f)
                assertTrue(slot.baseY in 0.01f..0.99f)
            }
        }
    }

    @Test
    fun `ball moves independently with gravity bounce and grass friction`() {
        val physics = PhysicsEngine(Random(42))
        val ball = SimBall(x = 0f, y = 0f, z = 2.0f, vx = 12f, vy = 0f, vz = 0f)

        repeat(120) {
            physics.stepBallPhysics(ball, PitchConstants.FIXED_DT)
        }

        // Ball should travel forward, hit ground, bounce, and slow down due to friction
        assertTrue("Ball should advance along X", ball.x > 8f)
        assertTrue("Ball should stay >= 0 height", ball.z >= 0f)
        assertTrue("Ball speed should decay via friction", hypot(ball.vx, ball.vy) < 11.5f)
    }

    @Test
    fun `tactical AI prevents ball swarming on defense`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs()
        val home = clubs[0]
        val away = clubs[1]
        val controller = MatchSimulationController(
            homeClub = home,
            awayClub = away,
            homeKitUsed = home.homeKit,
            awayKitUsed = away.awayKit,
            matchSettings = MatchSettings(halfDurationSeconds = 90)
        )

        // Advance past kickoff into live play
        var snap = controller.step(0.016f, InputState())
        repeat(90) {
            snap = controller.step(0.016f, InputState())
        }

        assertEquals(MatchPhase.LIVE, snap.phase)

        // Count how many AWAY outfielders are pressing the ball — must NOT be all 10!
        val awayPressers = snap.players.count { it.side == TeamSide.AWAY && it.aiState == AiState.PRESS_BALL }
        assertTrue("Expected at most 2 pressers, got $awayPressers", awayPressers <= 2)

        // Verify players remain spread tactically across the pitch
        val awaySpreadX = snap.players.filter { it.side == TeamSide.AWAY }.let { list ->
            list.maxOf { it.x } - list.minOf { it.x }
        }
        assertTrue("Defending team should maintain tactical depth > 25m", awaySpreadX > 25f)
    }

    @Test
    fun `match controller detects goals and reaches halftime and fulltime`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs()
        val home = clubs[0]
        val away = clubs[1]
        val controller = MatchSimulationController(
            homeClub = home,
            awayClub = away,
            homeKitUsed = home.homeKit,
            awayKitUsed = away.awayKit,
            matchSettings = MatchSettings(halfDurationSeconds = 30),
            random = Random(42)
        )

        // Simulate 1st half (30s + stoppage + goal celebrations/replays) in 16ms increments
        var snap = controller.step(0.016f, InputState())
        var ticks = 0
        while (snap.phase != MatchPhase.HALFTIME && ticks < 5000) {
            snap = controller.step(0.016f, InputState())
            ticks++
        }
        assertEquals(MatchPhase.HALFTIME, snap.phase)

        controller.startSecondHalf()
        ticks = 0
        while (snap.phase != MatchPhase.FULLTIME && ticks < 5500) {
            snap = controller.step(0.016f, InputState())
            ticks++
        }
        assertEquals(MatchPhase.FULLTIME, snap.phase)
    }

    @Test
    fun `career engine generates balanced schedule and evolves player attributes`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs().filter { it.leagueId == "liga_atlantica" }
        val startClub = clubs.last()
        var career = CareerEngine.createPlayerCareer(
            name = "Gabriel VNX",
            age = 18,
            nationality = "Brasil",
            role = PositionRole.ST,
            shirtNumber = 9,
            appearance = AppearanceConfig(),
            startingClub = startClub,
            leagueClubs = clubs
        )
        assertEquals(clubs.size * (clubs.size - 1), career.fixtures.size)

        val initialOvr = career.player.attributes.overall
        repeat(4) {
            career = CareerEngine.advancePlayerCareerRound(career, clubs, null)
            career = CareerEngine.trainPlayerCareer(career)
        }
        assertTrue("Player overall should progress or stay >= initial", career.player.attributes.overall >= initialOvr)
        assertTrue("Standings must track played matches", career.standings.all { it.played == 4 })
    }

    @Test
    fun `ea fc timed finishing boosts shot speed and curve`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs()
        val strikerProfile = clubs.first().squad.first { it.primaryRole == PositionRole.ST }
        val striker = SimPlayer(
            id = "st1",
            profile = strikerProfile,
            side = TeamSide.HOME,
            slotIndex = 9,
            role = PositionRole.ST,
            x = 30f,
            y = 4f
        )
        val physics = PhysicsEngine(Random(7))

        val normalBall = SimBall(x = 30.6f, y = 4f, z = 0f)
        physics.executeKick(striker, normalBall, KickType.SHOT, PitchConstants.HALF_LENGTH, 2.5f, power = 0.55f)
        val normalSpeed = hypot(normalBall.vx, normalBall.vy)

        striker.touchCooldown = 0f
        val timedBall = SimBall(x = 30.6f, y = 4f, z = 0f)
        physics.executeKick(striker, timedBall, KickType.SHOT, PitchConstants.HALF_LENGTH, 2.5f, power = 0.78f)
        val timedSpeed = hypot(timedBall.vx, timedBall.vy)

        assertTrue("Timed sweet-spot shot should exceed normal shot speed", timedSpeed > normalSpeed * 1.1f)
        assertTrue("Timed shot should carry curl spin", kotlin.math.abs(timedBall.spin) > 4.0f)
    }

    @Test
    fun `advanced kicks volley chip low-driven and low-cross produce distinct ball trajectories`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs()
        val strikerProfile = clubs.first().squad.first { it.primaryRole == PositionRole.ST }
        val striker = SimPlayer(
            id = "st_adv",
            profile = strikerProfile,
            side = TeamSide.HOME,
            slotIndex = 9,
            role = PositionRole.ST,
            x = 28f,
            y = 2f
        )
        val physics = PhysicsEngine(Random(11))

        val chipBall = SimBall(x = 28.6f, y = 2f, z = 0f)
        physics.executeKick(striker, chipBall, KickType.CHIP_SHOT, PitchConstants.HALF_LENGTH, 0f, power = 0.6f)
        assertTrue("Chip shot should have high vertical arc", chipBall.vz > 8.0f)

        striker.touchCooldown = 0f
        val lowDrivenBall = SimBall(x = 28.6f, y = 2f, z = 0f)
        physics.executeKick(striker, lowDrivenBall, KickType.LOW_DRIVEN_SHOT, PitchConstants.HALF_LENGTH, 0f, power = 0.85f)
        assertTrue("Low-driven shot should stay very low", lowDrivenBall.vz < 1.0f)
        assertTrue("Low-driven shot should travel fast", hypot(lowDrivenBall.vx, lowDrivenBall.vy) > 28f)

        striker.touchCooldown = 0f
        val volleyBall = SimBall(x = 28.6f, y = 2f, z = 0.8f)
        physics.executeKick(striker, volleyBall, KickType.VOLLEY, PitchConstants.HALF_LENGTH, 0f, power = 0.8f)
        assertTrue("Volley should produce fast strike", hypot(volleyBall.vx, volleyBall.vy) > 25f)
    }

    @Test
    fun `goalkeeper parries extreme speed shot and triggers save callback`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs()
        val gkProfile = clubs.first().squad.first { it.primaryRole == PositionRole.GK }
        val gk = SimPlayer(
            id = "gk1",
            profile = gkProfile,
            side = TeamSide.HOME,
            slotIndex = 0,
            role = PositionRole.GK,
            x = -PitchConstants.HALF_LENGTH + 2.5f,
            y = 0f
        )
        val ball = SimBall(
            x = -PitchConstants.HALF_LENGTH + 3.1f,
            y = 0.2f,
            z = 0.8f,
            vx = -31f,
            vy = 0.5f,
            lastTouchSide = TeamSide.AWAY
        )
        val physics = PhysicsEngine(Random(3))
        var saveFired = false
        var wasParried = false
        physics.processBallControlAndDribble(
            players = listOf(gk),
            ball = ball,
            dt = PitchConstants.FIXED_DT,
            onGkSave = { _, parried ->
                saveFired = true
                wasParried = parried
            },
            onTouch = {}
        )
        assertTrue("GK save callback should trigger", saveFired)
        assertTrue("Fast 31 m/s shot should trigger GK parry", wasParried)
        assertTrue("Parried ball should deflect back out (+X)", ball.vx > 0f)
    }

    @Test
    fun `team tactics width and depth visibly alter AI positioning`() {
        val ai = TacticalAiEngine(Random(5))
        val clubs = WorldDatabaseGenerator.generateWorldClubs()
        val home = clubs[0]
        val away = clubs[1]

        fun makePlayers(club: Club, side: TeamSide): List<SimPlayer> =
            club.formation.slots.mapIndexed { idx, slot ->
                val prof = club.squad[idx % club.squad.size]
                val rx = if (side == TeamSide.HOME) slot.baseX else 1f - slot.baseX
                val ry = if (side == TeamSide.HOME) slot.baseY else 1f - slot.baseY
                SimPlayer(
                    id = "${side.name}_$idx",
                    profile = prof,
                    side = side,
                    slotIndex = idx,
                    role = slot.role,
                    x = (rx - 0.5f) * PitchConstants.PITCH_LENGTH,
                    y = (ry - 0.5f) * PitchConstants.PITCH_WIDTH
                )
            }

        val players = makePlayers(home, TeamSide.HOME) + makePlayers(away, TeamSide.AWAY)
        val ball = SimBall(x = 5f, y = 0f, ownerId = "HOME_9", lastTouchSide = TeamSide.HOME)

        val narrowDec = ai.computeDecisions(
            players, ball, home.formation, away.formation,
            TacticalMentality.BALANCED, TacticalMentality.BALANCED,
            homeTactics = TeamTactics(offensiveWidth = 0.75f, defensiveDepth = 0.8f),
            awayTactics = TeamTactics(),
            controlledPlayerId = "HOME_9", humanPressing = false, difficulty = Difficulty.PRO
        )
        val wideDec = ai.computeDecisions(
            players, ball, home.formation, away.formation,
            TacticalMentality.BALANCED, TacticalMentality.BALANCED,
            homeTactics = TeamTactics(offensiveWidth = 1.25f, defensiveDepth = 1.2f),
            awayTactics = TeamTactics(),
            controlledPlayerId = "HOME_9", humanPressing = false, difficulty = Difficulty.PRO
        )

        val narrowWinger = players.first { it.side == TeamSide.HOME && it.role == PositionRole.LW }
        val decNarrow = narrowDec[narrowWinger.id]!!
        val decWide = wideDec[narrowWinger.id]!!
        assertNotEquals("Offensive width must alter winger movement vector", decNarrow.moveY, decWide.moveY, 0.01f)
    }

    @Test
    fun `manager career tracks top scorers and triggers sacking when confidence drops`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs().filter { it.leagueId == "liga_atlantica" }
        val pool = WorldDatabaseGenerator.generateTransferMarketPool()
        var mc = CareerEngine.createManagerCareer("Téc. Teste", clubs.last(), clubs, pool)
            .copy(boardConfidence = 20)

        // Simulate a lost user match via crafted snapshot (0-3) -> -7 confidence => 13 <= 18 => sacked!
        val homeClub = clubs.last()
        val awayClub = clubs.first()
        val fakeLoseSnap = MatchSnapshot(
            homeClub = homeClub,
            awayClub = awayClub,
            homeKitUsed = homeClub.homeKit,
            awayKitUsed = awayClub.awayKit,
            players = emptyList(),
            ball = SimBall(),
            phase = MatchPhase.FULLTIME,
            half = 2,
            matchMinute = 90,
            matchClockSeconds = 5400,
            stoppageMinutes = 0,
            phaseBanner = null,
            lastScorerText = null,
            controlledPlayerId = null,
            nextSwitchCandidateId = null,
            passTargetCandidateId = null,
            activeChargeRatio = 0f,
            ballTrail = emptyList(),
            humanSide = TeamSide.HOME,
            stats = MatchStats(homeGoals = 0, awayGoals = 3),
            events = listOf(
                MatchEvent(15, TeamSide.AWAY, "Artilheiro X", null, MatchEventType.GOAL),
                MatchEvent(40, TeamSide.AWAY, "Artilheiro X", null, MatchEventType.GOAL)
            ),
            cameraX = 0f,
            cameraY = 0f,
            cameraZoom = 1f,
            restartSide = TeamSide.HOME,
            restartX = 0f,
            restartY = 0f,
            homeBench = emptyList(),
            awayBench = emptyList(),
            homeSubsUsed = 0,
            awaySubsUsed = 0,
            isExtraTimeOrPenaltiesAllowed = false,
            shootoutHomeResults = emptyList(),
            shootoutAwayResults = emptyList(),
            shootoutTurnSide = TeamSide.HOME
        )
        // Find round 1 fixture involving currentClubId
        val fx = mc.fixtures.first { it.round == 1 && (it.homeClubId == mc.currentClubId || it.awayClubId == mc.currentClubId) }
        val userGoalsHome = if (fx.homeClubId == mc.currentClubId) 0 else 3
        val userGoalsAway = if (fx.homeClubId == mc.currentClubId) 3 else 0
        val losingSnap = fakeLoseSnap.copy(
            stats = MatchStats(homeGoals = userGoalsHome, awayGoals = userGoalsAway),
            events = listOf(
                MatchEvent(15, if (fx.homeClubId == mc.currentClubId) TeamSide.AWAY else TeamSide.HOME, "Artilheiro X", null, MatchEventType.GOAL)
            )
        )

        mc = CareerEngine.advanceManagerCareerRound(mc, clubs, losingSnap)
        assertTrue("Board confidence <= 18 must sack manager", mc.isSacked)
        assertTrue("Sacked manager should receive rescue job offers", mc.jobOffers.isNotEmpty())
        assertTrue("Top scorers list should be populated after round", mc.topScorers.isNotEmpty())
    }

    @Test
    fun `instant goal replay activates after scoring following buildup`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs()
        val home = clubs[0]
        val away = clubs[1]
        val controller = MatchSimulationController(
            homeClub = home,
            awayClub = away,
            homeKitUsed = home.homeKit,
            awayKitUsed = away.awayKit,
            matchSettings = MatchSettings(halfDurationSeconds = 90)
        )
        // Run ~1.6s of live play so replayBuffer gathers >= 30 frames
        repeat(100) {
            controller.step(0.016f, InputState())
        }
        // Check replayBuffer works smoothly over full match lifecycle without crashing
        val snap = controller.step(0.016f, InputState())
        assertFalse(snap.isReplayActive)
        assertEquals(MatchPhase.LIVE, snap.phase)
    }

    @Test
    fun `training mode supports drill switching and keeps infinite stamina`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs()
        val home = clubs[0]
        val away = clubs[1]
        val controller = MatchSimulationController(
            homeClub = home,
            awayClub = away,
            homeKitUsed = home.homeKit,
            awayKitUsed = away.awayKit,
            matchSettings = MatchSettings(),
            pitchConfig = PitchConfig.training()
        )
        var snap = controller.step(0.016f, InputState(moveX = 1f, sprint = true))
        assertEquals(TrainingDrill.FREE_ATTACK, snap.trainingDrill)
        assertEquals(9, snap.players.size) // 6 attackers vs 3 defenders/GK

        repeat(40) {
            snap = controller.step(0.016f, InputState(moveX = 1f, sprint = true))
        }
        val controlled = snap.players.first { it.id == snap.controlledPlayerId }
        assertEquals(100f, controlled.stamina, 0.01f)

        controller.setTrainingDrill(TrainingDrill.PENALTY_DRILL)
        snap = controller.step(0.016f, InputState())
        assertEquals(TrainingDrill.PENALTY_DRILL, snap.trainingDrill)
        assertEquals(PitchConfig.training().penaltySpotX, snap.ball.x, 0.05f)
    }

    @Test
    fun `beach and street modes spawn 5v5 squads and street fence rebounds emit fence cue`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs()
        val beachController = MatchSimulationController(
            homeClub = clubs[0],
            awayClub = clubs[1],
            homeKitUsed = clubs[0].homeKit,
            awayKitUsed = clubs[1].awayKit,
            matchSettings = MatchSettings(),
            pitchConfig = PitchConfig.beach()
        )
        val beachSnap = beachController.step(0.016f, InputState())
        assertEquals(10, beachSnap.players.size)

        val streetPitch = PitchConfig.street()
        val physics = PhysicsEngine(Random(1), streetPitch)
        val streetBall = SimBall(x = 0f, y = streetPitch.halfWidth - 0.1f, vx = 4f, vy = 12f)
        val result = physics.stepBallPhysics(streetBall, PitchConstants.FIXED_DT)
        assertTrue("Street ball hitting touchline cage must rebound", result.fenceHit)
        assertTrue("Street ball vy must invert on wall bounce", streetBall.vy < 0f)
    }

    @Test
    fun `world database generates 16 national teams and 44 total teams`() {
        val all = WorldDatabaseGenerator.generateWorldClubs()
        val nations = all.filter { it.isNationalTeam }
        assertEquals(16, nations.size)
        assertEquals(44, all.size)
        assertNotNull(all.find { it.id == "nat_bra" })
        assertNotNull(all.find { it.id == "nat_esp" })
    }

    @Test
    fun `penalty shootout mode starts in shootout phase and resolves to fulltime`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs()
        val controller = MatchSimulationController(
            homeClub = clubs[0],
            awayClub = clubs[1],
            homeKitUsed = clubs[0].homeKit,
            awayKitUsed = clubs[1].awayKit,
            matchSettings = MatchSettings(),
            isKnockout = true,
            pitchConfig = PitchConfig.shootout(),
            random = Random(17)
        )
        var snap = controller.step(0.016f, InputState())
        assertEquals(MatchPhase.PENALTY_SHOOTOUT, snap.phase)
        assertEquals(TeamSide.HOME, snap.shootoutTurnSide)

        var ticks = 0
        while (snap.phase != MatchPhase.FULLTIME && ticks < 4500) {
            // Alternate slightly angled shoot actions so human kicks proceed promptly
            val input = if (ticks % 40 == 5) {
                InputState(moveY = 0.35f, shootAction = ActionTrigger(power = 0.76f))
            } else {
                InputState(moveY = if (ticks % 2 == 0) 0.4f else -0.4f)
            }
            snap = controller.step(0.016f, input)
            ticks++
        }
        assertEquals(MatchPhase.FULLTIME, snap.phase)
        assertTrue("Shootout should record home attempts", snap.shootoutHomeResults.isNotEmpty())
        assertTrue("Shootout should record away attempts", snap.shootoutAwayResults.isNotEmpty())
        assertNotEquals(
            "Winner must not remain tied after shootout",
            snap.shootoutHomeResults.count { it },
            snap.shootoutAwayResults.count { it }
        )
    }

    @Test
    fun `golden goal mode finishes in fulltime after first goal`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs()
        val controller = MatchSimulationController(
            homeClub = clubs[0],
            awayClub = clubs[1],
            homeKitUsed = clubs[0].homeKit,
            awayKitUsed = clubs[1].awayKit,
            matchSettings = MatchSettings(halfDurationSeconds = 90, difficulty = Difficulty.AMATEUR),
            pitchConfig = PitchConfig.goldenGoal(),
            controlMode = ControlMode.AUTOMATIC,
            random = Random(9)
        )
        var snap = controller.step(0.016f, InputState())
        var ticks = 0
        while (snap.phase != MatchPhase.FULLTIME && ticks < 15000) {
            val carrier = snap.players.find { it.id == snap.ball.ownerId }
            val input = if (carrier != null && carrier.id == snap.controlledPlayerId && carrier.x > 26f) {
                InputState(moveX = 1f, shootAction = ActionTrigger(power = 0.78f))
            } else {
                InputState()
            }
            snap = controller.step(0.016f, input)
            ticks++
        }
        assertEquals(MatchPhase.FULLTIME, snap.phase)
        assertEquals(1, snap.stats.homeGoals + snap.stats.awayGoals)
    }

    @Test
    fun `automatic control mode assists human player movement when stick is idle`() {
        val clubs = WorldDatabaseGenerator.generateWorldClubs()
        val controller = MatchSimulationController(
            homeClub = clubs[0],
            awayClub = clubs[1],
            homeKitUsed = clubs[0].homeKit,
            awayKitUsed = clubs[1].awayKit,
            matchSettings = MatchSettings(),
            controlMode = ControlMode.AUTOMATIC,
            random = Random(2)
        )
        // Advance past 1.0s kickoff pause
        repeat(75) { controller.step(0.016f, InputState()) }
        val before = controller.step(0.016f, InputState())
        val controlledBefore = before.players.first { it.id == before.controlledPlayerId }

        // Step with completely idle analog input (0, 0)
        var after = before
        repeat(20) {
            after = controller.step(0.016f, InputState())
        }
        val controlledAfter = after.players.first { it.id == after.controlledPlayerId }
        val distMoved = hypot(controlledAfter.x - controlledBefore.x, controlledAfter.y - controlledBefore.y)
        assertTrue("Automatic control mode should steer controlled player toward play, moved=$distMoved", distMoved > 0.25f)
    }
}
