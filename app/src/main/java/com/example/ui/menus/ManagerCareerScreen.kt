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
import com.example.career.*
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun ManagerCareerScreen(
    career: ManagerCareerState?,
    clubs: List<Club>,
    onCreateCareer: (String, Club) -> Unit,
    onUpdateTactics: (Formation, TacticalMentality, TeamTactics) -> Unit,
    onBuyPlayer: (PlayerProfile) -> Unit,
    onLoanPlayer: (PlayerProfile) -> Unit,
    onNegotiateContract: (PlayerProfile, Int) -> Unit,
    onSellPlayer: (PlayerProfile) -> Unit,
    onPromoteYouth: (YouthProspect) -> Unit,
    onPlayMatch: () -> Unit,
    onSimulateRound: () -> Unit,
    onAcceptJobOffer: (TransferOffer) -> Unit,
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
            ManagerCreationWizard(
                clubs = clubs.filter { !it.isNationalTeam },
                onCreate = onCreateCareer,
                onBack = onBack
            )
        } else {
            val club = clubs.find { it.id == career.currentClubId } ?: clubs.first()
            var tabIndex by remember { mutableIntStateOf(0) }
            var negotiatingPlayer by remember { mutableStateOf<PlayerProfile?>(null) }

            ScreenTopBar(
                title = club.name.uppercase(),
                subtitle = "Téc. ${career.managerName} • Caixa $${club.budget / 1_000_000}M • Confiança ${career.boardConfidence}%",
                onBack = onBack,
                trailing = {
                    TextButton(onClick = onResetCareer) {
                        Text("DEMITIR-SE", color = BroadcastCrimson, fontSize = 11.sp)
                    }
                }
            )

            TabRow(
                selectedTabIndex = tabIndex,
                containerColor = StadiumNavy,
                contentColor = BroadcastGold
            ) {
                listOf("CENTRAL", "ELENCO & TÁTICA", "MERCADO & BASE", "TABELA & ARTILHARIA").forEachIndexed { idx, label ->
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
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (career.isSacked) BroadcastCrimson.copy(alpha = 0.22f) else StadiumCard)
                                .border(
                                    1.dp,
                                    if (career.isSacked) BroadcastCrimson else BroadcastGold.copy(alpha = 0.5f),
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (career.isSacked) "CONTRATO RESCINDIDO PELA DIRETORIA" else "Objetivo da Diretoria: ${career.boardObjective}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (career.isSacked) BroadcastCrimson else BroadcastGold
                                )
                                Text(career.lastNews, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            }
                        }

                        if (!career.isSacked && homeClub != null && awayClub != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(StadiumElevated)
                                    .border(1.dp, ElectricLime, RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("RODADA ${career.currentRound} • TEMPORADA ${career.seasonNumber}", style = MaterialTheme.typography.labelLarge, color = ElectricLime)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceAround,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        ClubCrestBadge(homeClub.crest, homeClub.shortName, size = 40.dp)
                                        Text(homeClub.name, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    }
                                    Text("VS", style = MaterialTheme.typography.headlineMedium, color = TextSecondary)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        ClubCrestBadge(awayClub.crest, awayClub.shortName, size = 40.dp)
                                        Text(awayClub.name, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = onPlayMatch,
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = StadiumObsidian),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("manager_play_btn")
                                    ) {
                                        Text("COMANDAR EM CAMPO", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = onSimulateRound,
                                        modifier = Modifier.height(48.dp).testTag("manager_sim_btn")
                                    ) {
                                        Text("SIMULAR")
                                    }
                                }
                            }
                        }

                        if (career.jobOffers.isNotEmpty()) {
                            Text(
                                text = if (career.isSacked) "Propostas de Resgate para Continuar Carreira" else "Convites de Outros Clubes",
                                style = MaterialTheme.typography.titleMedium,
                                color = BroadcastCyan
                            )
                            career.jobOffers.forEach { offer ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(StadiumCard)
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(offer.fromClubName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text("Orçamento: $${offer.transferFee / 1_000_000}M • Salário $${offer.offeredSalaryWeekly}/sem", style = MaterialTheme.typography.bodyMedium, color = ElectricLime)
                                    }
                                    Button(onClick = { onAcceptJobOffer(offer) }) {
                                        Text("ASSUMIR")
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text("Esquema & Instruções Táticas", style = MaterialTheme.typography.titleMedium, color = ElectricLime)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(Formation.entries) { form ->
                                    FilterChip(
                                        selected = club.formation == form,
                                        onClick = { onUpdateTactics(form, club.mentality, club.tactics) },
                                        label = { Text(form.displayName) }
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(TacticalMentality.entries) { ment ->
                                    FilterChip(
                                        selected = club.mentality == ment,
                                        onClick = { onUpdateTactics(club.formation, ment, club.tactics) },
                                        label = { Text(ment.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(TacticalPressStyle.entries) { press ->
                                    FilterChip(
                                        selected = club.tactics.pressStyle == press,
                                        onClick = { onUpdateTactics(club.formation, club.mentality, club.tactics.copy(pressStyle = press)) },
                                        label = { Text("Pressão: ${press.label}", fontSize = 11.sp) }
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(TacticalBuildUp.entries) { build ->
                                    FilterChip(
                                        selected = club.tactics.buildUp == build,
                                        onClick = { onUpdateTactics(club.formation, club.mentality, club.tactics.copy(buildUp = build)) },
                                        label = { Text(build.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Largura: ${(club.tactics.offensiveWidth * 100).toInt()}%", fontSize = 11.sp, color = TextSecondary)
                                    Slider(
                                        value = club.tactics.offensiveWidth,
                                        onValueChange = { onUpdateTactics(club.formation, club.mentality, club.tactics.copy(offensiveWidth = it)) },
                                        valueRange = 0.75f..1.25f
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Profundidade: ${(club.tactics.defensiveDepth * 100).toInt()}%", fontSize = 11.sp, color = TextSecondary)
                                    Slider(
                                        value = club.tactics.defensiveDepth,
                                        onValueChange = { onUpdateTactics(club.formation, club.mentality, club.tactics.copy(defensiveDepth = it)) },
                                        valueRange = 0.75f..1.25f
                                    )
                                }
                            }
                        }
                        item {
                            Text("Elenco (${club.squad.size} atletas • Folha $${club.weeklyWageBill / 1000}k/sem)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                        items(club.squad.sortedByDescending { it.attributes.overall }) { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StadiumCard)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    RatingBadge(p.attributes.overall)
                                    Column {
                                        Text(
                                            text = "${p.name} (#${p.shirtNumber})" + if (p.isOnLoan) " • EMPRÉSTIMO" else "",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "${p.primaryRole.label} • ${p.age}a • ${p.contractYears}a • $${p.salaryWeekly}/sem",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { negotiatingPlayer = p },
                                        modifier = Modifier.height(40.dp)
                                    ) {
                                        Text("RENOVAR", fontSize = 11.sp, color = BroadcastCyan)
                                    }
                                    OutlinedButton(
                                        onClick = { onSellPlayer(p) },
                                        modifier = Modifier.height(40.dp)
                                    ) {
                                        Text("VENDER", fontSize = 11.sp, color = BroadcastOrange)
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text("Categorias de Base (Promover)", style = MaterialTheme.typography.titleMedium, color = BroadcastCyan)
                        }
                        items(career.youthAcademy) { prospect ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StadiumCard)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${prospect.profile.name} (${prospect.profile.primaryRole.label})", color = Color.White, style = MaterialTheme.typography.titleMedium)
                                    Text("OVR ${prospect.profile.attributes.overall} • POT ${prospect.profile.attributes.potential}", color = ElectricLime, style = MaterialTheme.typography.bodyMedium)
                                }
                                Button(onClick = { onPromoteYouth(prospect) }) {
                                    Text("PROMOVER $${prospect.promotionCost / 1000}k", fontSize = 11.sp)
                                }
                            }
                        }
                        item {
                            Text("Mercado de Transferências & Empréstimos", style = MaterialTheme.typography.titleMedium, color = BroadcastGold)
                        }
                        items(career.marketPlayers.sortedByDescending { it.attributes.overall }) { p ->
                            val loanFee = (p.marketValue * 0.20f).toLong().coerceAtLeast(100_000L)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StadiumCard)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    RatingBadge(p.attributes.overall)
                                    Column {
                                        Text("${p.name} (${p.primaryRole.label})", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text("${p.age}a • POT ${p.attributes.potential} • Compra $${p.marketValue / 1000}k", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { onLoanPlayer(p) },
                                        modifier = Modifier.height(42.dp)
                                    ) {
                                        Text("EMPR. $${loanFee / 1000}k", fontSize = 10.sp, color = BroadcastCyan)
                                    }
                                    Button(
                                        onClick = { onBuyPlayer(p) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = StadiumObsidian),
                                        modifier = Modifier.height(42.dp)
                                    ) {
                                        Text("COMPRAR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StandingsTableList(career.standings, career.currentClubId, modifier = Modifier.weight(1.25f))
                    TopScorersList(career.topScorers, modifier = Modifier.weight(1f))
                }
            }

            negotiatingPlayer?.let { target ->
                var offerWage by remember(target.id) { mutableIntStateOf((target.salaryWeekly * 1.05f).toInt()) }
                AlertDialog(
                    onDismissRequest = { negotiatingPlayer = null },
                    containerColor = StadiumNavy,
                    title = { Text("Negociação Salarial • ${target.name}", color = ElectricLime) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Salário atual: $${target.salaryWeekly}/sem (${target.contractYears}a)", color = TextSecondary)
                            Text("Proposta: $$offerWage/sem (+2 anos)", color = Color.White, style = MaterialTheme.typography.titleMedium)
                            Slider(
                                value = offerWage.toFloat(),
                                onValueChange = { offerWage = (it / 500f).toInt() * 500 },
                                valueRange = (target.salaryWeekly * 0.75f).coerceAtLeast(1_500f)..(target.salaryWeekly * 1.45f).coerceAtLeast(4_000f)
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                onNegotiateContract(target, offerWage)
                                negotiatingPlayer = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = StadiumObsidian)
                        ) {
                            Text("ENVIAR PROPOSTA", fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { negotiatingPlayer = null }) {
                            Text("CANCELAR", color = TextSecondary)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ManagerCreationWizard(
    clubs: List<Club>,
    onCreate: (String, Club) -> Unit,
    onBack: () -> Unit
) {
    var managerName by remember { mutableStateOf("Téc. Vitor") }
    var selectedClub by remember { mutableStateOf(clubs.first()) }

    ScreenTopBar(title = "CARREIRA DE TÉCNICO", subtitle = "Assuma o comando de um clube", onBack = onBack)

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = managerName,
            onValueChange = { managerName = it },
            label = { Text("Nome do Treinador") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text("Escolha o Clube:", style = MaterialTheme.typography.titleMedium, color = Color.White)
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(clubs) { c ->
                val sel = selectedClub.id == c.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) StadiumElevated else StadiumCard)
                        .border(1.5.dp, if (sel) BroadcastGold else StadiumBorder, RoundedCornerShape(12.dp))
                        .clickable { selectedClub = c }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ClubCrestBadge(c.crest, c.shortName, size = 38.dp)
                        Column {
                            Text(c.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text("${c.country} • Caixa $${c.budget / 1_000_000}M", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    RatingBadge(c.overallRating)
                }
            }
        }
        Button(
            onClick = { onCreate(managerName.ifBlank { "Técnico VNX" }, selectedClub) },
            colors = ButtonDefaults.buttonColors(containerColor = BroadcastGold, contentColor = StadiumObsidian),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("create_manager_career_btn")
        ) {
            Text("INICIAR CARREIRA", fontWeight = FontWeight.Bold)
        }
    }
}
