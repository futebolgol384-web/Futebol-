package com.example.engine

import com.example.model.PitchSurface

enum class MatchMode(val label: String) {
    STANDARD("Partida Oficial"),
    FRIENDLY("Amistoso"),
    GOLDEN_GOAL("Gol de Ouro"),
    SHOOTOUT("Disputa de Pênaltis"),
    TRAINING("Treinamento"),
    BEACH("Beach Soccer"),
    STREET("Street Soccer")
}

enum class TrainingDrill(val label: String) {
    FREE_ATTACK("Ataque Livre (vs Goleiro)"),
    FREE_KICK_DRILL("Cobrança de Falta"),
    PENALTY_DRILL("Treino de Pênaltis")
}

data class PitchConfig(
    val mode: MatchMode = MatchMode.STANDARD,
    val surface: PitchSurface = PitchSurface.FIELD_4,
    val halfLength: Float = PitchConstants.HALF_LENGTH,
    val halfWidth: Float = PitchConstants.HALF_WIDTH,
    val halfGoalWidth: Float = PitchConstants.HALF_GOAL_WIDTH,
    val goalHeight: Float = PitchConstants.GOAL_HEIGHT,
    val goalDepth: Float = PitchConstants.GOAL_DEPTH,
    val penaltyAreaLength: Float = PitchConstants.PENALTY_AREA_LENGTH,
    val halfPenaltyAreaWidth: Float = PitchConstants.HALF_PENALTY_AREA_WIDTH,
    val goalAreaLength: Float = PitchConstants.GOAL_AREA_LENGTH,
    val halfGoalAreaWidth: Float = PitchConstants.HALF_GOAL_AREA_WIDTH,
    val penaltySpotDist: Float = 11.0f,
    val teamSize: Int = 11,
    val surfaceFriction: Float = PitchConstants.GRASS_FRICTION_PER_SEC,
    val bounceRestitution: Float = PitchConstants.BOUNCE_RESTITUTION,
    val hasPerimeterWalls: Boolean = false
) {
    val pitchLength: Float get() = halfLength * 2f
    val pitchWidth: Float get() = halfWidth * 2f
    val goalWidth: Float get() = halfGoalWidth * 2f
    val penaltySpotX: Float get() = halfLength - penaltySpotDist

    companion object {
        fun standard(surface: PitchSurface = PitchSurface.FIELD_4, mode: MatchMode = MatchMode.STANDARD) =
            PitchConfig(mode = mode, surface = surface)

        fun goldenGoal(surface: PitchSurface = PitchSurface.FIELD_4) =
            PitchConfig(mode = MatchMode.GOLDEN_GOAL, surface = surface)

        fun shootout(surface: PitchSurface = PitchSurface.FIELD_4) =
            PitchConfig(mode = MatchMode.SHOOTOUT, surface = surface)

        fun training(surface: PitchSurface = PitchSurface.FIELD_4) =
            PitchConfig(mode = MatchMode.TRAINING, surface = surface, teamSize = 6)

        fun beach() = PitchConfig(
            mode = MatchMode.BEACH,
            surface = PitchSurface.BEACH,
            halfLength = 32f,
            halfWidth = 24f,
            halfGoalWidth = 3.2f,
            goalHeight = 2.2f,
            goalDepth = 2.0f,
            penaltyAreaLength = 9.0f,
            halfPenaltyAreaWidth = 13.0f,
            goalAreaLength = 4.0f,
            halfGoalAreaWidth = 7.0f,
            penaltySpotDist = 8.0f,
            teamSize = 5,
            surfaceFriction = 2.65f,
            bounceRestitution = 0.42f,
            hasPerimeterWalls = false
        )

        fun street() = PitchConfig(
            mode = MatchMode.STREET,
            surface = PitchSurface.STREET,
            halfLength = 32f,
            halfWidth = 24f,
            halfGoalWidth = 2.8f,
            goalHeight = 2.0f,
            goalDepth = 1.8f,
            penaltyAreaLength = 8.5f,
            halfPenaltyAreaWidth = 11.5f,
            goalAreaLength = 3.5f,
            halfGoalAreaWidth = 6.0f,
            penaltySpotDist = 7.5f,
            teamSize = 5,
            surfaceFriction = 1.25f,
            bounceRestitution = 0.68f,
            hasPerimeterWalls = true
        )
    }
}

object PitchConstants {
    // Standard FIFA pitch dimensions in meters (center = 0,0)
    const val PITCH_LENGTH = 105f
    const val PITCH_WIDTH = 68f
    const val HALF_LENGTH = PITCH_LENGTH / 2f // 52.5f
    const val HALF_WIDTH = PITCH_WIDTH / 2f   // 34.0f

    const val GOAL_WIDTH = 7.6f
    const val HALF_GOAL_WIDTH = GOAL_WIDTH / 2f // 3.8f
    const val GOAL_DEPTH = 2.6f
    const val GOAL_HEIGHT = 2.6f
    const val POST_RADIUS = 0.14f

    const val PENALTY_AREA_LENGTH = 16.5f
    const val PENALTY_AREA_WIDTH = 40.32f
    const val HALF_PENALTY_AREA_WIDTH = PENALTY_AREA_WIDTH / 2f

    const val GOAL_AREA_LENGTH = 5.5f
    const val GOAL_AREA_WIDTH = 18.32f
    const val HALF_GOAL_AREA_WIDTH = GOAL_AREA_WIDTH / 2f

    const val CENTER_CIRCLE_RADIUS = 9.15f
    const val PENALTY_SPOT_X = HALF_LENGTH - 11.0f // 41.5f
    const val CORNER_ARC_RADIUS = 1.2f

    // Simulation entity radii (meters)
    const val PLAYER_RADIUS = 0.55f
    const val BALL_PHYSICS_RADIUS = 0.25f
    const val BALL_CONTROL_RADIUS = 1.05f

    // Physics tuning
    const val FIXED_DT = 1f / 60f
    const val GRAVITY = 19.6f
    const val GRASS_FRICTION_PER_SEC = 1.75f
    const val AIR_DRAG_PER_SEC = 0.22f
    const val BOUNCE_RESTITUTION = 0.56f
}
