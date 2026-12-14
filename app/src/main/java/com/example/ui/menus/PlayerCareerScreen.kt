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
import androidx.compose.foundation.shape.CircleShape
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
import com.example.career.*
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun PlayerCareerScreen(
    career: PlayerCareerState?,
    clubs: List<Club>,
    onCreateCareer: (String, Int, String, PositionRole, Int, AppearanceConfig, Club) -> Unit,
    onSetTrainingFocus: (TrainingFocus) -> Unit,
    onTrain: () -> Unit,
    onPlayMatch: () -> Unit,
    onSimulateRound: () -> Unit,
    onAcceptOffer: (TransferOffer) -> Unit,
    onResetCareer: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StadiumObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (career == null) {
            PlayerCreationWizard(
                clubs = clubs.filter { !it.isNationalTeam && it.reputation <= 78 },
                onCreate = onCreateCareer,
                onBack = onBack
            )
        } else {
            var tabIndex by remember { mutableIntStateOf(0) }
            val currentClub = clubs.find { it.id == career.currentClubId }

            ScreenTopBar(
                title = career.player.name.uppercase(),
                subtitle = "${currentClub?.name ?: ""} • OVR ${career.player.attributes.overall} • Temp. ${career.seasonNumber}",
                onBack = onBack,
                trailing = {
                    TextButton(onClick = onResetCareer) {
                        Text("RECOMEÇAR", color = BroadcastCrimson, fontSize = 12.sp)
                    }
                }
            )

            TabRow(
                selectedTabIndex = tabIndex,
                containerColor = StadiumNavy,
                contentColor = ElectricLime
            ) {
                listOf("RESUMO", "ATRIBUTOS", "TABELA", "PROPOSTAS (${career.pendingOffers.size})").forEachIndexed { idx, label ->
                    Tab(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        text = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            when (tabIndex) {
                0 -> {
                    val nextFx = career.fixtures.firstOrNull {
                        it.round == career.currentRound && !it.played &&
                            (it.homeClubId == career.currentClubId || it.awayClubId == career.currentClubId)
                    }
                    val homeClub = clubs.find { it.id == nextFx?.homeClubId }
                    val awayClub = clubs.find { it.id == nextFx?.awayClubId }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // News ticker
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(StadiumCard)
                                .border(1.dp, BroadcastCyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Text(career.lastNews, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        }

                        // Player summary card
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(StadiumCard)
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${career.player.primaryRole.label} #${career.player.shirtNumber} • ${career.player.age} anos", color = BroadcastCyan, style = MaterialTheme.typography.labelLarge)
                                Text("Salário: $${career.player.salaryWeekly}/sem • Saldo: $${career.bankBalance / 1000}k", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                                Text("Gols: ${career.player.seasonStats.goals} • Assist.: ${career.player.seasonStats.assists} • Títulos: ${career.trophiesWon}", color = BroadcastGold, style = MaterialTheme.typography.labelLarge)
                            }
                            RatingBadge(career.player.attributes.overall)
                        }

                        // Next Match card
                        if (homeClub != null && awayClub != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(StadiumElevated)
                                    .border(1.dp, ElectricLime, RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("PRÓXIMA PARTIDA • RODADA ${career.currentRound}", style = MaterialTheme.typography.labelLarge, color = ElectricLime)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceAround,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        ClubCrestBadge(homeClub.crest, homeClub.shortName, size = 42.dp)
                                        Text(homeClub.name, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    }
                                    Text("VS", style = MaterialTheme.typography.headlineMedium, color = TextSecondary)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        ClubCrestBadge(awayClub.crest, awayClub.shortName, size = 42.dp)
                                        Text(awayClub.name, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = onPlayMatch,
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = StadiumObsidian),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("player_career_play_btn")
                                    ) {
                                        Text("JOGAR PARTIDA", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = onSimulateRound,
                                        modifier = Modifier.height(48.dp).testTag("player_career_sim_btn")
                                    ) {
                                        Text("SIMULAR")
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    val a = career.player.attributes
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Evolução (XP: ${career.xpPoints}/${career.xpToNextLevel})", style = MaterialTheme.typography.titleMedium, color = ElectricLime)
                                LinearProgressIndicator(
                                    progress = { (career.xpPoints.toFloat() / career.xpToNextLevel.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                    modifier = Modifier.width(200.dp).padding(top = 4.dp),
                                    color = ElectricLime
                                )
                            }
                            Button(
                                onClick = onTrain,
                                colors = ButtonDefaults.buttonColors(containerColor = BroadcastCyan, contentColor = StadiumObsidian),
                                modifier = Modifier.height(48.dp).testTag("train_player_btn")
                            ) {
                                Text("TREINAR ($15k)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }

                        Text("Foco de Treinamento:", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TrainingFocus.entries) { focus ->
                                FilterChip(
                                    selected = career.trainingFocus == focus,
                                    onClick = { onSetTrainingFocus(focus) },
                                    label = { Text(focus.label) }
                                )
                            }
                        }

                        val attrPairs = listOf(
                            "Overall" to a.overall, "Potencial" to a.potential,
                            "Velocidade" to a.pace, "Aceleração" to a.acceleration,
                            "Passe" to a.passing, "Finalização" to a.shooting,
                            "Drible" to a.dribbling, "Controle" to a.ballControl,
                            "Defesa" to a.defending, "Força" to a.physical,
                            "Resistência" to a.stamina, "Posicionamento" to a.positioning
                        )
                        attrPairs.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { (label, valAttr) ->
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(StadiumCard)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                        Text("$valAttr", style = MaterialTheme.typography.titleMedium, color = ElectricLime)
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StandingsTableList(career.standings, career.currentClubId, modifier = Modifier.weight(1.25f))
                    TopScorersList(career.topScorers, modifier = Modifier.weight(1f))
                }
                3 -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (career.pendingOffers.isEmpty()) {
                            item {
                                Text("Nenhuma proposta ativa no momento. Jogue bem para atrair olheiros!", color = TextSecondary)
                            }
                        }
                        items(career.pendingOffers) { offer ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(StadiumCard)
                                    .border(1.dp, BroadcastGold, RoundedCornerShape(12.dp))
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(offer.fromClubName, style = MaterialTheme.typography.titleLarge, color = Color.White)
                                    Text("Salário: $${offer.offeredSalaryWeekly}/sem • ${offer.contractYears} anos", color = ElectricLime, style = MaterialTheme.typography.bodyMedium)
                                }
                                Button(
                                    onClick = { onAcceptOffer(offer) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BroadcastGold, contentColor = StadiumObsidian)
                                ) {
                                    Text("ASSINAR", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerCreationWizard(
    clubs: List<Club>,
    onCreate: (String, Int, String, PositionRole, Int, AppearanceConfig, Club) -> Unit,
    onBack: () -> Unit
) {
    var name by remember { mutableStateOf("Matheus Silva") }
    var age by remember { mutableIntStateOf(18) }
    var nationality by remember { mutableStateOf("Brasil") }
    var role by remember { mutableStateOf(PositionRole.ST) }
    var shirt by remember { mutableIntStateOf(10) }
    var selectedSkin by remember { mutableStateOf(0xFFE0AC69L) }
    var selectedClub by remember { mutableStateOf(clubs.first()) }

    ScreenTopBar(title = "CRIAR JOGADOR", subtitle = "Inicie sua jornada rumo ao topo", onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nome do Jogador") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("player_name_input")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Idade: $age", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Slider(value = age.toFloat(), onValueChange = { age = it.toInt() }, valueRange = 16f..24f)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Camisa: #$shirt", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Slider(value = shirt.toFloat(), onValueChange = { shirt = it.toInt() }, valueRange = 1f..99f)
            }
        }

        Text("Nacionalidade:", color = Color.White, style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Brasil", "Argentina", "Inglaterra", "Espanha", "França", "Itália", "Portugal")) { nat ->
                FilterChip(selected = nationality == nat, onClick = { nationality = nat }, label = { Text(nat) })
            }
        }

        Text("Posição:", color = Color.White, style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PositionRole.entries.filter { it != PositionRole.GK }) { r ->
                FilterChip(selected = role == r, onClick = { role = r }, label = { Text("${r.label} (${r.name})") })
            }
        }

        Text("Aparência (Tom de Pele):", color = Color.White, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(0xFFF5CBA7L, 0xFFE0AC69L, 0xFFC68642L, 0xFF8D5524L).forEach { hex ->
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(if (selectedSkin == hex) 3.dp else 1.dp, if (selectedSkin == hex) ElectricLime else Color.White, CircleShape)
                        .clickable { selectedSkin = hex }
                )
            }
        }

        Text("Clube Inicial (Divisão de Acesso / Base):", color = Color.White, style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(clubs) { c ->
                val sel = selectedClub.id == c.id
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(108.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) StadiumElevated else StadiumCard)
                        .border(1.5.dp, if (sel) ElectricLime else StadiumBorder, RoundedCornerShape(12.dp))
                        .clickable { selectedClub = c }
                        .padding(8.dp)
                ) {
                    ClubCrestBadge(c.crest, c.shortName, size = 34.dp)
                    Text(c.shortName, style = MaterialTheme.typography.labelLarge, color = Color.White)
                    Text("OVR ${c.overallRating}", style = MaterialTheme.typography.labelSmall, color = BroadcastGold)
                }
            }
        }

        Button(
            onClick = {
                onCreate(
                    name.ifBlank { "Craque VNX" },
                    age,
                    nationality,
                    role,
                    shirt,
                    AppearanceConfig(skinColorArgb = selectedSkin),
                    selectedClub
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = StadiumObsidian),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("create_player_career_btn")
        ) {
            Text("ASSINAR CONTRATO", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun StandingsTableList(
    standings: List<StandingRow>,
    highlightClubId: String,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("# CLUBE", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.weight(1f))
                Text("J", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(26.dp))
                Text("V", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(26.dp))
                Text("SG", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(32.dp))
                Text("PTS", style = MaterialTheme.typography.labelSmall, color = ElectricLime, modifier = Modifier.width(34.dp))
            }
        }
        items(standings.mapIndexed { idx, row -> idx + 1 to row }) { (pos, row) ->
            val isUser = row.clubId == highlightClubId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isUser) StadiumElevated else StadiumCard)
                    .border(if (isUser) 1.dp else 0.dp, if (isUser) ElectricLime else Color.Transparent, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$pos. ${row.clubName}", style = MaterialTheme.typography.bodyMedium, color = if (isUser) ElectricLime else Color.White, modifier = Modifier.weight(1f))
                Text("${row.played}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.width(26.dp))
                Text("${row.won}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.width(26.dp))
                Text("${row.gd}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.width(32.dp))
                Text("${row.points}", style = MaterialTheme.typography.titleMedium, color = BroadcastGold, modifier = Modifier.width(34.dp))
            }
        }
    }
}

@Composable
fun TopScorersList(
    topScorers: List<TopScorerEntry>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("ARTILHARIA", style = MaterialTheme.typography.labelSmall, color = BroadcastGold, modifier = Modifier.weight(1f))
                Text("G", style = MaterialTheme.typography.labelSmall, color = ElectricLime, modifier = Modifier.width(28.dp))
                Text("A", style = MaterialTheme.typography.labelSmall, color = BroadcastCyan, modifier = Modifier.width(28.dp))
            }
        }
        if (topScorers.isEmpty()) {
            item {
                Text("Dispute a primeira rodada para registrar os artilheiros.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.padding(8.dp))
            }
        }
        items(topScorers.mapIndexed { idx, entry -> idx + 1 to entry }) { (rank, entry) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(StadiumCard)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$rank. ${entry.playerName} (${entry.clubShort})", style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.weight(1f))
                Text("${entry.goals}", style = MaterialTheme.typography.titleMedium, color = ElectricLime, modifier = Modifier.width(28.dp))
                Text("${entry.assists}", style = MaterialTheme.typography.bodyMedium, color = BroadcastCyan, modifier = Modifier.width(28.dp))
            }
        }
    }
}
