package com.example.model

import androidx.compose.ui.graphics.Color
import com.squareup.moshi.JsonClass

enum class PositionRole(val label: String, val line: LineGroup) {
    GK("GOL", LineGroup.GOALKEEPER),
    LB("LE", LineGroup.DEFENSE),
    CB("ZAG", LineGroup.DEFENSE),
    RB("LD", LineGroup.DEFENSE),
    CDM("VOL", LineGroup.MIDFIELD),
    CM("MC", LineGroup.MIDFIELD),
    CAM("MEI", LineGroup.MIDFIELD),
    LW("PE", LineGroup.ATTACK),
    RW("PD", LineGroup.ATTACK),
    ST("ATA", LineGroup.ATTACK)
}

enum class LineGroup { GOALKEEPER, DEFENSE, MIDFIELD, ATTACK }

data class FormationSlot(
    val role: PositionRole,
    val baseX: Float, // 0.0 (own goal line) to 1.0 (opponent goal line)
    val baseY: Float  // 0.0 (top touchline) to 1.0 (bottom touchline)
)

enum class Formation(val displayName: String, val slots: List<FormationSlot>) {
    F433(
        "4-3-3",
        listOf(
            FormationSlot(PositionRole.GK, 0.045f, 0.50f),
            FormationSlot(PositionRole.LB, 0.23f, 0.16f),
            FormationSlot(PositionRole.CB, 0.19f, 0.38f),
            FormationSlot(PositionRole.CB, 0.19f, 0.62f),
            FormationSlot(PositionRole.RB, 0.23f, 0.84f),
            FormationSlot(PositionRole.CDM, 0.39f, 0.50f),
            FormationSlot(PositionRole.CM, 0.49f, 0.30f),
            FormationSlot(PositionRole.CM, 0.49f, 0.70f),
            FormationSlot(PositionRole.LW, 0.72f, 0.18f),
            FormationSlot(PositionRole.ST, 0.77f, 0.50f),
            FormationSlot(PositionRole.RW, 0.72f, 0.82f)
        )
    ),
    F442(
        "4-4-2",
        listOf(
            FormationSlot(PositionRole.GK, 0.045f, 0.50f),
            FormationSlot(PositionRole.LB, 0.23f, 0.16f),
            FormationSlot(PositionRole.CB, 0.19f, 0.38f),
            FormationSlot(PositionRole.CB, 0.19f, 0.62f),
            FormationSlot(PositionRole.RB, 0.23f, 0.84f),
            FormationSlot(PositionRole.LW, 0.48f, 0.16f),
            FormationSlot(PositionRole.CM, 0.45f, 0.39f),
            FormationSlot(PositionRole.CM, 0.45f, 0.61f),
            FormationSlot(PositionRole.RW, 0.48f, 0.84f),
            FormationSlot(PositionRole.ST, 0.75f, 0.38f),
            FormationSlot(PositionRole.ST, 0.75f, 0.62f)
        )
    ),
    F4231(
        "4-2-3-1",
        listOf(
            FormationSlot(PositionRole.GK, 0.045f, 0.50f),
            FormationSlot(PositionRole.LB, 0.23f, 0.16f),
            FormationSlot(PositionRole.CB, 0.19f, 0.38f),
            FormationSlot(PositionRole.CB, 0.19f, 0.62f),
            FormationSlot(PositionRole.RB, 0.23f, 0.84f),
            FormationSlot(PositionRole.CDM, 0.37f, 0.37f),
            FormationSlot(PositionRole.CDM, 0.37f, 0.63f),
            FormationSlot(PositionRole.LW, 0.59f, 0.19f),
            FormationSlot(PositionRole.CAM, 0.58f, 0.50f),
            FormationSlot(PositionRole.RW, 0.59f, 0.81f),
            FormationSlot(PositionRole.ST, 0.78f, 0.50f)
        )
    ),
    F352(
        "3-5-2",
        listOf(
            FormationSlot(PositionRole.GK, 0.045f, 0.50f),
            FormationSlot(PositionRole.CB, 0.19f, 0.27f),
            FormationSlot(PositionRole.CB, 0.18f, 0.50f),
            FormationSlot(PositionRole.CB, 0.19f, 0.73f),
            FormationSlot(PositionRole.CDM, 0.36f, 0.50f),
            FormationSlot(PositionRole.LB, 0.45f, 0.13f),
            FormationSlot(PositionRole.CM, 0.50f, 0.36f),
            FormationSlot(PositionRole.CM, 0.50f, 0.64f),
            FormationSlot(PositionRole.RB, 0.45f, 0.87f),
            FormationSlot(PositionRole.ST, 0.75f, 0.38f),
            FormationSlot(PositionRole.ST, 0.75f, 0.62f)
        )
    ),
    F343(
        "3-4-3",
        listOf(
            FormationSlot(PositionRole.GK, 0.045f, 0.50f),
            FormationSlot(PositionRole.CB, 0.19f, 0.27f),
            FormationSlot(PositionRole.CB, 0.18f, 0.50f),
            FormationSlot(PositionRole.CB, 0.19f, 0.73f),
            FormationSlot(PositionRole.LB, 0.44f, 0.15f),
            FormationSlot(PositionRole.CM, 0.43f, 0.39f),
            FormationSlot(PositionRole.CM, 0.43f, 0.61f),
            FormationSlot(PositionRole.RB, 0.44f, 0.85f),
            FormationSlot(PositionRole.LW, 0.72f, 0.19f),
            FormationSlot(PositionRole.ST, 0.77f, 0.50f),
            FormationSlot(PositionRole.RW, 0.72f, 0.81f)
        )
    ),
    F532(
        "5-3-2",
        listOf(
            FormationSlot(PositionRole.GK, 0.045f, 0.50f),
            FormationSlot(PositionRole.LB, 0.25f, 0.13f),
            FormationSlot(PositionRole.CB, 0.18f, 0.32f),
            FormationSlot(PositionRole.CB, 0.17f, 0.50f),
            FormationSlot(PositionRole.CB, 0.18f, 0.68f),
            FormationSlot(PositionRole.RB, 0.25f, 0.87f),
            FormationSlot(PositionRole.CDM, 0.40f, 0.50f),
            FormationSlot(PositionRole.CM, 0.49f, 0.32f),
            FormationSlot(PositionRole.CM, 0.49f, 0.68f),
            FormationSlot(PositionRole.ST, 0.74f, 0.38f),
            FormationSlot(PositionRole.ST, 0.74f, 0.62f)
        )
    )
}

enum class TacticalMentality(val label: String, val lineOffset: Float, val pressIntensity: Float) {
    ULTRA_DEFENSIVE("Retranca", -0.09f, 0.68f),
    DEFENSIVE("Defensivo", -0.045f, 0.82f),
    BALANCED("Equilibrado", 0f, 1.0f),
    ATTACKING("Ofensivo", 0.055f, 1.15f),
    ALL_OUT_ATTACK("Pressão Total", 0.10f, 1.32f)
}

enum class TacticalPressStyle(val label: String, val pressDistBonus: Float) {
    DROP_BACK("Recuado", -0.06f),
    BALANCED("Equilibrado", 0f),
    PRESS_AFTER_LOSS("Pressão Pós-Perda", 0.05f),
    HIGH_PRESS("Pressão Alta", 0.10f)
}

enum class TacticalBuildUp(val label: String) {
    POSSESSION("Posse de Bola"),
    BALANCED("Equilibrada"),
    FAST_COUNTER("Contra-Ataque Rápido"),
    LONG_BALL("Ligação Direta")
}

enum class IndividualInstruction(val label: String) {
    DEFAULT("Padrão"),
    STAY_BACK("Ficar na Defesa"),
    GET_IN_BEHIND("Infiltrar nas Costas"),
    FREE_ROAM("Movimentação Livre")
}

@JsonClass(generateAdapter = true)
data class TeamTactics(
    val pressStyle: TacticalPressStyle = TacticalPressStyle.BALANCED,
    val buildUp: TacticalBuildUp = TacticalBuildUp.BALANCED,
    val offensiveWidth: Float = 1.0f, // 0.75..1.25
    val defensiveDepth: Float = 1.0f, // 0.75..1.25
    val slotInstructions: Map<Int, IndividualInstruction> = emptyMap()
)

enum class Difficulty(val label: String, val reactionScale: Float, val accuracyScale: Float, val pressScale: Float) {
    AMATEUR("Amador", 0.72f, 0.74f, 0.70f),
    SEMI_PRO("Semipro", 0.85f, 0.84f, 0.85f),
    PRO("Profissional", 0.98f, 0.94f, 1.0f),
    WORLD_CLASS("Internacional", 1.10f, 1.04f, 1.12f),
    LEGENDARY("Lendário", 1.22f, 1.12f, 1.25f)
}

@JsonClass(generateAdapter = true)
data class PlayerAttributes(
    val overall: Int,
    val pace: Int,
    val acceleration: Int,
    val passing: Int,
    val shooting: Int,
    val dribbling: Int,
    val ballControl: Int,
    val defending: Int,
    val physical: Int,
    val stamina: Int,
    val positioning: Int,
    val potential: Int
) {
    companion object {
        fun computeOverall(
            role: PositionRole,
            pace: Int,
            acceleration: Int,
            passing: Int,
            shooting: Int,
            dribbling: Int,
            ballControl: Int,
            defending: Int,
            physical: Int,
            stamina: Int,
            positioning: Int
        ): Int {
            val score = when (role) {
                PositionRole.GK -> defending * 0.35f + positioning * 0.30f + physical * 0.15f + passing * 0.10f + acceleration * 0.10f
                PositionRole.CB -> defending * 0.36f + physical * 0.22f + positioning * 0.20f + passing * 0.10f + pace * 0.12f
                PositionRole.LB, PositionRole.RB -> defending * 0.24f + pace * 0.20f + stamina * 0.16f + passing * 0.16f + positioning * 0.14f + dribbling * 0.10f
                PositionRole.CDM -> defending * 0.26f + passing * 0.22f + positioning * 0.20f + physical * 0.16f + stamina * 0.16f
                PositionRole.CM -> passing * 0.26f + ballControl * 0.20f + positioning * 0.16f + stamina * 0.14f + dribbling * 0.12f + defending * 0.12f
                PositionRole.CAM -> passing * 0.24f + dribbling * 0.22f + ballControl * 0.22f + shooting * 0.16f + positioning * 0.16f
                PositionRole.LW, PositionRole.RW -> pace * 0.22f + dribbling * 0.22f + ballControl * 0.18f + passing * 0.14f + shooting * 0.14f + acceleration * 0.10f
                PositionRole.ST -> shooting * 0.30f + positioning * 0.22f + pace * 0.14f + ballControl * 0.14f + physical * 0.10f + dribbling * 0.10f
            }
            return score.toInt().coerceIn(40, 99)
        }
    }
}

@JsonClass(generateAdapter = true)
data class AppearanceConfig(
    val skinColorArgb: Long = 0xFFF1C27D,
    val hairColorArgb: Long = 0xFF1E1B18,
    val bootColorArgb: Long = 0xFFB4F82D
)

@JsonClass(generateAdapter = true)
data class PlayerSeasonStats(
    val matches: Int = 0,
    val goals: Int = 0,
    val assists: Int = 0,
    val yellowCards: Int = 0,
    val redCards: Int = 0,
    val ratingSum: Float = 0f
) {
    val avgRating: Float get() = if (matches == 0) 6.5f else ratingSum / matches
}

@JsonClass(generateAdapter = true)
data class PlayerProfile(
    val id: String,
    val name: String,
    val age: Int,
    val nationality: String,
    val shirtNumber: Int,
    val primaryRole: PositionRole,
    val attributes: PlayerAttributes,
    val appearance: AppearanceConfig = AppearanceConfig(),
    val salaryWeekly: Int = 12_000,
    val contractYears: Int = 3,
    val marketValue: Int = 1_500_000,
    val seasonStats: PlayerSeasonStats = PlayerSeasonStats(),
    val dominantFoot: String = "Direito",
    val isOnLoan: Boolean = false
)

enum class KitPattern { SOLID, VERTICAL_STRIPES, HOOPS, SASH }

@JsonClass(generateAdapter = true)
data class KitDesign(
    val primaryArgb: Long,
    val secondaryArgb: Long,
    val shortsArgb: Long,
    val socksArgb: Long,
    val pattern: KitPattern = KitPattern.SOLID
) {
    val primaryColor: Color get() = Color(primaryArgb)
    val secondaryColor: Color get() = Color(secondaryArgb)
    val shortsColor: Color get() = Color(shortsArgb)
    val socksColor: Color get() = Color(socksArgb)
}

enum class CrestShape { SHIELD, CIRCLE, DIAMOND }
enum class CrestSymbol { STAR, LION, EAGLE, CROWN, BOLT, WAVE }

@JsonClass(generateAdapter = true)
data class CrestDesign(
    val shape: CrestShape,
    val primaryArgb: Long,
    val secondaryArgb: Long,
    val accentArgb: Long,
    val symbol: CrestSymbol
)

enum class PitchSurface(val label: String, val assetPrefix: String, val isCompact: Boolean) {
    FIELD_1("Estádio Listras", "Field1", false),
    FIELD_2("Arena Diagonal", "Field2", false),
    FIELD_3("Arena Gramado Sul", "Field3", false),
    FIELD_4("Estádio Clássico 2014", "Field4", false),
    FIELD_5("Arena Circular", "Field5", false),
    BEACH("Beach Soccer", "FieldBeach", true),
    STREET("Street Soccer", "FieldStreet", true)
}

@JsonClass(generateAdapter = true)
data class Stadium(
    val id: String,
    val name: String,
    val city: String,
    val capacity: Int,
    val turfTintLightArgb: Long = 0xFF289F4E,
    val turfTintDarkArgb: Long = 0xFF218B43,
    val floodlightStyle: String = "Night Arena",
    val surface: PitchSurface = PitchSurface.FIELD_4
)

@JsonClass(generateAdapter = true)
data class Club(
    val id: String,
    val name: String,
    val shortName: String,
    val leagueId: String,
    val country: String,
    val isNationalTeam: Boolean = false,
    val crest: CrestDesign,
    val homeKit: KitDesign,
    val awayKit: KitDesign,
    val formation: Formation,
    val mentality: TacticalMentality = TacticalMentality.BALANCED,
    val tactics: TeamTactics = TeamTactics(),
    val stadium: Stadium,
    val budget: Long,
    val reputation: Int, // 50..99
    val squad: List<PlayerProfile>
) {
    val overallRating: Int
        get() = if (squad.isEmpty()) 70 else squad.sortedByDescending { it.attributes.overall }.take(11).map { it.attributes.overall }.average().toInt()
    val weeklyWageBill: Long
        get() = squad.sumOf { it.salaryWeekly.toLong() }
}

enum class ControlMode(val label: String) {
    MANUAL("Manual"),
    AUTOMATIC("Automático (2014)")
}

@JsonClass(generateAdapter = true)
data class ControlSettings(
    val analogScale: Float = 1.0f,
    val buttonsScale: Float = 1.0f,
    val opacity: Float = 0.85f,
    val analogOffsetX: Float = 0f,
    val analogOffsetY: Float = 0f,
    val buttonsOffsetX: Float = 0f,
    val buttonsOffsetY: Float = 0f,
    val autoSwitchOnAirBalls: Boolean = true,
    val controlMode: ControlMode = ControlMode.MANUAL
)

@JsonClass(generateAdapter = true)
data class MatchSettings(
    val halfDurationSeconds: Int = 120,
    val difficulty: Difficulty = Difficulty.PRO,
    val cameraZoom: Float = 1.0f,
    val showMinimap: Boolean = true,
    val autoSwitchOnAirBalls: Boolean = true,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val sfxVolume: Float = 0.85f
)
