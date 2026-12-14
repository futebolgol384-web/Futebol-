package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.career.*
import com.example.data.WorldDatabaseGenerator
import com.example.engine.*
import com.example.model.*
import com.example.persistence.VnxAppDatabase
import com.example.persistence.VnxRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen {
    MAIN_MENU,
    QUICK_MATCH_SETUP,
    TOURNAMENTS,
    PLAYER_CAREER,
    MANAGER_CAREER,
    SETTINGS,
    IN_MATCH
}

enum class CupCompetitionType(val title: String, val subtitle: String) {
    CHAMPIONS_CROWN("Champions Crown", "Elite Europeia — Mata-Mata"),
    LIBERTADORES_VNX("Copa Libertadores VNX", "Glória Sul-Americana"),
    MUNDIAL_VNX("Mundial de Clubes VNX", "Campeões Continentais"),
    COPA_SELECOES("Copa das Seleções VNX", "Torneio Internacional")
}

data class CupBracketMatch(
    val id: String,
    val roundName: String,
    val homeClub: Club,
    val awayClub: Club,
    val played: Boolean = false,
    val homeGoals: Int = 0,
    val awayGoals: Int = 0,
    val winnerId: String? = null
)

data class ActiveCupTournament(
    val type: CupCompetitionType,
    val userClubId: String,
    val matches: List<CupBracketMatch>,
    val championClub: Club? = null
)

enum class ActiveMatchSource { QUICK, PLAYER_CAREER, MANAGER_CAREER, CUP_TOURNAMENT }

data class VnxUiState(
    val screen: AppScreen = AppScreen.MAIN_MENU,
    val clubs: List<Club> = WorldDatabaseGenerator.generateWorldClubs(),
    val playerCareer: PlayerCareerState? = null,
    val managerCareer: ManagerCareerState? = null,
    val activeCup: ActiveCupTournament? = null,
    val controlSettings: ControlSettings = ControlSettings(),
    val matchSettings: MatchSettings = MatchSettings(),
    val activeController: MatchSimulationController? = null,
    val activeMatchSource: ActiveMatchSource = ActiveMatchSource.QUICK,
    val activeCupMatchId: String? = null,
    val isLoaded: Boolean = false
)

class VnxViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = VnxRepository(VnxAppDatabase.getInstance(application).gameSaveDao())

    private val _uiState = MutableStateFlow(VnxUiState())
    val uiState: StateFlow<VnxUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = repository.loadOnce()
            if (saved != null) {
                val decodedClubs = repository.decodeClubs(saved.clubsJson) ?: WorldDatabaseGenerator.generateWorldClubs()
                val decodedPlayer = repository.decodePlayerCareer(saved.playerCareerJson)
                val decodedManager = repository.decodeManagerCareer(saved.managerCareerJson)
                val decodedCtrl = repository.decodeControlSettings(saved.controlSettingsJson) ?: ControlSettings()
                val decodedMatch = repository.decodeMatchSettings(saved.matchSettingsJson) ?: MatchSettings()
                _uiState.update {
                    it.copy(
                        clubs = decodedClubs,
                        playerCareer = decodedPlayer,
                        managerCareer = decodedManager,
                        controlSettings = decodedCtrl,
                        matchSettings = decodedMatch,
                        isLoaded = true
                    )
                }
            } else {
                _uiState.update { it.copy(isLoaded = true) }
            }
        }
    }

    fun navigateTo(screen: AppScreen) {
        _uiState.update { it.copy(screen = screen) }
    }

    fun updateControlSettings(settings: ControlSettings) {
        _uiState.update { it.copy(controlSettings = settings) }
        persist()
    }

    fun updateMatchSettings(settings: MatchSettings) {
        _uiState.update { it.copy(matchSettings = settings) }
        persist()
    }

    fun startQuickMatch(
        homeClub: Club,
        awayClub: Club,
        useAwayKitForHome: Boolean,
        useAwayKitForAway: Boolean,
        selectedStadium: Stadium,
        formation: Formation,
        mentality: TacticalMentality,
        tactics: TeamTactics = homeClub.tactics,
        isKnockout: Boolean
    ) {
        val updatedHome = homeClub.copy(
            formation = formation,
            mentality = mentality,
            tactics = tactics,
            stadium = selectedStadium
        )
        val homeKit = if (useAwayKitForHome) updatedHome.awayKit else updatedHome.homeKit
        val awayKit = if (useAwayKitForAway) awayClub.awayKit else awayClub.homeKit

        val controller = MatchSimulationController(
            homeClub = updatedHome,
            awayClub = awayClub,
            homeKitUsed = homeKit,
            awayKitUsed = awayKit,
            matchSettings = _uiState.value.matchSettings,
            humanSide = TeamSide.HOME,
            isKnockout = isKnockout
        )
        _uiState.update {
            it.copy(
                activeController = controller,
                activeMatchSource = ActiveMatchSource.QUICK,
                screen = AppScreen.IN_MATCH
            )
        }
    }

    // --- CUP TOURNAMENTS ---
    fun startCupTournament(type: CupCompetitionType, userClub: Club) {
        val all = _uiState.value.clubs
        val pool = when (type) {
            CupCompetitionType.CHAMPIONS_CROWN -> all.filter { it.leagueId in listOf("premier_albion", "liga_iberica", "calcio_doro") }
            CupCompetitionType.LIBERTADORES_VNX -> all.filter { it.leagueId == "liga_atlantica" }
            CupCompetitionType.MUNDIAL_VNX -> listOfNotNull(
                all.find { it.id == "br_gua" },
                all.find { it.id == "es_rma" },
                all.find { it.id == "en_mci" },
                all.find { it.id == "br_rpa" }
            )
            CupCompetitionType.COPA_SELECOES -> all.filter { it.isNationalTeam }
        }.toMutableList()

        if (pool.none { it.id == userClub.id }) {
            pool.add(0, userClub)
        }
        val participants = (listOf(userClub) + pool.filter { it.id != userClub.id }.shuffled()).take(4)
        val semis = listOf(
            CupBracketMatch("sf1", "Semifinal 1", participants[0], participants[1]),
            CupBracketMatch("sf2", "Semifinal 2", participants[2], participants[3])
        )
        _uiState.update {
            it.copy(activeCup = ActiveCupTournament(type, userClub.id, semis))
        }
    }

    fun playCupNextMatch() {
        val cup = _uiState.value.activeCup ?: return
        val next = cup.matches.firstOrNull { !it.played && (it.homeClub.id == cup.userClubId || it.awayClub.id == cup.userClubId) }
            ?: cup.matches.firstOrNull { !it.played }
            ?: return

        val humanSide = if (next.homeClub.id == cup.userClubId) TeamSide.HOME else TeamSide.AWAY
        val controller = MatchSimulationController(
            homeClub = next.homeClub,
            awayClub = next.awayClub,
            homeKitUsed = next.homeClub.homeKit,
            awayKitUsed = next.awayClub.homeKit,
            matchSettings = _uiState.value.matchSettings,
            humanSide = humanSide,
            isKnockout = true
        )
        _uiState.update {
            it.copy(
                activeController = controller,
                activeMatchSource = ActiveMatchSource.CUP_TOURNAMENT,
                activeCupMatchId = next.id,
                screen = AppScreen.IN_MATCH
            )
        }
    }

    // --- PLAYER CAREER ---
    fun createPlayerCareer(
        name: String,
        age: Int,
        nationality: String,
        role: PositionRole,
        shirtNumber: Int,
        appearance: AppearanceConfig,
        startingClub: Club
    ) {
        val leagueClubs = _uiState.value.clubs.filter { it.leagueId == startingClub.leagueId }
        val career = CareerEngine.createPlayerCareer(name, age, nationality, role, shirtNumber, appearance, startingClub, leagueClubs)
        val updatedClubs = _uiState.value.clubs.map { club ->
            if (club.id == startingClub.id) {
                club.copy(squad = listOf(career.player) + club.squad.dropLast(1))
            } else club
        }
        _uiState.update {
            it.copy(clubs = updatedClubs, playerCareer = career)
        }
        persist()
    }

    fun setPlayerTrainingFocus(focus: TrainingFocus) {
        _uiState.update { st ->
            st.copy(playerCareer = st.playerCareer?.copy(trainingFocus = focus))
        }
        persist()
    }

    fun trainPlayer() {
        _uiState.update { st ->
            val pc = st.playerCareer ?: return@update st
            st.copy(playerCareer = CareerEngine.trainPlayerCareer(pc))
        }
        persist()
    }

    fun playPlayerCareerMatch() {
        val pc = _uiState.value.playerCareer ?: return
        val fx = pc.fixtures.firstOrNull { it.round == pc.currentRound && !it.played && (it.homeClubId == pc.currentClubId || it.awayClubId == pc.currentClubId) }
        if (fx == null) {
            simulatePlayerCareerRound()
            return
        }
        val home = _uiState.value.clubs.find { it.id == fx.homeClubId } ?: return
        val away = _uiState.value.clubs.find { it.id == fx.awayClubId } ?: return
        val humanSide = if (home.id == pc.currentClubId) TeamSide.HOME else TeamSide.AWAY

        val controller = MatchSimulationController(
            homeClub = home,
            awayClub = away,
            homeKitUsed = home.homeKit,
            awayKitUsed = away.homeKit,
            matchSettings = _uiState.value.matchSettings,
            humanSide = humanSide,
            isKnockout = false,
            playerCareerLockId = pc.player.id
        )
        _uiState.update {
            it.copy(
                activeController = controller,
                activeMatchSource = ActiveMatchSource.PLAYER_CAREER,
                screen = AppScreen.IN_MATCH
            )
        }
    }

    fun simulatePlayerCareerRound() {
        _uiState.update { st ->
            val pc = st.playerCareer ?: return@update st
            st.copy(playerCareer = CareerEngine.advancePlayerCareerRound(pc, st.clubs, null))
        }
        persist()
    }

    fun acceptPlayerOffer(offer: TransferOffer) {
        _uiState.update { st ->
            val pc = st.playerCareer ?: return@update st
            val targetClub = st.clubs.find { it.id == offer.fromClubId } ?: return@update st
            val leagueClubs = st.clubs.filter { it.leagueId == targetClub.leagueId }
            val updatedPlayer = pc.player.copy(salaryWeekly = offer.offeredSalaryWeekly, contractYears = offer.contractYears)
            val newClubs = st.clubs.map { club ->
                when (club.id) {
                    pc.currentClubId -> club.copy(squad = club.squad.filterNot { it.id == pc.player.id })
                    targetClub.id -> club.copy(squad = listOf(updatedPlayer) + club.squad)
                    else -> club
                }
            }
            val newCareer = pc.copy(
                player = updatedPlayer,
                currentClubId = targetClub.id,
                leagueId = targetClub.leagueId,
                fixtures = CareerEngine.generateRoundRobinFixtures(leagueClubs),
                standings = CareerEngine.initialStandings(leagueClubs),
                currentRound = 1,
                pendingOffers = emptyList(),
                lastNews = "Transferência fechada! Agora você defende o ${targetClub.name}."
            )
            st.copy(clubs = newClubs, playerCareer = newCareer)
        }
        persist()
    }

    fun resetPlayerCareer() {
        _uiState.update { it.copy(playerCareer = null) }
        persist()
    }

    // --- MANAGER CAREER ---
    fun createManagerCareer(managerName: String, club: Club) {
        val leagueClubs = _uiState.value.clubs.filter { it.leagueId == club.leagueId }
        val pool = WorldDatabaseGenerator.generateTransferMarketPool()
        val career = CareerEngine.createManagerCareer(managerName, club, leagueClubs, pool)
        _uiState.update { it.copy(managerCareer = career) }
        persist()
    }

    fun updateManagerClubTactics(
        formation: Formation,
        mentality: TacticalMentality,
        tactics: TeamTactics? = null
    ) {
        val mc = _uiState.value.managerCareer ?: return
        _uiState.update { st ->
            st.copy(
                clubs = st.clubs.map { c ->
                    if (c.id == mc.currentClubId) {
                        c.copy(formation = formation, mentality = mentality, tactics = tactics ?: c.tactics)
                    } else c
                }
            )
        }
        persist()
    }

    fun buyPlayerInManagerCareer(player: PlayerProfile) {
        _uiState.update { st ->
            val mc = st.managerCareer ?: return@update st
            val club = st.clubs.find { it.id == mc.currentClubId } ?: return@update st
            if (club.budget < player.marketValue) {
                return@update st.copy(managerCareer = mc.copy(lastNews = "Orçamento insuficiente para contratar ${player.name}."))
            }
            val updatedClub = club.copy(
                budget = club.budget - player.marketValue,
                squad = listOf(player.copy(isOnLoan = false)) + club.squad
            )
            st.copy(
                clubs = st.clubs.map { if (it.id == club.id) updatedClub else it },
                managerCareer = mc.copy(
                    marketPlayers = mc.marketPlayers.filterNot { it.id == player.id },
                    lastNews = "Contratação oficial: ${player.name} (OVR ${player.attributes.overall}) chegou ao elenco!"
                )
            )
        }
        persist()
    }

    fun loanPlayerInManagerCareer(player: PlayerProfile) {
        _uiState.update { st ->
            val mc = st.managerCareer ?: return@update st
            val club = st.clubs.find { it.id == mc.currentClubId } ?: return@update st
            val loanFee = (player.marketValue * 0.20f).toLong().coerceAtLeast(100_000L)
            if (club.budget < loanFee) {
                return@update st.copy(managerCareer = mc.copy(lastNews = "Caixa insuficiente para empréstimo de ${player.name} ($${loanFee / 1000}k)."))
            }
            val loanedPlayer = player.copy(isOnLoan = true, contractYears = 1)
            val updatedClub = club.copy(
                budget = club.budget - loanFee,
                squad = listOf(loanedPlayer) + club.squad
            )
            st.copy(
                clubs = st.clubs.map { if (it.id == club.id) updatedClub else it },
                managerCareer = mc.copy(
                    marketPlayers = mc.marketPlayers.filterNot { it.id == player.id },
                    lastNews = "Empréstimo fechado: ${player.name} chega por 1 temporada ($${loanFee / 1000}k)."
                )
            )
        }
        persist()
    }

    fun negotiatePlayerContract(player: PlayerProfile, proposedWeeklySalary: Int) {
        _uiState.update { st ->
            val mc = st.managerCareer ?: return@update st
            val club = st.clubs.find { it.id == mc.currentClubId } ?: return@update st
            val minAcceptable = (player.salaryWeekly * 0.90f).toInt().coerceAtLeast(2_000)
            if (proposedWeeklySalary < minAcceptable) {
                return@update st.copy(
                    managerCareer = mc.copy(
                        lastNews = "${player.name} recusou a proposta salarial ($${proposedWeeklySalary}/sem). Pede ao menos $${minAcceptable}/sem."
                    )
                )
            }
            val renewed = player.copy(
                salaryWeekly = proposedWeeklySalary,
                contractYears = (player.contractYears + 2).coerceAtMost(5),
                isOnLoan = false
            )
            val updatedClub = club.copy(
                squad = club.squad.map { if (it.id == player.id) renewed else it }
            )
            st.copy(
                clubs = st.clubs.map { if (it.id == club.id) updatedClub else it },
                managerCareer = mc.copy(
                    lastNews = "Contrato renovado! ${player.name} assinou até +${renewed.contractYears} anos ($${proposedWeeklySalary}/sem)."
                )
            )
        }
        persist()
    }

    fun sellPlayerInManagerCareer(player: PlayerProfile) {
        _uiState.update { st ->
            val mc = st.managerCareer ?: return@update st
            val club = st.clubs.find { it.id == mc.currentClubId } ?: return@update st
            if (club.squad.size <= 12) {
                return@update st.copy(managerCareer = mc.copy(lastNews = "Elenco mínimo de 12 jogadores atingido."))
            }
            val updatedClub = club.copy(
                budget = club.budget + player.marketValue,
                squad = club.squad.filterNot { it.id == player.id }
            )
            st.copy(
                clubs = st.clubs.map { if (it.id == club.id) updatedClub else it },
                managerCareer = mc.copy(
                    marketPlayers = listOf(player) + mc.marketPlayers,
                    lastNews = "${player.name} vendido por $${player.marketValue / 1000}k!"
                )
            )
        }
        persist()
    }

    fun promoteYouthProspect(prospect: YouthProspect) {
        _uiState.update { st ->
            val mc = st.managerCareer ?: return@update st
            val club = st.clubs.find { it.id == mc.currentClubId } ?: return@update st
            if (club.budget < prospect.promotionCost) return@update st
            val updatedClub = club.copy(
                budget = club.budget - prospect.promotionCost,
                squad = club.squad + prospect.profile
            )
            st.copy(
                clubs = st.clubs.map { if (it.id == club.id) updatedClub else it },
                managerCareer = mc.copy(
                    youthAcademy = mc.youthAcademy.filterNot { it.profile.id == prospect.profile.id },
                    lastNews = "Joia da base ${prospect.profile.name} promovida ao time principal!"
                )
            )
        }
        persist()
    }

    fun playManagerCareerMatch() {
        val mc = _uiState.value.managerCareer ?: return
        val fx = mc.fixtures.firstOrNull { it.round == mc.currentRound && !it.played && (it.homeClubId == mc.currentClubId || it.awayClubId == mc.currentClubId) }
        if (fx == null) {
            simulateManagerCareerRound()
            return
        }
        val home = _uiState.value.clubs.find { it.id == fx.homeClubId } ?: return
        val away = _uiState.value.clubs.find { it.id == fx.awayClubId } ?: return
        val humanSide = if (home.id == mc.currentClubId) TeamSide.HOME else TeamSide.AWAY

        val controller = MatchSimulationController(
            homeClub = home,
            awayClub = away,
            homeKitUsed = home.homeKit,
            awayKitUsed = away.homeKit,
            matchSettings = _uiState.value.matchSettings,
            humanSide = humanSide,
            isKnockout = false
        )
        _uiState.update {
            it.copy(
                activeController = controller,
                activeMatchSource = ActiveMatchSource.MANAGER_CAREER,
                screen = AppScreen.IN_MATCH
            )
        }
    }

    fun simulateManagerCareerRound() {
        _uiState.update { st ->
            val mc = st.managerCareer ?: return@update st
            st.copy(managerCareer = CareerEngine.advanceManagerCareerRound(mc, st.clubs, null))
        }
        persist()
    }

    fun acceptManagerJobOffer(offer: TransferOffer) {
        _uiState.update { st ->
            val mc = st.managerCareer ?: return@update st
            val club = st.clubs.find { it.id == offer.fromClubId } ?: return@update st
            val leagueClubs = st.clubs.filter { it.leagueId == club.leagueId }
            val newCareer = CareerEngine.createManagerCareer(mc.managerName, club, leagueClubs, mc.marketPlayers)
                .copy(trophiesWon = mc.trophiesWon, lastNews = "Você assumiu o comando técnico do ${club.name}!")
            st.copy(managerCareer = newCareer)
        }
        persist()
    }

    fun resetManagerCareer() {
        _uiState.update { it.copy(managerCareer = null) }
        persist()
    }

    // --- MATCH COMPLETION ---
    fun onExitMatch(snapshot: MatchSnapshot) {
        val state = _uiState.value
        val finishedFull = snapshot.phase == MatchPhase.FULLTIME
        when (state.activeMatchSource) {
            ActiveMatchSource.QUICK -> {
                _uiState.update { it.copy(activeController = null, screen = AppScreen.MAIN_MENU) }
            }
            ActiveMatchSource.PLAYER_CAREER -> {
                val pc = state.playerCareer
                val updated = if (pc != null && finishedFull) {
                    CareerEngine.advancePlayerCareerRound(pc, state.clubs, snapshot)
                } else pc
                _uiState.update { it.copy(activeController = null, playerCareer = updated, screen = AppScreen.PLAYER_CAREER) }
                persist()
            }
            ActiveMatchSource.MANAGER_CAREER -> {
                val mc = state.managerCareer
                val updated = if (mc != null && finishedFull) {
                    CareerEngine.advanceManagerCareerRound(mc, state.clubs, snapshot)
                } else mc
                _uiState.update { it.copy(activeController = null, managerCareer = updated, screen = AppScreen.MANAGER_CAREER) }
                persist()
            }
            ActiveMatchSource.CUP_TOURNAMENT -> {
                val cup = state.activeCup
                val matchId = state.activeCupMatchId
                val updatedCup = if (cup != null && matchId != null && finishedFull) {
                    advanceCupAfterMatch(cup, matchId, snapshot)
                } else cup
                _uiState.update { it.copy(activeController = null, activeCup = updatedCup, activeCupMatchId = null, screen = AppScreen.TOURNAMENTS) }
            }
        }
    }

    private fun advanceCupAfterMatch(cup: ActiveCupTournament, playedId: String, snap: MatchSnapshot): ActiveCupTournament {
        val hg = snap.stats.homeGoals
        val ag = snap.stats.awayGoals
        val penHome = snap.shootoutHomeResults.count { it }
        val penAway = snap.shootoutAwayResults.count { it }

        val updatedMatches = cup.matches.map { m ->
            if (m.id == playedId) {
                val winner = when {
                    hg > ag -> m.homeClub.id
                    ag > hg -> m.awayClub.id
                    penHome > penAway -> m.homeClub.id
                    else -> m.awayClub.id
                }
                m.copy(played = true, homeGoals = hg, awayGoals = ag, winnerId = winner)
            } else if (!m.played) {
                val (sh, sa) = CareerEngine.simulateAiMatch(m.homeClub, m.awayClub)
                val w = if (sh >= sa) m.homeClub.id else m.awayClub.id
                m.copy(played = true, homeGoals = sh, awayGoals = sa, winnerId = w)
            } else m
        }.toMutableList()

        // If semifinals both done and no final yet -> create Final!
        val sf1 = updatedMatches.find { it.id == "sf1" }
        val sf2 = updatedMatches.find { it.id == "sf2" }
        val finalMatch = updatedMatches.find { it.id == "final" }
        if (sf1?.played == true && sf2?.played == true && finalMatch == null) {
            val w1 = listOf(sf1.homeClub, sf1.awayClub).first { it.id == sf1.winnerId }
            val w2 = listOf(sf2.homeClub, sf2.awayClub).first { it.id == sf2.winnerId }
            updatedMatches.add(CupBracketMatch("final", "Grande Final", w1, w2))
        }

        val finalDone = updatedMatches.find { it.id == "final" && it.played }
        val champ = finalDone?.let { fm -> listOf(fm.homeClub, fm.awayClub).firstOrNull { it.id == fm.winnerId } }
        return cup.copy(matches = updatedMatches, championClub = champ)
    }

    private fun persist() {
        val st = _uiState.value
        viewModelScope.launch {
            repository.saveAll(
                clubs = st.clubs,
                playerCareer = st.playerCareer,
                managerCareer = st.managerCareer,
                controlSettings = st.controlSettings,
                matchSettings = st.matchSettings
            )
        }
    }
}
