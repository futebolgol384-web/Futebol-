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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Club
import com.example.ui.theme.*
import com.example.viewmodel.ActiveCupTournament
import com.example.viewmodel.CupCompetitionType

@Composable
fun TournamentsScreen(
    clubs: List<Club>,
    activeCup: ActiveCupTournament?,
    onStartCup: (CupCompetitionType, Club) -> Unit,
    onPlayNextCupMatch: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedType by remember { mutableStateOf(CupCompetitionType.CHAMPIONS_CROWN) }
    val eligibleClubs = remember(selectedType, clubs) {
        when (selectedType) {
            CupCompetitionType.CHAMPIONS_CROWN -> clubs.filter { it.leagueId in listOf("premier_albion", "liga_iberica", "calcio_doro") }
            CupCompetitionType.LIBERTADORES_VNX -> clubs.filter { it.leagueId == "liga_atlantica" }
            CupCompetitionType.MUNDIAL_VNX -> clubs.filter { !it.isNationalTeam && it.reputation >= 82 }
            CupCompetitionType.COPA_SELECOES -> clubs.filter { it.isNationalTeam }
        }
    }
    var selectedClub by remember(selectedType) { mutableStateOf(eligibleClubs.first()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StadiumObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ScreenTopBar(title = "COPAS & TORNEIOS", subtitle = "Competições eliminatórias com pênaltis", onBack = onBack)

        LazyColumn(
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_cup_btn")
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
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("play_cup_match_btn")
                        ) {
                            Text("JOGAR PRÓXIMA FASE", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
