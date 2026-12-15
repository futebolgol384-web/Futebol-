package com.example.engine

import com.example.model.Club
import com.example.model.KitDesign
import com.example.model.PlayerProfile

enum class MatchPhase {
    PRE_MATCH,
    KICKOFF,
    LIVE,
    GOAL_CELEBRATION,
    THROW_IN,
    CORNER_KICK,
    GOAL_KICK,
    FREE_KICK,
    PENALTY_KICK,
    HALFTIME,
    FULLTIME,
    PENALTY_SHOOTOUT
}

enum class MatchEventType { GOAL, YELLOW_CARD, RED_CARD, SUBSTITUTION, SAVE }

enum class SoundCue {
    KICK, BOUNCE, POLE, FENCE, STOP, CLICK, WHISTLE, WHISTLE_END, CROWD_GOAL, CROWD_EXCITE
}

data class MatchEvent(
    val minute: Int,
    val side: TeamSide,
    val playerName: String,
    val assistName: String? = null,
    val type: MatchEventType
)

data class MatchStats(
    val homeGoals: Int = 0,
    val awayGoals: Int = 0,
    val homeShots: Int = 0,
    val awayShots: Int = 0,
    val homeShotsOnTarget: Int = 0,
    val awayShotsOnTarget: Int = 0,
    val homePossessionTicks: Int = 1,
    val awayPossessionTicks: Int = 1,
    val homePasses: Int = 0,
    val homePassesCompleted: Int = 0,
    val awayPasses: Int = 0,
    val awayPassesCompleted: Int = 0,
    val homeTackles: Int = 0,
    val awayTackles: Int = 0,
    val homeFouls: Int = 0,
    val awayFouls: Int = 0,
    val homeCorners: Int = 0,
    val awayCorners: Int = 0,
    val homeOffsides: Int = 0,
    val awayOffsides: Int = 0,
    val homeYellows: Int = 0,
    val awayYellows: Int = 0,
    val homeReds: Int = 0,
    val awayReds: Int = 0,
    val homeSaves: Int = 0,
    val awaySaves: Int = 0
) {
    val homePossessionPct: Int
        get() {
            val total = (homePossessionTicks + awayPossessionTicks).coerceAtLeast(1)
            return ((homePossessionTicks * 100f) / total).toInt().coerceIn(5, 95)
        }
    val awayPossessionPct: Int get() = 100 - homePossessionPct
}

data class MatchSnapshot(
    val homeClub: Club,
    val awayClub: Club,
    val homeKitUsed: KitDesign,
    val awayKitUsed: KitDesign,
    val players: List<SimPlayer>,
    val ball: SimBall,
    val phase: MatchPhase,
    val half: Int, // 1 or 2 (or 3 for ET/Shootout)
    val matchMinute: Int,
    val matchClockSeconds: Int,
    val stoppageMinutes: Int,
    val phaseBanner: String?,
    val lastScorerText: String?,
    val controlledPlayerId: String?,
    val nextSwitchCandidateId: String?,
    val passTargetCandidateId: String?,
    val activeChargeRatio: Float,
    val ballTrail: List<Pair<Float, Float>>,
    val isReplayActive: Boolean = false,
    val humanSide: TeamSide,
    val stats: MatchStats,
    val events: List<MatchEvent>,
    val cameraX: Float,
    val cameraY: Float,
    val cameraZoom: Float,
    val restartSide: TeamSide,
    val restartX: Float,
    val restartY: Float,
    val homeBench: List<PlayerProfile>,
    val awayBench: List<PlayerProfile>,
    val homeSubsUsed: Int,
    val awaySubsUsed: Int,
    val isExtraTimeOrPenaltiesAllowed: Boolean,
    val shootoutHomeResults: List<Boolean>,
    val shootoutAwayResults: List<Boolean>,
    val shootoutTurnSide: TeamSide,
    val playerCareerLockId: String? = null,
    val pitchConfig: PitchConfig = PitchConfig(),
    val trainingDrill: TrainingDrill = TrainingDrill.FREE_ATTACK,
    val soundCues: List<SoundCue> = emptyList()
)
