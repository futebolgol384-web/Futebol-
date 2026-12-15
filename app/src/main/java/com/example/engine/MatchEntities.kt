package com.example.engine

import com.example.model.PlayerProfile
import com.example.model.PositionRole

enum class TeamSide { HOME, AWAY }

enum class AnimationState {
    IDLE, RUN, SPRINT, KICK, PASS, SLIDE_TACKLE, CELEBRATE, GK_DIVE, STUMBLE, THROW_IN
}

enum class AiState {
    HOLD_FORMATION,
    SUPPORT_ATTACK,
    MAKE_RUN,
    PRESS_BALL,
    MARK_OPPONENT,
    COVER_SPACE,
    INTERCEPT,
    GK_POSITION,
    GK_SWEEP,
    RECOVER
}

data class SimPlayer(
    val id: String,
    val profile: PlayerProfile,
    val side: TeamSide,
    val slotIndex: Int,
    val role: PositionRole,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var facingAngle: Float = if (side == TeamSide.HOME) 0f else Math.PI.toFloat(),
    var stamina: Float = 100f,
    var animState: AnimationState = AnimationState.IDLE,
    var animTimer: Float = 0f,
    var runCyclePhase: Float = 0f,
    var tackleCooldown: Float = 0f,
    var stunTimer: Float = 0f,
    var touchCooldown: Float = 0f,
    var yellowCards: Int = 0,
    var isSentOff: Boolean = false,
    var aiState: AiState = AiState.HOLD_FORMATION,
    var aiTargetX: Float = x,
    var aiTargetY: Float = y,
    var dribbleTouchPhase: Float = 0f,
    var giveAndGoTimer: Float = 0f,
    var skillBurstTimer: Float = 0f,
    var isShielding: Boolean = false
)

data class SimBall(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var spin: Float = 0f, // lateral Magnus spin
    var rollAngle: Float = 0f,
    var ownerId: String? = null,
    var lastTouchPlayerId: String? = null,
    var lastTouchSide: TeamSide? = null,
    var passInFlightFromSide: TeamSide? = null,
    var passOriginX: Float = 0f,
    var netRippleTimer: Float = 0f,
    var netRippleSide: TeamSide? = null
)

data class InputState(
    val moveX: Float = 0f,       // -1..1
    val moveY: Float = 0f,       // -1..1
    val sprint: Boolean = false,
    val press: Boolean = false,
    val skillDribble: Boolean = false,
    val activeChargeRatio: Float = 0f,
    // Action charges (0f = idle, >0f = holding button, triggered on release)
    val passAction: ActionTrigger? = null,
    val shootAction: ActionTrigger? = null,
    val throughAction: ActionTrigger? = null,
    val crossAction: ActionTrigger? = null,
    val switchRequested: Boolean = false,
    val standTackleRequested: Boolean = false,
    val slideTackleRequested: Boolean = false
)

data class ActionTrigger(
    val power: Float, // 0.15f .. 1.0f
    val finesse: Boolean = false,
    val chip: Boolean = false,
    val lowDriven: Boolean = false
)
