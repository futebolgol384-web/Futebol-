package com.example.engine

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
