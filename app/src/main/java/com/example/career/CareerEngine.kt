package com.example.career

import com.example.engine.MatchSnapshot
import com.example.engine.TeamSide
import com.example.model.*
import com.squareup.moshi.JsonClass
import kotlin.math.roundToInt
import kotlin.random.Random

@JsonClass(generateAdapter = true)
data class LeagueFixture(
    val id: String,
    val round: Int,
    val homeClubId: String,
    val awayClubId: String,
    val played: Boolean = false,
    val homeGoals: Int = 0,
    val awayGoals: Int = 0
)

@JsonClass(generateAdapter = true)
data class StandingRow(
    val clubId: String,
    val clubName: String,
    val shortName: String,
    val played: Int = 0,
    val won: Int = 0,
    val drawn: Int = 0,
    val lost: Int = 0,
    val gf: Int = 0,
    val ga: Int = 0
) {
    val gd: Int get() = gf - ga
    val points: Int get() = won * 3 + drawn
}

@JsonClass(generateAdapter = true)
data class TransferOffer(
    val id: String,
    val fromClubId: String,
    val fromClubName: String,
    val offeredSalaryWeekly: Int,
    val contractYears: Int,
    val transferFee: Long
)

@JsonClass(generateAdapter = true)
data class TopScorerEntry(
    val playerName: String,
    val clubShort: String,
    val goals: Int,
    val assists: Int
)

enum class TrainingFocus(val label: String) {
    FINISHING("Finalização"),
    PASSING("Passe & Visão"),
    PACE_DRIBBLE("Velocidade & Drible"),
    DEFENDING_PHYS("Defesa & Físico")
}

@JsonClass(generateAdapter = true)
data class PlayerCareerState(
    val player: PlayerProfile,
    val currentClubId: String,
    val seasonNumber: Int = 1,
    val currentRound: Int = 1,
    val leagueId: String,
    val bankBalance: Long = 50_000L,
    val xpPoints: Int = 0,
    val xpToNextLevel: Int = 100,
    val trainingFocus: TrainingFocus = TrainingFocus.FINISHING,
    val trophiesWon: Int = 0,
    val mvpPoints: Int = 0,
    val fixtures: List<LeagueFixture>,
    val standings: List<StandingRow>,
    val topScorers: List<TopScorerEntry> = emptyList(),
    val pendingOffers: List<TransferOffer> = emptyList(),
    val lastNews: String = "Bem-vindo ao seu novo clube! Mostre valor em campo."
)

@JsonClass(generateAdapter = true)
data class YouthProspect(
    val profile: PlayerProfile,
    val promotionCost: Long
)

@JsonClass(generateAdapter = true)
data class ManagerCareerState(
    val managerName: String,
    val currentClubId: String,
    val leagueId: String,
    val seasonNumber: Int = 1,
    val currentRound: Int = 1,
    val boardObjective: String,
    val boardConfidence: Int = 75,
    val trophiesWon: Int = 0,
    val fixtures: List<LeagueFixture>,
    val standings: List<StandingRow>,
    val topScorers: List<TopScorerEntry> = emptyList(),
    val marketPlayers: List<PlayerProfile>,
    val youthAcademy: List<YouthProspect>,
    val jobOffers: List<TransferOffer> = emptyList(),
    val isSacked: Boolean = false,
    val lastNews: String = "Diretoria espera futebol ofensivo e boa campanha."
)

object CareerEngine {

    fun generateRoundRobinFixtures(clubs: List<Club>, doubleRound: Boolean = true): List<LeagueFixture> {
        if (clubs.size < 2) return emptyList()
        val ids = clubs.map { it.id }.toMutableList()
        if (ids.size % 2 != 0) ids.add("BYE")
        val n = ids.size
        val rounds = n - 1
        val totalRounds = if (doubleRound) rounds * 2 else rounds
        val fixtures = mutableListOf<LeagueFixture>()

        // Round-robin (single or double home & away)
        val rotating = ids.drop(1).toMutableList()
        for (r in 0 until totalRounds) {
            val secondHalf = r >= rounds
            val roundNum = r + 1
            val currentList = listOf(ids.first()) + rotating
            for (i in 0 until n / 2) {
                val a = currentList[i]
                val b = currentList[n - 1 - i]
                if (a != "BYE" && b != "BYE") {
                    val home = if ((i == 0 && r % 2 == 1) || secondHalf) b else a
                    val away = if (home == a) b else a
                    fixtures.add(LeagueFixture("fx_${roundNum}_$i", roundNum, home, away))
                }
            }
            val last = rotating.removeAt(rotating.lastIndex)
            rotating.add(0, last)
        }
        return fixtures
    }

    fun initialStandings(clubs: List<Club>): List<StandingRow> =
        clubs.map { StandingRow(it.id, it.name, it.shortName) }

    /**
     * Simulates an AI-vs-AI fixture using team overall rating, mentality, and home advantage
     * (never blind uniform random).
     */
    fun simulateAiMatch(home: Club, away: Club, rng: Random = Random.Default): Pair<Int, Int> {
        val homeStrength = home.overallRating + 2.5f + (home.mentality.lineOffset * 15f)
        val awayStrength = away.overallRating.toFloat() + (away.mentality.lineOffset * 15f)
        val diff = (homeStrength - awayStrength).coerceIn(-20f, 20f)

        val homeExpected = (1.35f + diff * 0.055f).coerceIn(0.35f, 3.6f)
        val awayExpected = (1.15f - diff * 0.055f).coerceIn(0.30f, 3.3f)

        return poissonGoals(homeExpected, rng) to poissonGoals(awayExpected, rng)
    }

    private fun poissonGoals(lambda: Float, rng: Random): Int {
        val l = kotlin.math.exp(-lambda)
        var k = 0
        var p = 1.0
        do {
            k++
            p *= rng.nextDouble()
        } while (p > l && k < 7)
        return (k - 1).coerceIn(0, 6)
    }

    fun applyResultToStandings(
        standings: List<StandingRow>,
        homeId: String,
        awayId: String,
        homeGoals: Int,
        awayGoals: Int
    ): List<StandingRow> {
        return standings.map { row ->
            when (row.clubId) {
                homeId -> row.copy(
                    played = row.played + 1,
                    won = row.won + if (homeGoals > awayGoals) 1 else 0,
                    drawn = row.drawn + if (homeGoals == awayGoals) 1 else 0,
                    lost = row.lost + if (homeGoals < awayGoals) 1 else 0,
                    gf = row.gf + homeGoals,
                    ga = row.ga + awayGoals
                )
                awayId -> row.copy(
                    played = row.played + 1,
                    won = row.won + if (awayGoals > homeGoals) 1 else 0,
                    drawn = row.drawn + if (homeGoals == awayGoals) 1 else 0,
                    lost = row.lost + if (awayGoals > homeGoals) 1 else 0,
                    gf = row.gf + awayGoals,
                    ga = row.ga + homeGoals
                )
                else -> row
            }
        }.sortedWith(compareByDescending<StandingRow> { it.points }.thenByDescending { it.gd }.thenByDescending { it.gf })
    }

    fun createPlayerCareer(
        name: String,
        age: Int,
        nationality: String,
        role: PositionRole,
        shirtNumber: Int,
        appearance: AppearanceConfig,
        startingClub: Club,
        leagueClubs: List<Club>
    ): PlayerCareerState {
        val rng = Random.Default
        val rawPlayer = com.example.data.WorldDatabaseGenerator.createPlayer(
            id = "career_hero",
            role = role,
            targetOvr = 66,
            age = age,
            country = nationality,
            shirtNumber = shirtNumber,
            rng = rng,
            customName = name
        ).copy(appearance = appearance, salaryWeekly = 4_500, contractYears = 2)

        return PlayerCareerState(
            player = rawPlayer,
            currentClubId = startingClub.id,
            leagueId = startingClub.leagueId,
            fixtures = generateRoundRobinFixtures(leagueClubs),
            standings = initialStandings(leagueClubs)
        )
    }

    fun createManagerCareer(
        managerName: String,
        club: Club,
        leagueClubs: List<Club>,
        marketPool: List<PlayerProfile>
    ): ManagerCareerState {
        val objective = when {
            club.reputation >= 84 -> "Conquistar o Título Nacional"
            club.reputation >= 78 -> "Terminar no Top 3 da Liga"
            else -> "Garantir vaga na metade superior"
        }
        val youth = (1..4).map { idx ->
            val r = listOf(PositionRole.CB, PositionRole.CM, PositionRole.LW, PositionRole.ST)[idx - 1]
            val p = com.example.data.WorldDatabaseGenerator.createPlayer(
                id = "youth_${club.id}_$idx",
                role = r,
                targetOvr = 62 + idx * 2,
                age = 17 + (idx % 2),
                country = club.country,
                shirtNumber = 30 + idx
            ).let { it.copy(attributes = it.attributes.copy(potential = (it.attributes.overall + 16).coerceAtMost(93))) }
            YouthProspect(p, promotionCost = 350_000L * idx)
        }
        return ManagerCareerState(
            managerName = managerName,
            currentClubId = club.id,
            leagueId = club.leagueId,
            boardObjective = objective,
            fixtures = generateRoundRobinFixtures(leagueClubs),
            standings = initialStandings(leagueClubs),
            marketPlayers = marketPool,
            youthAcademy = youth
        )
    }

    fun trainPlayerCareer(state: PlayerCareerState): PlayerCareerState {
        val cost = 15_000L
        if (state.bankBalance < cost) return state.copy(lastNews = "Saldo insuficiente para treino extra ($15k).")
        return grantXpAndLevelUp(state.copy(bankBalance = state.bankBalance - cost), xpGain = 55, news = "Sessão de treino (${state.trainingFocus.label}) concluída! +55 XP.")
    }

    fun grantXpAndLevelUp(state: PlayerCareerState, xpGain: Int, news: String): PlayerCareerState {
        var xp = state.xpPoints + xpGain
        var nextReq = state.xpToNextLevel
        var attrs = state.player.attributes

        while (xp >= nextReq && attrs.overall < attrs.potential) {
            xp -= nextReq
            nextReq = (nextReq * 1.18f).roundToInt()
            attrs = when (state.trainingFocus) {
                TrainingFocus.FINISHING -> attrs.copy(
                    shooting = (attrs.shooting + 2).coerceAtMost(98),
                    positioning = (attrs.positioning + 1).coerceAtMost(98)
                )
                TrainingFocus.PASSING -> attrs.copy(
                    passing = (attrs.passing + 2).coerceAtMost(98),
                    ballControl = (attrs.ballControl + 1).coerceAtMost(98)
                )
                TrainingFocus.PACE_DRIBBLE -> attrs.copy(
                    pace = (attrs.pace + 1).coerceAtMost(98),
                    acceleration = (attrs.acceleration + 1).coerceAtMost(98),
                    dribbling = (attrs.dribbling + 2).coerceAtMost(98)
                )
                TrainingFocus.DEFENDING_PHYS -> attrs.copy(
                    defending = (attrs.defending + 2).coerceAtMost(98),
                    physical = (attrs.physical + 1).coerceAtMost(98),
                    stamina = (attrs.stamina + 1).coerceAtMost(98)
                )
            }
            val newOvr = PlayerAttributes.computeOverall(
                state.player.primaryRole,
                attrs.pace, attrs.acceleration, attrs.passing, attrs.shooting,
                attrs.dribbling, attrs.ballControl, attrs.defending, attrs.physical,
                attrs.stamina, attrs.positioning
            )
            attrs = attrs.copy(overall = newOvr)
        }

        val newValue = (attrs.overall * attrs.overall * 420)
        return state.copy(
            player = state.player.copy(attributes = attrs, marketValue = newValue),
            xpPoints = xp,
            xpToNextLevel = nextReq,
            lastNews = news
        )
    }

    fun advancePlayerCareerRound(
        state: PlayerCareerState,
        allClubs: List<Club>,
        playedSnapshot: MatchSnapshot?
    ): PlayerCareerState {
        val round = state.currentRound
        val roundFixtures = state.fixtures.filter { it.round == round && !it.played }
        if (roundFixtures.isEmpty()) return state

        var newStandings = state.standings
        val updatedFixtures = state.fixtures.toMutableList()
        var earnedGoals = 0
        var earnedAssists = 0
        var wonMatch = false

        var newTopScorers = state.topScorers

        for (fx in roundFixtures) {
            val home = allClubs.find { it.id == fx.homeClubId } ?: continue
            val away = allClubs.find { it.id == fx.awayClubId } ?: continue
            val isUserMatch = fx.homeClubId == state.currentClubId || fx.awayClubId == state.currentClubId

            val (hg, ag) = if (isUserMatch && playedSnapshot != null) {
                playedSnapshot.stats.homeGoals to playedSnapshot.stats.awayGoals
            } else {
                simulateAiMatch(home, away)
            }

            if (isUserMatch && playedSnapshot != null) {
                earnedGoals = playedSnapshot.events.count { it.type == com.example.engine.MatchEventType.GOAL && it.playerName == state.player.name }
                earnedAssists = playedSnapshot.events.count { it.type == com.example.engine.MatchEventType.GOAL && it.assistName == state.player.name }
                wonMatch = (fx.homeClubId == state.currentClubId && hg > ag) || (fx.awayClubId == state.currentClubId && ag > hg)
                newTopScorers = mergeSnapshotGoalsIntoTopScorers(newTopScorers, home, away, playedSnapshot)
            } else {
                if (isUserMatch) {
                    wonMatch = (fx.homeClubId == state.currentClubId && hg > ag) || (fx.awayClubId == state.currentClubId && ag > hg)
                    if (hg + ag > 0 && state.player.primaryRole.line != LineGroup.GOALKEEPER) {
                        val userTeamGoals = if (fx.homeClubId == state.currentClubId) hg else ag
                        if (userTeamGoals > 0 && Random.nextFloat() < 0.48f) earnedGoals = 1
                        if (userTeamGoals > 1 && Random.nextFloat() < 0.40f) earnedAssists = 1
                    }
                }
                newTopScorers = mergeSimulatedGoalsIntoTopScorers(newTopScorers, home, hg)
                newTopScorers = mergeSimulatedGoalsIntoTopScorers(newTopScorers, away, ag)
            }

            newStandings = applyResultToStandings(newStandings, fx.homeClubId, fx.awayClubId, hg, ag)
            val idx = updatedFixtures.indexOfFirst { it.id == fx.id }
            if (idx != -1) {
                updatedFixtures[idx] = fx.copy(played = true, homeGoals = hg, awayGoals = ag)
            }
        }

        val oldStats = state.player.seasonStats
        val matchRating = (6.4f + earnedGoals * 1.1f + earnedAssists * 0.7f + (if (wonMatch) 0.5f else 0f)).coerceIn(5.5f, 10f)
        val updatedStats = oldStats.copy(
            matches = oldStats.matches + 1,
            goals = oldStats.goals + earnedGoals,
            assists = oldStats.assists + earnedAssists,
            ratingSum = oldStats.ratingSum + matchRating
        )

        val xpGain = 35 + earnedGoals * 45 + earnedAssists * 25 + (if (wonMatch) 25 else 5)
        val nextRound = state.currentRound + 1
        val maxRound = state.fixtures.maxOfOrNull { it.round } ?: 14

        // Generate transfer offer if overall grew or good form
        val offers = if (state.pendingOffers.isEmpty() && (state.currentRound % 3 == 0 || state.player.attributes.overall >= 70)) {
            val suitor = allClubs.filter { it.id != state.currentClubId && !it.isNationalTeam && it.reputation >= 74 }
                .shuffled().firstOrNull()
            if (suitor != null) {
                listOf(
                    TransferOffer(
                        id = "off_${suitor.id}_$round",
                        fromClubId = suitor.id,
                        fromClubName = suitor.name,
                        offeredSalaryWeekly = (state.player.salaryWeekly * 1.65f).roundToInt(),
                        contractYears = 3,
                        transferFee = state.player.marketValue.toLong()
                    )
                )
            } else emptyList()
        } else state.pendingOffers

        val endOfSeason = nextRound > maxRound
        val championId = newStandings.firstOrNull()?.clubId
        val wonTitle = endOfSeason && championId == state.currentClubId

        val progressed = state.copy(
            player = state.player.copy(seasonStats = updatedStats),
            bankBalance = state.bankBalance + state.player.salaryWeekly,
            currentRound = if (endOfSeason) 1 else nextRound,
            seasonNumber = if (endOfSeason) state.seasonNumber + 1 else state.seasonNumber,
            trophiesWon = state.trophiesWon + (if (wonTitle) 1 else 0),
            mvpPoints = state.mvpPoints + earnedGoals * 3 + earnedAssists * 2 + (if (wonMatch) 2 else 0),
            fixtures = if (endOfSeason) generateRoundRobinFixtures(allClubs.filter { it.leagueId == state.leagueId }) else updatedFixtures,
            standings = if (endOfSeason) initialStandings(allClubs.filter { it.leagueId == state.leagueId }) else newStandings,
            topScorers = if (endOfSeason) emptyList() else newTopScorers,
            pendingOffers = offers
        )

        val msg = when {
            wonTitle -> "CAMPEÃO DA LIGA! Você levantou a taça com ${state.player.seasonStats.goals} gols!"
            endOfSeason -> "Temporada encerrada! Nova temporada iniciada."
            else -> "Rodada $round concluída! Salário recebido (+$${state.player.salaryWeekly}) e +$xpGain XP."
        }
        return grantXpAndLevelUp(progressed, xpGain, msg)
    }

    fun advanceManagerCareerRound(
        state: ManagerCareerState,
        allClubs: List<Club>,
        playedSnapshot: MatchSnapshot?
    ): ManagerCareerState {
        if (state.isSacked) return state
        val round = state.currentRound
        val roundFixtures = state.fixtures.filter { it.round == round && !it.played }
        if (roundFixtures.isEmpty()) return state

        var newStandings = state.standings
        var newTopScorers = state.topScorers
        val updatedFixtures = state.fixtures.toMutableList()
        var userMatchResult: String? = null
        var deltaConfidence = 0

        for (fx in roundFixtures) {
            val home = allClubs.find { it.id == fx.homeClubId } ?: continue
            val away = allClubs.find { it.id == fx.awayClubId } ?: continue
            val isUserMatch = fx.homeClubId == state.currentClubId || fx.awayClubId == state.currentClubId

            val (hg, ag) = if (isUserMatch && playedSnapshot != null) {
                playedSnapshot.stats.homeGoals to playedSnapshot.stats.awayGoals
            } else {
                simulateAiMatch(home, away)
            }

            if (isUserMatch && playedSnapshot != null) {
                newTopScorers = mergeSnapshotGoalsIntoTopScorers(newTopScorers, home, away, playedSnapshot)
            } else {
                newTopScorers = mergeSimulatedGoalsIntoTopScorers(newTopScorers, home, hg)
                newTopScorers = mergeSimulatedGoalsIntoTopScorers(newTopScorers, away, ag)
            }

            if (isUserMatch) {
                val userGoals = if (fx.homeClubId == state.currentClubId) hg else ag
                val oppGoals = if (fx.homeClubId == state.currentClubId) ag else hg
                deltaConfidence = when {
                    userGoals > oppGoals -> 4
                    userGoals == oppGoals -> 0
                    else -> -7
                }
                userMatchResult = "${home.shortName} $hg x $ag ${away.shortName}"
            }

            newStandings = applyResultToStandings(newStandings, fx.homeClubId, fx.awayClubId, hg, ag)
            val idx = updatedFixtures.indexOfFirst { it.id == fx.id }
            if (idx != -1) {
                updatedFixtures[idx] = fx.copy(played = true, homeGoals = hg, awayGoals = ag)
            }
        }

        val nextRound = state.currentRound + 1
        val maxRound = state.fixtures.maxOfOrNull { it.round } ?: 14
        val endOfSeason = nextRound > maxRound
        val championId = newStandings.firstOrNull()?.clubId
        val wonTitle = endOfSeason && championId == state.currentClubId
        val newConfidence = (state.boardConfidence + deltaConfidence).coerceIn(10, 100)
        val sackedNow = newConfidence <= 18

        val offers = when {
            sackedNow -> allClubs
                .filter { it.id != state.currentClubId && !it.isNationalTeam && it.reputation <= 82 }
                .shuffled()
                .take(2)
                .map { rescueClub ->
                    TransferOffer(
                        id = "rescue_${rescueClub.id}_$round",
                        fromClubId = rescueClub.id,
                        fromClubName = rescueClub.name,
                        offeredSalaryWeekly = 18_000,
                        contractYears = 2,
                        transferFee = rescueClub.budget
                    )
                }
            state.currentRound % 4 == 0 -> {
                val targetClub = allClubs.filter { it.id != state.currentClubId && !it.isNationalTeam && it.reputation >= 80 }
                    .shuffled().firstOrNull()
                if (targetClub != null) {
                    listOf(
                        TransferOffer(
                            id = "job_${targetClub.id}_$round",
                            fromClubId = targetClub.id,
                            fromClubName = targetClub.name,
                            offeredSalaryWeekly = 35_000,
                            contractYears = 3,
                            transferFee = targetClub.budget
                        )
                    )
                } else state.jobOffers
            }
            else -> state.jobOffers
        }

        return state.copy(
            currentRound = if (endOfSeason) 1 else nextRound,
            seasonNumber = if (endOfSeason) state.seasonNumber + 1 else state.seasonNumber,
            boardConfidence = newConfidence,
            trophiesWon = state.trophiesWon + (if (wonTitle) 1 else 0),
            fixtures = if (endOfSeason) generateRoundRobinFixtures(allClubs.filter { it.leagueId == state.leagueId }) else updatedFixtures,
            standings = if (endOfSeason) initialStandings(allClubs.filter { it.leagueId == state.leagueId }) else newStandings,
            topScorers = if (endOfSeason) emptyList() else newTopScorers,
            jobOffers = offers,
            isSacked = sackedNow,
            lastNews = when {
                sackedNow -> "DEMITIDO! A diretoria encerrou seu ciclo após a queda de confiança ($newConfidence%). Aceite uma proposta ou reinicie."
                wonTitle -> "TÍTULO CONQUISTADO! Diretoria em festa!"
                userMatchResult != null -> "Placar da rodada $round: $userMatchResult."
                else -> "Rodada $round finalizada."
            }
        )
    }

    private fun mergeSnapshotGoalsIntoTopScorers(
        existing: List<TopScorerEntry>,
        home: Club,
        away: Club,
        snap: MatchSnapshot
    ): List<TopScorerEntry> {
        val map = existing.associateBy { "${it.playerName}_${it.clubShort}" }.toMutableMap()
        for (ev in snap.events) {
            if (ev.type != com.example.engine.MatchEventType.GOAL) continue
            val short = if (ev.side == TeamSide.HOME) home.shortName else away.shortName
            val key = "${ev.playerName}_$short"
            val prev = map[key] ?: TopScorerEntry(ev.playerName, short, 0, 0)
            map[key] = prev.copy(goals = prev.goals + 1)
            if (!ev.assistName.isNullOrBlank()) {
                val aKey = "${ev.assistName}_$short"
                val aPrev = map[aKey] ?: TopScorerEntry(ev.assistName, short, 0, 0)
                map[aKey] = aPrev.copy(assists = aPrev.assists + 1)
            }
        }
        return map.values.sortedWith(compareByDescending<TopScorerEntry> { it.goals }.thenByDescending { it.assists }).take(15)
    }

    private fun mergeSimulatedGoalsIntoTopScorers(
        existing: List<TopScorerEntry>,
        club: Club,
        goals: Int,
        rng: Random = Random.Default
    ): List<TopScorerEntry> {
        if (goals <= 0 || club.squad.isEmpty()) return existing
        val map = existing.associateBy { "${it.playerName}_${it.clubShort}" }.toMutableMap()
        val attackers = club.squad.filter { it.primaryRole.line != LineGroup.GOALKEEPER }
            .sortedByDescending { it.attributes.shooting + if (it.primaryRole.line == LineGroup.ATTACK) 15 else 0 }
            .take(5)
        if (attackers.isEmpty()) return existing
        repeat(goals) {
            val scorer = attackers[rng.nextInt(attackers.size)]
            val key = "${scorer.name}_${club.shortName}"
            val prev = map[key] ?: TopScorerEntry(scorer.name, club.shortName, 0, 0)
            map[key] = prev.copy(goals = prev.goals + 1)
            val assister = attackers.firstOrNull { it.id != scorer.id }
            if (assister != null && rng.nextFloat() < 0.65f) {
                val aKey = "${assister.name}_${club.shortName}"
                val aPrev = map[aKey] ?: TopScorerEntry(assister.name, club.shortName, 0, 0)
                map[aKey] = aPrev.copy(assists = aPrev.assists + 1)
            }
        }
        return map.values.sortedWith(compareByDescending<TopScorerEntry> { it.goals }.thenByDescending { it.assists }).take(15)
    }
}
