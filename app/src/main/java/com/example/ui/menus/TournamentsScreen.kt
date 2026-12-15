package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Club
import com.example.ui.theme.*
import com.example.viewmodel.ActiveCupTournament
import com.example.viewmodel.ActiveLeagueSeason
import com.example.viewmodel.CupCompetitionType

private enum class CompTab(val label: String) {
    CUPS("TORNEIOS (MATA-MATA)"),
    LEAGUES("CAMPEONATOS (LIGA)")
}

@Composable
fun TournamentsScreen(
    clubs: List<Club>,
    activeCup: ActiveCupTournament?,
    activeLeague: ActiveLeagueSeason?,
    onStartCup: (CupCompetitionType, Club) -> Unit,
    onPlayNextCupMatch: () -> Unit,
    onStartLeague: (leagueId: String, leagueName: String, userClub: Club, isLongSeason: Boolean) -> Unit,
    onPlayLeagueNextMatch: () -> Unit,
    onSimulateLeagueRound: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var activeTab by remember {
        mutableStateOf(if (activeLeague != null && activeCup == null) CompTab.LEAGUES else CompTab.CUPS)
    }

    var selectedType by remember { mutableStateOf(CupCompetitionType.CHAMPIONS_CROWN) }
    val eligibleClubs = remember(selectedType, clubs) {
        when (selectedType) {
            CupCompetitionType.CHAMPIONS_CROWN -> clubs.filter { it.leagueId in listOf("premier_albion", "liga_iberica", "calcio_doro") }
            CupCompetitionType.LIBERTADORES_VNX -> clubs.filter { it.leagueId == "liga_atlantica" }
            CupCompetitionType.TOP_16_KNOCKOUT -> clubs.filter { !it.isNationalTeam }
            CupCompetitionType.COPA_SELECOES -> clubs.filter { it.isNationalTeam }
            CupCompetitionType.DJINNWORKS_CUP -> clubs.filter { !it.isNationalTeam }
            CupCompetitionType.MUNDIAL_VNX -> clubs.filter { !it.isNationalTeam && it.reputation >= 82 }
        }
    }
    var selectedClub by remember(selectedType) { mutableStateOf(eligibleClubs.first()) }

    val leagueOptions = listOf(
        "liga_atlantica" to "Liga Atlântica",
        "premier_albion" to "Premier Albion",
        "liga_iberica" to "Liga Ibérica",
        "calcio_doro" to "Calcio d'Oro",
        "liga_mundial" to "Superliga Mundial (16)"
    )
    var selectedLeagueId by remember { mutableStateOf("liga_atlantica") }
    var isLongSeason by remember { mutableStateOf(false) }
    val leagueClubs = remember(selectedLeagueId, clubs) {
        if (selectedLeagueId == "liga_mundial") {
            clubs.filter { !it.isNationalTeam }.sortedByDescending { it.overallRating }.take(16)
        } else {
            clubs.filter { it.leagueId == selectedLeagueId }
        }
    }
    var selectedLeagueClub by remember(selectedLeagueId) { mutableStateOf(leagueClubs.first()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StadiumObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ScreenTopBar(
            title = "COPAS & CAMPEONATOS",
            subtitle = "Torneios eliminatórios, Seleções e Ligas completas",
            onBack = onBack
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CompTab.entries.forEach { tab ->
                val sel = activeTab == tab
                Button(
                    onClick = { activeTab = tab },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sel) ElectricLime else StadiumCard,
                        contentColor = if (sel) StadiumObsidian else Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("comp_tab_${tab.name.lowercase()}")
                ) {
                    Text(tab.label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (activeTab == CompTab.CUPS) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(Modifier.height(2.dp)) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(CupCompetitionType.entries) { cupType ->
                            val sel = selectedType == cupType
                            Column(
                                modifier = Modifier
                                    .width(196.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (sel) StadiumElevated else StadiumCard)
                                    .border(1.5.dp, if (sel) BroadcastGold else StadiumBorder, RoundedCornerShape(14.dp))
                                    .clickable { selectedType = cupType }
                                    .padding(12.dp)
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = BroadcastGold)
                                Spacer(Modifier.height(4.dp))
                                Text(cupType.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(cupType.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                        }
                    }
                }

                item {
                    Text("Escolha sua equipe no torneio:", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(eligibleClubs) { c ->
                            val sel = selectedClub.id == c.id
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(104.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) StadiumElevated else StadiumCard)
                                    .border(1.5.dp, if (sel) ElectricLime else StadiumBorder, RoundedCornerShape(12.dp))
                                    .clickable { selectedClub = c }
                                    .padding(8.dp)
                            ) {
                                ClubCrestBadge(c.crest, c.shortName, size = 36.dp)
                                Spacer(Modifier.height(4.dp))
                                Text(c.shortName, style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = { onStartCup(selectedType, selectedClub) },
                        colors = ButtonDefaults.buttonColors(containerColor = BroadcastGold, contentColor = StadiumObsidian),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("create_cup_btn")
                    ) {
                        Text("GERAR CHAVEAMENTO (${selectedType.title})", fontWeight = FontWeight.Bold)
                    }
                }

                if (activeCup != null) {
                    item {
                        Text("Chaveamento Atual — ${activeCup.type.title}", style = MaterialTheme.typography.titleLarge, color = ElectricLime)
                    }
                    if (activeCup.championClub != null) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BroadcastGold.copy(alpha = 0.16f))
                                    .border(2.dp, BroadcastGold, RoundedCornerShape(14.dp))
                                    .padding(14.dp)
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = BroadcastGold, modifier = Modifier.size(36.dp))
                                Column {
                                    Text("CAMPEÃO DO TORNEIO!", style = MaterialTheme.typography.labelLarge, color = BroadcastGold)
                                    Text(activeCup.championClub.name, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                                }
                            }
                        }
                    }
                    items(activeCup.matches) { m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(StadiumCard)
                                .border(1.dp, StadiumBorder, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.roundName, style = MaterialTheme.typography.labelSmall, color = BroadcastCyan)
                                Text("${m.homeClub.name} vs ${m.awayClub.name}", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            }
                            if (m.played) {
                                Text("${m.homeGoals} - ${m.awayGoals}", style = MaterialTheme.typography.titleLarge, color = ElectricLime)
                            } else {
                                Text("EM ABERTO", style = MaterialTheme.typography.labelLarge, color = BroadcastGold)
                            }
                        }
                    }

                    val hasUserNext = activeCup.matches.any { !it.played && (it.homeClub.id == activeCup.userClubId || it.awayClub.id == activeCup.userClubId) }
                    if (activeCup.championClub == null && hasUserNext) {
                        item {
                            Button(
                                onClick = onPlayNextCupMatch,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = StadiumObsidian),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("play_cup_match_btn")
                            ) {
                                Text("JOGAR PRÓXIMA FASE", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(10.dp)) }
            }
        } else {
            // CAMPEONATOS (LIGA PONTOS CORRIDOS)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(Modifier.height(2.dp)) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(leagueOptions) { (id, label) ->
                            val sel = selectedLeagueId == id
                            Column(
                                modifier = Modifier
                                    .width(180.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (sel) StadiumElevated else StadiumCard)
                                    .border(1.5.dp, if (sel) BroadcastCyan else StadiumBorder, RoundedCornerShape(14.dp))
                                    .clickable { selectedLeagueId = id }
                                    .padding(12.dp)
                            ) {
                                Icon(Icons.Filled.Leaderboard, contentDescription = null, tint = BroadcastCyan)
                                Spacer(Modifier.height(4.dp))
                                Text(label, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    if (id == "liga_mundial") "16 Clubes Globais" else if (isLongSeason) "Turno e Returno" else "Turno Único",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isLongSeason,
                            onClick = { isLongSeason = false },
                            label = { Text("Temporada Curta") }
                        )
                        FilterChip(
                            selected = isLongSeason,
                            onClick = { isLongSeason = true },
                            label = { Text("Temporada Longa") }
                        )
                    }
                }

                item {
                    Text("Escolha seu clube no campeonato:", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(leagueClubs) { c ->
                            val sel = selectedLeagueClub.id == c.id
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(104.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) StadiumElevated else StadiumCard)
                                    .border(1.5.dp, if (sel) ElectricLime else StadiumBorder, RoundedCornerShape(12.dp))
                                    .clickable { selectedLeagueClub = c }
                                    .padding(8.dp)
                            ) {
                                ClubCrestBadge(c.crest, c.shortName, size = 36.dp)
                                Spacer(Modifier.height(4.dp))
                                Text(c.shortName, style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }
                    }
                }

                item {
                    val leagueName = leagueOptions.firstOrNull { it.first == selectedLeagueId }?.second ?: selectedLeagueId
                    Button(
                        onClick = { onStartLeague(selectedLeagueId, leagueName, selectedLeagueClub, isLongSeason) },
                        colors = ButtonDefaults.buttonColors(containerColor = BroadcastCyan, contentColor = StadiumObsidian),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("create_league_btn")
                    ) {
                        Text("INICIAR CAMPEONATO ($leagueName)", fontWeight = FontWeight.Bold)
                    }
                }

                if (activeLeague != null) {
                    item {
                        Text(
                            "${activeLeague.leagueName} — Rodada ${activeLeague.currentRound}",
                            style = MaterialTheme.typography.titleLarge,
                            color = ElectricLime
                        )
                    }

                    if (activeLeague.championClub != null) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BroadcastGold.copy(alpha = 0.16f))
                                    .border(2.dp, BroadcastGold, RoundedCornerShape(14.dp))
                                    .padding(14.dp)
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = BroadcastGold, modifier = Modifier.size(34.dp))
                                Column {
                                    Text("CAMPEÃO DA LIGA!", style = MaterialTheme.typography.labelLarge, color = BroadcastGold)
                                    Text(activeLeague.championClub.name, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                                }
                            }
                        }
                    } else {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onPlayLeagueNextMatch,
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = StadiumObsidian),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("play_league_match_btn")
                                ) {
                                    Text("JOGAR RODADA", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onSimulateLeagueRound,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sim_league_round_btn")
                                ) {
                                    Text("SIMULAR RODADA", color = Color.White)
                                }
                            }
                        }
                    }

                    // Standings Table Header + Rows
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(StadiumCard)
                                .border(1.dp, StadiumBorder, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("#", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(24.dp))
                                Text("CLUBE", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.weight(1f))
                                Text("J", style = MaterialTheme.typography.labelSmall, color = TextMuted, textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                                Text("V", style = MaterialTheme.typography.labelSmall, color = TextMuted, textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                                Text("SG", style = MaterialTheme.typography.labelSmall, color = TextMuted, textAlign = TextAlign.Center, modifier = Modifier.width(32.dp))
                                Text("PTS", style = MaterialTheme.typography.labelSmall, color = ElectricLime, textAlign = TextAlign.End, modifier = Modifier.width(36.dp))
                            }
                            activeLeague.standings.forEachIndexed { idx, row ->
                                val isUser = row.clubId == activeLeague.userClubId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isUser) ElectricLime.copy(alpha = 0.14f) else Color.Transparent)
                                        .padding(vertical = 3.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${idx + 1}", fontSize = 12.sp, color = if (idx == 0) BroadcastGold else TextSecondary, modifier = Modifier.width(24.dp))
                                    Text(row.clubName, fontSize = 12.sp, fontWeight = if (isUser) FontWeight.Bold else FontWeight.Normal, color = if (isUser) ElectricLime else Color.White, modifier = Modifier.weight(1f))
                                    Text("${row.played}", fontSize = 12.sp, color = TextSecondary, textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                                    Text("${row.won}", fontSize = 12.sp, color = TextSecondary, textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                                    Text("${row.gd}", fontSize = 12.sp, color = TextSecondary, textAlign = TextAlign.Center, modifier = Modifier.width(32.dp))
                                    Text("${row.points}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.End, modifier = Modifier.width(36.dp))
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(10.dp)) }
            }
        }
    }
}
