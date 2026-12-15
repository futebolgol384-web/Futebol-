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

enum class CupCompetitionType(val title: String, val subtitle: String, val teamCount: Int) {
    CHAMPIONS_CROWN("Champions Crown", "Elite Europeia • 8 Equipes", 8),
    LIBERTADORES_VNX("Copa Libertadores VNX", "Glória Sul-Americana • 8 Equipes", 8),
    TOP_16_KNOCKOUT("Top 16 Knockout", "Mata-Mata Mundial • 16 Equipes", 16),
    COPA_SELECOES("Copa das Seleções VNX", "Seleções Mundiais • 16 Equipes", 16),
    DJINNWORKS_CUP("Copa Clássica 2014", "Torneio Misto • 8 Equipes", 8),
    MUNDIAL_VNX("Mundial de Clubes VNX", "Campeões Continentais • 4 Equipes", 4)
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

data class ActiveLeagueSeason(
    val leagueId: String,
    val leagueName: String,
    val userClubId: String,
    val currentRound: Int = 1,
    val fixtures: List<LeagueFixture>,
    val standings: List<StandingRow>,
    val championClub: Club? = null
)

enum class ActiveMatchSource { QUICK, TRAINING, PLAYER_CAREER, MANAGER_CAREER, CUP_TOURNAMENT, LEAGUE_SEASON }

data class VnxUiState(
    val screen: AppScreen = AppScreen.MAIN_MENU,
    val clubs: List<Club> = WorldDatabaseGenerator.generateWorldClubs(),
    val playerCareer: PlayerCareerState? = null,
    val managerCareer: ManagerCareerState? = null,
    val activeCup: ActiveCupTournament? = null,
    val activeLeague: ActiveLeagueSeason? = null,
    val controlSettings: ControlSettings = ControlSettings(),
    val matchSettings: MatchSettings = MatchSettings(),
    val activeController: MatchSimulationController? = null,
    val activeMatchSource: ActiveMatchSource = ActiveMatchSource.QUICK,
    val activeCupMatchId: String? = null,
    val preselectedQuickMode: MatchMode = MatchMode.STANDARD,
    val goldTrophies: Int = 0,
    val silverTrophies: Int = 0,
    val bronzeTrophies: Int = 0,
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

    fun openQuickMatchSetup(initialMode: MatchMode = MatchMode.STANDARD) {
        _uiState.update { it.copy(preselectedQuickMode = initialMode, screen = AppScreen.QUICK_MATCH_SETUP) }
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
        isKnockout: Boolean,
        pitchConfig: PitchConfig = PitchConfig.standard(selectedStadium.surface)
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
            isKnockout = isKnockout,
            pitchConfig = pitchConfig,
            controlMode = _uiState.value.controlSettings.controlMode
        )
        _uiState.update {
            it.copy(
                activeController = controller,
                activeMatchSource = ActiveMatchSource.QUICK,
                screen = AppScreen.IN_MATCH
            )
        }
    }

    fun startTrainingMode(surface: PitchSurface = PitchSurface.FIELD_4) {
        val all = _uiState.value.clubs
        val home = all.firstOrNull { !it.isNationalTeam } ?: all.first()
        val away = all.getOrElse(1) { home }
        val controller = MatchSimulationController(
            homeClub = home,
            awayClub = away,
            homeKitUsed = home.homeKit,
            awayKitUsed = away.awayKit,
            matchSettings = _uiState.value.matchSettings,
            humanSide = TeamSide.HOME,
            isKnockout = false,
            pitchConfig = PitchConfig.training(surface),
            controlMode = _uiState.value.controlSettings.controlMode
        )
        _uiState.update {
            it.copy(
                activeController = controller,
                activeMatchSource = ActiveMatchSource.TRAINING,
                screen = AppScreen.IN_MATCH
            )
        }
    }

    fun startBeachQuickMatch() {
        val all = _uiState.value.clubs
        val home = all.find { it.id == "nat_bra" } ?: all.first()
        val away = all.find { it.id == "nat_esp" } ?: all.getOrElse(1) { home }
        startQuickMatch(
            homeClub = home,
            awayClub = away,
            useAwayKitForHome = false,
            useAwayKitForAway = false,
            selectedStadium = home.stadium.copy(name = "Arena Copacabana", surface = PitchSurface.BEACH),
            formation = home.formation,
            mentality = TacticalMentality.ATTACKING,
            tactics = home.tactics,
            isKnockout = false,
            pitchConfig = PitchConfig.beach()
        )
    }

    fun startStreetQuickMatch() {
        val all = _uiState.value.clubs
        val home = all.find { it.id == "br_gua" } ?: all.first()
        val away = all.find { it.id == "es_rma" } ?: all.getOrElse(1) { home }
        startQuickMatch(
            homeClub = home,
            awayClub = away,
            useAwayKitForHome = false,
            useAwayKitForAway = true,
            selectedStadium = home.stadium.copy(name = "Quadra Urban Street", surface = PitchSurface.STREET),
            formation = home.formation,
            mentality = TacticalMentality.ATTACKING,
            tactics = home.tactics,
            isKnockout = false,
            pitchConfig = PitchConfig.street()
        )
    }

    fun startShootoutQuickMatch() {
        val all = _uiState.value.clubs
        val home = all.find { it.id == "nat_bra" } ?: all.first()
        val away = all.find { it.id == "nat_arg" } ?: all.getOrElse(1) { home }
        startQuickMatch(
            homeClub = home,
            awayClub = away,
            useAwayKitForHome = false,
            useAwayKitForAway = false,
            selectedStadium = home.stadium,
            formation = home.formation,
            mentality = TacticalMentality.BALANCED,
            tactics = home.tactics,
            isKnockout = true,
            pitchConfig = PitchConfig.shootout(home.stadium.surface)
        )
    }

    fun startGoldenGoalQuickMatch() {
        val all = _uiState.value.clubs
        val home = all.find { it.id == "es_rma" } ?: all.first()
        val away = all.find { it.id == "en_mci" } ?: all.getOrElse(1) { home }
        startQuickMatch(
            homeClub = home,
            awayClub = away,
            useAwayKitForHome = false,
            useAwayKitForAway = false,
            selectedStadium = home.stadium,
            formation = home.formation,
            mentality = TacticalMentality.ATTACKING,
            tactics = home.tactics,
            isKnockout = false,
            pitchConfig = PitchConfig.goldenGoal(home.stadium.surface)
        )
    }

    // --- INDEPENDENT LEAGUE CHAMPIONSHIP (CAMPEONATOS) ---
    fun startLeagueSeason(leagueId: String, leagueName: String, userClub: Club, isLongSeason: Boolean = false) {
        val allClubs = _uiState.value.clubs
        val leagueClubs = if (leagueId == "liga_mundial") {
            val topPool = allClubs.filter { !it.isNationalTeam && it.id != userClub.id }
                .sortedByDescending { it.overallRating }
                .take(15)
            listOf(userClub) + topPool
        } else {
            allClubs.filter { it.leagueId == leagueId }
        }
        if (leagueClubs.size < 2) return
        val fixtures = CareerEngine.generateRoundRobinFixtures(leagueClubs, doubleRound = isLongSeason)
        val standings = CareerEngine.initialStandings(leagueClubs)
        _uiState.update {
            it.copy(
                activeLeague = ActiveLeagueSeason(
                    leagueId = leagueId,
                    leagueName = leagueName,
                    userClubId = userClub.id,
                    currentRound = 1,
                    fixtures = fixtures,
                    standings = standings
                )
            )
        }
    }

    fun playLeagueNextMatch() {
        val lg = _uiState.value.activeLeague ?: return
        val fx = lg.fixtures.firstOrNull {
            it.round == lg.currentRound && !it.played &&
                (it.homeClubId == lg.userClubId || it.awayClubId == lg.userClubId)
        } ?: return
        val home = _uiState.value.clubs.find { it.id == fx.homeClubId } ?: return
        val away = _uiState.value.clubs.find { it.id == fx.awayClubId } ?: return
        val humanSide = if (home.id == lg.userClubId) TeamSide.HOME else TeamSide.AWAY
        val controller = MatchSimulationController(
            homeClub = home,
            awayClub = away,
            homeKitUsed = home.homeKit,
            awayKitUsed = away.awayKit,
            matchSettings = _uiState.value.matchSettings,
            humanSide = humanSide,
            isKnockout = false,
            controlMode = _uiState.value.controlSettings.controlMode
        )
        _uiState.update {
            it.copy(
                activeController = controller,
                activeMatchSource = ActiveMatchSource.LEAGUE_SEASON,
                screen = AppScreen.IN_MATCH
            )
        }
    }

    fun simulateLeagueRound() {
        val lg = _uiState.value.activeLeague ?: return
        _uiState.update { st ->
            st.copy(activeLeague = advanceLeagueSeason(lg, st.clubs, null))
        }
    }

    private fun advanceLeagueSeason(
        lg: ActiveLeagueSeason,
        clubs: List<Club>,
        userSnapshot: MatchSnapshot?
    ): ActiveLeagueSeason {
        if (lg.championClub != null) return lg
        var standings = lg.standings
        val updatedFixtures = lg.fixtures.map { fx ->
            if (fx.round == lg.currentRound && !fx.played) {
                val isUserMatch = fx.homeClubId == lg.userClubId || fx.awayClubId == lg.userClubId
                val (hg, ag) = if (isUserMatch && userSnapshot != null) {
                    userSnapshot.stats.homeGoals to userSnapshot.stats.awayGoals
                } else {
                    val h = clubs.find { it.id == fx.homeClubId }
                    val a = clubs.find { it.id == fx.awayClubId }
                    if (h != null && a != null) CareerEngine.simulateAiMatch(h, a) else 1 to 1
                }
                standings = CareerEngine.applyResultToStandings(standings, fx.homeClubId, fx.awayClubId, hg, ag)
                fx.copy(played = true, homeGoals = hg, awayGoals = ag)
            } else fx
        }
        val maxRound = updatedFixtures.maxOfOrNull { it.round } ?: lg.currentRound
        val allDone = updatedFixtures.all { it.played }
        val nextRound = if (allDone) lg.currentRound else (lg.currentRound + 1).coerceAtMost(maxRound)
        val champ = if (allDone) clubs.find { it.id == standings.firstOrNull()?.clubId } else null
        return lg.copy(
            currentRound = nextRound,
            fixtures = updatedFixtures,
            standings = standings,
            championClub = champ
        )
    }

    // --- CUP TOURNAMENTS ---
    fun startCupTournament(type: CupCompetitionType, userClub: Club) {
        val all = _uiState.value.clubs
        val pool = when (type) {
            CupCompetitionType.CHAMPIONS_CROWN -> all.filter { it.leagueId in listOf("premier_albion", "liga_iberica", "calcio_doro") }
            CupCompetitionType.LIBERTADORES_VNX -> all.filter { it.leagueId == "liga_atlantica" }
            CupCompetitionType.TOP_16_KNOCKOUT -> all.filter { !it.isNationalTeam }
            CupCompetitionType.COPA_SELECOES -> all.filter { it.isNationalTeam }
            CupCompetitionType.DJINNWORKS_CUP -> all.filter { !it.isNationalTeam }
            CupCompetitionType.MUNDIAL_VNX -> listOfNotNull(
                all.find { it.id == "br_gua" },
                all.find { it.id == "es_rma" },
                all.find { it.id == "en_mci" },
                all.find { it.id == "br_rpa" }
            )
        }.toMutableList()

        if (pool.none { it.id == userClub.id }) {
            pool.add(0, userClub)
        }
        val targetCount = type.teamCount.coerceAtMost(pool.size)
        val participants = (listOf(userClub) + pool.filter { it.id != userClub.id }.shuffled()).take(targetCount)
        val initialMatches = when (participants.size) {
            16 -> (0 until 8).map { i ->
                CupBracketMatch("r16_${i + 1}", "Oitavas ${i + 1}", participants[i * 2], participants[i * 2 + 1])
            }
            8 -> (0 until 4).map { i ->
                CupBracketMatch("qf_${i + 1}", "Quartas ${i + 1}", participants[i * 2], participants[i * 2 + 1])
            }
            else -> (0 until (participants.size / 2)).map { i ->
                CupBracketMatch("sf_${i + 1}", "Semifinal ${i + 1}", participants[i * 2], participants[i * 2 + 1])
            }
        }
        _uiState.update {
            it.copy(activeCup = ActiveCupTournament(type, userClub.id, initialMatches))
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
            awayKitUsed = next.awayClub.awayKit,
            matchSettings = _uiState.value.matchSettings,
            humanSide = humanSide,
            isKnockout = true,
            controlMode = _uiState.value.controlSettings.controlMode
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
            awayKitUsed = away.awayKit,
            matchSettings = _uiState.value.matchSettings,
            humanSide = humanSide,
            isKnockout = false,
            playerCareerLockId = pc.player.id,
            controlMode = _uiState.value.controlSettings.controlMode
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
            awayKitUsed = away.awayKit,
            matchSettings = _uiState.value.matchSettings,
            humanSide = humanSide,
            isKnockout = false,
            controlMode = _uiState.value.controlSettings.controlMode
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
            ActiveMatchSource.QUICK, ActiveMatchSource.TRAINING -> {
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
                val (g, s, b) = when {
                    cup?.championClub == null && updatedCup?.championClub?.id == updatedCup?.userClubId && updatedCup != null ->
                        Triple(state.goldTrophies + 1, state.silverTrophies, state.bronzeTrophies)
                    cup?.championClub == null && updatedCup?.championClub != null -> {
                        val finalMatch = updatedCup.matches.find { it.id == "final" }
                        val wasRunnerUp = finalMatch != null && (finalMatch.homeClub.id == updatedCup.userClubId || finalMatch.awayClub.id == updatedCup.userClubId)
                        if (wasRunnerUp) Triple(state.goldTrophies, state.silverTrophies + 1, state.bronzeTrophies)
                        else Triple(state.goldTrophies, state.silverTrophies, state.bronzeTrophies)
                    }
                    else -> Triple(state.goldTrophies, state.silverTrophies, state.bronzeTrophies)
                }
                _uiState.update {
                    it.copy(
                        activeController = null,
                        activeCup = updatedCup,
                        activeCupMatchId = null,
                        goldTrophies = g,
                        silverTrophies = s,
                        bronzeTrophies = b,
                        screen = AppScreen.TOURNAMENTS
                    )
                }
            }
            ActiveMatchSource.LEAGUE_SEASON -> {
                val lg = state.activeLeague
                val updatedLg = if (lg != null && finishedFull) {
                    advanceLeagueSeason(lg, state.clubs, snapshot)
                } else lg
                val (g, s, b) = if (lg?.championClub == null && updatedLg?.championClub != null) {
                    val userRank = updatedLg.standings.indexOfFirst { it.clubId == updatedLg.userClubId }
                    when (userRank) {
                        0 -> Triple(state.goldTrophies + 1, state.silverTrophies, state.bronzeTrophies)
                        1 -> Triple(state.goldTrophies, state.silverTrophies + 1, state.bronzeTrophies)
                        2 -> Triple(state.goldTrophies, state.silverTrophies, state.bronzeTrophies + 1)
                        else -> Triple(state.goldTrophies, state.silverTrophies, state.bronzeTrophies)
                    }
                } else {
                    Triple(state.goldTrophies, state.silverTrophies, state.bronzeTrophies)
                }
                _uiState.update {
                    it.copy(
                        activeController = null,
                        activeLeague = updatedLg,
                        goldTrophies = g,
                        silverTrophies = s,
                        bronzeTrophies = b,
                        screen = AppScreen.TOURNAMENTS
                    )
                }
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

        // Generate next bracket round dynamically: r16_ -> qf_ -> sf_ -> final
        val hasR16 = updatedMatches.any { it.id.startsWith("r16_") }
        val hasQf = updatedMatches.any { it.id.startsWith("qf_") }
        val hasSf = updatedMatches.any { it.id.startsWith("sf_") }
        val hasFinal = updatedMatches.any { it.id == "final" }

        fun winnersForPrefix(prefix: String): List<Club> =
            updatedMatches.filter { it.id.startsWith(prefix) && it.played }.mapNotNull { m ->
                listOf(m.homeClub, m.awayClub).firstOrNull { it.id == m.winnerId }
            }

        when {
            hasR16 && !hasQf -> {
                val r16Winners = winnersForPrefix("r16_")
                if (r16Winners.size == 8) {
                    (0 until 4).forEach { i ->
                        updatedMatches.add(CupBracketMatch("qf_${i + 1}", "Quartas ${i + 1}", r16Winners[i * 2], r16Winners[i * 2 + 1]))
                    }
                }
            }
            hasQf && !hasSf -> {
                val qfWinners = winnersForPrefix("qf_")
                if (qfWinners.size == 4) {
                    (0 until 2).forEach { i ->
                        updatedMatches.add(CupBracketMatch("sf_${i + 1}", "Semifinal ${i + 1}", qfWinners[i * 2], qfWinners[i * 2 + 1]))
                    }
                }
            }
            hasSf && !hasFinal -> {
                val sfWinners = winnersForPrefix("sf_")
                if (sfWinners.size == 2) {
                    updatedMatches.add(CupBracketMatch("final", "Grande Final", sfWinners[0], sfWinners[1]))
                }
            }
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
