package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun QuickMatchSetupScreen(
    clubs: List<Club>,
    onBack: () -> Unit,
    onKickoff: (
        home: Club,
        away: Club,
        homeAwayKit: Boolean,
        awayAwayKit: Boolean,
        stadium: Stadium,
        formation: Formation,
        mentality: TacticalMentality,
        tactics: TeamTactics,
        isKnockout: Boolean
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedLeague by remember { mutableStateOf("liga_atlantica") }
    val leagueOptions = listOf(
        "liga_atlantica" to "Liga Atlântica",
        "premier_albion" to "Premier Albion",
        "liga_iberica" to "Liga Ibérica",
        "calcio_doro" to "Calcio d'Oro",
        "nations_cup" to "Seleções"
    )

    var homeClub by remember { mutableStateOf(clubs.first()) }
    var awayClub by remember { mutableStateOf(clubs.getOrElse(1) { clubs.first() }) }
    var homeUseAwayKit by remember { mutableStateOf(false) }
    var awayUseAwayKit by remember { mutableStateOf(false) }
    var selectedFormation by remember { mutableStateOf(homeClub.formation) }
    var selectedMentality by remember { mutableStateOf(TacticalMentality.BALANCED) }
    var selectedTactics by remember { mutableStateOf(homeClub.tactics) }
    var selectedStadium by remember { mutableStateOf(homeClub.stadium) }
    var isKnockout by remember { mutableStateOf(false) }
    var pickingForHome by remember { mutableStateOf(true) }

    val filteredClubs = remember(selectedLeague, clubs) { clubs.filter { it.leagueId == selectedLeague } }
    val stadiums = remember(clubs) { clubs.map { it.stadium }.distinctBy { it.name }.take(8) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StadiumObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ScreenTopBar(title = "PARTIDA RÁPIDA", subtitle = "Configure clubes, kits e tática", onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Matchup Header Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(StadiumCard)
                    .border(1.dp, StadiumBorder, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Home team box
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (pickingForHome) StadiumElevated else Color.Transparent)
                        .border(if (pickingForHome) 1.5.dp else 0.dp, if (pickingForHome) ElectricLime else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { pickingForHome = true }
                        .padding(8.dp)
                ) {
                    Text("CASA (VOCÊ)", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClubCrestBadge(homeClub.crest, homeClub.shortName, size = 40.dp)
                        KitPreviewJersey(if (homeUseAwayKit) homeClub.awayKit else homeClub.homeKit, size = 34.dp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(homeClub.name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
                    Text("OVR ${homeClub.overallRating}", style = MaterialTheme.typography.labelSmall, color = BroadcastGold)
                    TextButton(onClick = { homeUseAwayKit = !homeUseAwayKit }) {
                        Text(if (homeUseAwayKit) "Uniforme 2" else "Uniforme 1", fontSize = 11.sp)
                    }
                }

                Text("VS", style = MaterialTheme.typography.headlineMedium, color = TextMuted, modifier = Modifier.padding(horizontal = 8.dp))

                // Away team box
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (!pickingForHome) StadiumElevated else Color.Transparent)
                        .border(if (!pickingForHome) 1.5.dp else 0.dp, if (!pickingForHome) BroadcastCyan else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { pickingForHome = false }
                        .padding(8.dp)
                ) {
                    Text("VISITANTE (CPU)", style = MaterialTheme.typography.labelSmall, color = BroadcastCyan)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClubCrestBadge(awayClub.crest, awayClub.shortName, size = 40.dp)
                        KitPreviewJersey(if (awayUseAwayKit) awayClub.awayKit else awayClub.homeKit, size = 34.dp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(awayClub.name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
                    Text("OVR ${awayClub.overallRating}", style = MaterialTheme.typography.labelSmall, color = BroadcastGold)
                    TextButton(onClick = { awayUseAwayKit = !awayUseAwayKit }) {
                        Text(if (awayUseAwayKit) "Uniforme 2" else "Uniforme 1", fontSize = 11.sp)
                    }
                }
            }

            // League filter chips
            Text(
                text = if (pickingForHome) "Escolha o Clube da Casa:" else "Escolha o Clube Visitante:",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(leagueOptions) { (id, label) ->
                    FilterChip(
                        selected = selectedLeague == id,
                        onClick = { selectedLeague = id },
                        label = { Text(label) }
                    )
                }
            }

            // Club Horizontal Picker
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filteredClubs) { club ->
                    val isSelected = if (pickingForHome) homeClub.id == club.id else awayClub.id == club.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(114.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) StadiumElevated else StadiumCard)
                            .border(1.5.dp, if (isSelected) ElectricLime else StadiumBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                if (pickingForHome) {
                                    homeClub = club
                                    selectedFormation = club.formation
                                    selectedTactics = club.tactics
                                    selectedStadium = club.stadium
                                } else {
                                    awayClub = club
                                }
                            }
                            .padding(10.dp)
                    ) {
                        ClubCrestBadge(club.crest, club.shortName, size = 38.dp)
                        Spacer(Modifier.height(4.dp))
                        Text(club.shortName, style = MaterialTheme.typography.labelLarge, color = Color.White)
                        Text("OVR ${club.overallRating}", style = MaterialTheme.typography.labelSmall, color = BroadcastGold)
                    }
                }
            }

            // Tactics & Formation
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StadiumCard)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                FormationPitchMini(
                    formation = selectedFormation,
                    modifier = Modifier.width(136.dp).height(96.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Formação, Postura & Estilo Tático", style = MaterialTheme.typography.titleMedium, color = ElectricLime)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(Formation.entries) { form ->
                            FilterChip(
                                selected = selectedFormation == form,
                                onClick = { selectedFormation = form },
                                label = { Text(form.displayName, fontSize = 11.sp) }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TacticalMentality.entries) { ment ->
                            FilterChip(
                                selected = selectedMentality == ment,
                                onClick = { selectedMentality = ment },
                                label = { Text(ment.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TacticalPressStyle.entries) { press ->
                            FilterChip(
                                selected = selectedTactics.pressStyle == press,
                                onClick = { selectedTactics = selectedTactics.copy(pressStyle = press) },
                                label = { Text("Pressão: ${press.label}", fontSize = 11.sp) }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TacticalBuildUp.entries) { build ->
                            FilterChip(
                                selected = selectedTactics.buildUp == build,
                                onClick = { selectedTactics = selectedTactics.copy(buildUp = build) },
                                label = { Text(build.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Largura: ${(selectedTactics.offensiveWidth * 100).toInt()}%", fontSize = 11.sp, color = TextSecondary)
                            Slider(
                                value = selectedTactics.offensiveWidth,
                                onValueChange = { selectedTactics = selectedTactics.copy(offensiveWidth = it) },
                                valueRange = 0.75f..1.25f
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Profundidade: ${(selectedTactics.defensiveDepth * 100).toInt()}%", fontSize = 11.sp, color = TextSecondary)
                            Slider(
                                value = selectedTactics.defensiveDepth,
                                onValueChange = { selectedTactics = selectedTactics.copy(defensiveDepth = it) },
                                valueRange = 0.75f..1.25f
                            )
                        }
                    }
                }
            }

            // Stadium & Penalty rule
            Text("Estádio", style = MaterialTheme.typography.titleMedium, color = Color.White)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(stadiums) { st ->
                    FilterChip(
                        selected = selectedStadium.id == st.id,
                        onClick = { selectedStadium = st },
                        label = { Text("${st.name} (${st.city})") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Disputa de pênaltis em caso de empate", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                Switch(checked = isKnockout, onCheckedChange = { isKnockout = it })
            }

            Spacer(Modifier.height(6.dp))
        }

        // Kickoff Footer CTA
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(StadiumNavy)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Button(
                onClick = {
                    onKickoff(
                        homeClub,
                        awayClub,
                        homeUseAwayKit,
                        awayUseAwayKit,
                        selectedStadium,
                        selectedFormation,
                        selectedMentality,
                        selectedTactics,
                        isKnockout
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = StadiumObsidian),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("kickoff_button")
            ) {
                Text("INICIAR PARTIDA", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}
