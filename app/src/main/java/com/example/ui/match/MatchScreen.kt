package com.example.ui.match

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.VnxAudioEngine
import com.example.engine.*
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun MatchScreen(
    controller: MatchSimulationController,
    controlSettings: ControlSettings,
    showMinimap: Boolean,
    audioEngine: VnxAudioEngine? = null,
    onExitMatch: (MatchSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pauseIconBitmap = remember {
        try {
            context.assets.open("stickman2014/ui/HudButtonPause-hd.png").use {
                BitmapFactory.decodeStream(it)?.asImageBitmap()
            }
        } catch (_: Throwable) {
            null
        }
    }
    val replayIconBitmap = remember {
        try {
            context.assets.open("stickman2014/ui/HudButtonReplay-hd.png").use {
                BitmapFactory.decodeStream(it)?.asImageBitmap()
            }
        } catch (_: Throwable) {
            null
        }
    }

    var snapshot by remember(controller) { mutableStateOf(controller.step(0f, InputState())) }
    var inputState by remember { mutableStateOf(InputState()) }
    var isPaused by remember { mutableStateOf(false) }
    var showTacticsSubDialog by remember { mutableStateOf(false) }

    BackHandler {
        audioEngine?.playCue(SoundCue.CLICK)
        isPaused = !isPaused
    }

    // 60fps Choreographer-aligned game loop
    LaunchedEffect(controller, isPaused) {
        if (isPaused) return@LaunchedEffect
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                val dt = if (lastFrameNs == 0L) 0.016f else ((frameNs - lastFrameNs) / 1_000_000_000f)
                lastFrameNs = frameNs
                val nextSnap = controller.step(dt, inputState)
                snapshot = nextSnap
                nextSnap.soundCues.forEach { cue ->
                    audioEngine?.playCue(cue)
                }
                // Clear one-shot triggers after controller consumes them
                if (inputState.passAction != null || inputState.shootAction != null ||
                    inputState.throughAction != null || inputState.crossAction != null ||
                    inputState.switchRequested || inputState.standTackleRequested || inputState.slideTackleRequested
                ) {
                    inputState = inputState.copy(
                        passAction = null,
                        shootAction = null,
                        throughAction = null,
                        crossAction = null,
                        switchRequested = false,
                        standTackleRequested = false,
                        slideTackleRequested = false
                    )
                }
            }
        }
    }

    val ownerSide = snapshot.ball.ownerId?.let { id -> snapshot.players.find { it.id == id }?.side }
    val isAttacking = ownerSide == snapshot.humanSide ||
        (ownerSide == null && snapshot.ball.lastTouchSide == snapshot.humanSide)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StadiumObsidian)
    ) {
        // 1. Stickman Soccer 2D Canvas Engine
        StickmanPitchCanvas(
            snapshot = snapshot,
            modifier = Modifier.fillMaxSize()
        )

        // 2. Touch Controls (active during live play / set pieces / shootout)
        if (!isPaused && snapshot.phase !in listOf(MatchPhase.HALFTIME, MatchPhase.FULLTIME, MatchPhase.PRE_MATCH)) {
            TouchControlsOverlay(
                isAttacking = isAttacking,
                controlSettings = controlSettings,
                onInputUpdate = { inputState = it }
            )
        }

        // 3. Top Broadcast HUD: Stacked Scoreboard (Top-Left) + Glossy Pause (Top-Right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            BroadcastScoreboard(snapshot = snapshot)

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showMinimap) {
                    TacticalMinimap(
                        snapshot = snapshot,
                        modifier = Modifier
                            .width(88.dp)
                            .height(52.dp)
                    )
                }
                IconButton(
                    onClick = {
                        audioEngine?.playCue(SoundCue.CLICK)
                        isPaused = true
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .then(
                            if (pauseIconBitmap == null) {
                                Modifier
                                    .background(
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            listOf(Color(0xFFE2E8F0), Color(0xFF94A3B8))
                                        )
                                    )
                                    .border(1.5.dp, Color.White, CircleShape)
                            } else Modifier
                        )
                        .testTag("pause_match_button")
                ) {
                    if (pauseIconBitmap != null) {
                        Image(
                            bitmap = pauseIconBitmap,
                            contentDescription = "Pausar partida",
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = "Pausar partida",
                            tint = Color(0xFF0F172A)
                        )
                    }
                }
            }
        }

        // 4. Training Mode Controls OR Penalty Shootout Pip Bar
        if (snapshot.pitchConfig.mode == MatchMode.TRAINING && !isPaused) {
            TrainingHudBar(
                activeDrill = snapshot.trainingDrill,
                goalsCount = snapshot.stats.homeGoals,
                onSelectDrill = { drill ->
                    audioEngine?.playCue(SoundCue.CLICK)
                    controller.setTrainingDrill(drill)
                    snapshot = controller.step(0f, InputState())
                },
                onResetBall = {
                    audioEngine?.playCue(SoundCue.WHISTLE)
                    controller.resetTrainingBall()
                    snapshot = controller.step(0f, InputState())
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 6.dp)
            )
        } else if (snapshot.phase == MatchPhase.PENALTY_SHOOTOUT) {
            ShootoutHudBar(
                snapshot = snapshot,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 58.dp)
            )
        }

        // 5. Dynamic Event / Goal / Replay Banner
        AnimatedVisibility(
            visible = snapshot.phaseBanner != null && !isPaused &&
                snapshot.phase !in listOf(MatchPhase.HALFTIME, MatchPhase.FULLTIME),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 12.dp)
        ) {
            val isGoal = snapshot.phase == MatchPhase.GOAL_CELEBRATION && !snapshot.isReplayActive
            val isReplay = snapshot.isReplayActive
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        when {
                            isReplay -> BroadcastCrimson
                            isGoal -> ElectricLime
                            else -> Color(0xDD0E172A)
                        }
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (isGoal || isReplay) Color.White else ElectricLime,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isReplay && replayIconBitmap != null) {
                        Image(
                            bitmap = replayIconBitmap,
                            contentDescription = "Replay do gol",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = if (isReplay) "REPLAY DO GOL • 0.5x" else (snapshot.phaseBanner ?: ""),
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isGoal) StadiumObsidian else Color.White
                    )
                }
            }
        }

        // 6. Pause / Halftime / Fulltime Overlay
        if (isPaused || snapshot.phase == MatchPhase.HALFTIME || snapshot.phase == MatchPhase.FULLTIME) {
            MatchOverlayDialog(
                snapshot = snapshot,
                isPaused = isPaused,
                showTactics = showTacticsSubDialog,
                onToggleTactics = { showTacticsSubDialog = !showTacticsSubDialog },
                onResume = { isPaused = false },
                onStartSecondHalf = {
                    controller.startSecondHalf()
                    isPaused = false
                },
                onChangeTactics = { form, ment ->
                    controller.setTactics(snapshot.humanSide, form, ment)
                    snapshot = controller.step(0f, InputState())
                },
                onSubstitute = { outId, inProf ->
                    controller.performSubstitution(snapshot.humanSide, outId, inProf)
                    snapshot = controller.step(0f, InputState())
                },
                onExitMatch = { onExitMatch(snapshot) }
            )
        }
    }
}

@Composable
private fun BroadcastScoreboard(snapshot: MatchSnapshot) {
    val mins = (snapshot.matchClockSeconds / 60).coerceAtLeast(0)
    val secs = (snapshot.matchClockSeconds % 60).coerceAtLeast(0)
    val clockStr = buildString {
        append("%02d:%02d".format(mins, secs))
        if (snapshot.stoppageMinutes > 0) append("+${snapshot.stoppageMinutes}")
    }
    Column(
        modifier = Modifier
            .width(102.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xE0CBD5E1))
            .border(1.dp, Color(0xFF475569), RoundedCornerShape(6.dp))
    ) {
        // Home Row
        Row(
            modifier = Modifier.fillMaxWidth().height(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(5.dp).fillMaxHeight().background(snapshot.homeKitUsed.primaryColor)
            )
            Text(
                text = snapshot.homeClub.shortName,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(28.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF2563EB))
            ) {
                Text(
                    text = "${snapshot.stats.homeGoals}",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF64748B)))
        // Away Row
        Row(
            modifier = Modifier.fillMaxWidth().height(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(5.dp).fillMaxHeight().background(snapshot.awayKitUsed.primaryColor)
            )
            Text(
                text = snapshot.awayClub.shortName,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(28.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF1D4ED8))
            ) {
                Text(
                    text = "${snapshot.stats.awayGoals}",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF64748B)))
        // Timer Row
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFE2E8F0))
                .padding(vertical = 2.dp)
        ) {
            Text(
                text = clockStr,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = Color(0xFF0F172A)
            )
        }
    }
}

@Composable
private fun TacticalMinimap(snapshot: MatchSnapshot, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xAA0E2F1A))
            .border(1.dp, Color(0x88FFFFFF), RoundedCornerShape(6.dp))
    ) {
        val w = size.width
        val h = size.height
        drawLine(Color(0x66FFFFFF), Offset(w / 2f, 0f), Offset(w / 2f, h), strokeWidth = 1f)
        drawCircle(Color(0x66FFFFFF), radius = h * 0.16f, center = Offset(w / 2f, h / 2f), style = Stroke(1f))

        val pitchLen = snapshot.pitchConfig.pitchLength.coerceAtLeast(1f)
        val pitchWid = snapshot.pitchConfig.pitchWidth.coerceAtLeast(1f)
        for (p in snapshot.players) {
            if (p.isSentOff) continue
            val nx = ((p.x / pitchLen) + 0.5f).coerceIn(0f, 1f)
            val ny = ((p.y / pitchWid) + 0.5f).coerceIn(0f, 1f)
            val color = if (p.id == snapshot.controlledPlayerId) ElectricLime
            else if (p.side == TeamSide.HOME) snapshot.homeKitUsed.primaryColor
            else snapshot.awayKitUsed.primaryColor
            drawCircle(color, radius = 2.6f, center = Offset(nx * w, ny * h))
        }

        val bx = (((snapshot.ball.x / pitchLen) + 0.5f) * w).coerceIn(0f, w)
        val by = (((snapshot.ball.y / pitchWid) + 0.5f) * h).coerceIn(0f, h)
        drawCircle(Color.White, radius = 3.2f, center = Offset(bx, by))
    }
}

@Composable
private fun TrainingHudBar(
    activeDrill: TrainingDrill,
    goalsCount: Int,
    onSelectDrill: (TrainingDrill) -> Unit,
    onResetBall: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xD90B132B))
            .border(1.dp, ElectricLime.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        val shortLabels = mapOf(
            TrainingDrill.FREE_ATTACK to "Ataque",
            TrainingDrill.FREE_KICK_DRILL to "Falta",
            TrainingDrill.PENALTY_DRILL to "Pênalti"
        )
        TrainingDrill.entries.forEach { drill ->
            val selected = activeDrill == drill
            Surface(
                onClick = { onSelectDrill(drill) },
                color = if (selected) ElectricLime else StadiumElevated,
                contentColor = if (selected) StadiumObsidian else Color.White,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .testTag("training_drill_${drill.name.lowercase()}")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(shortLabels[drill] ?: drill.label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Button(
            onClick = onResetBall,
            colors = ButtonDefaults.buttonColors(containerColor = BroadcastCyan, contentColor = StadiumObsidian),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
                .heightIn(min = 36.dp)
                .testTag("training_reset_ball_btn")
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = "Repor bola", modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("REPOR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Text("Gols: $goalsCount", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BroadcastGold)
    }
}

@Composable
private fun ShootoutHudBar(snapshot: MatchSnapshot, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xE60B132B))
            .border(1.dp, BroadcastGold, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(snapshot.homeClub.shortName, style = MaterialTheme.typography.labelLarge, color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0 until 5) {
                val res = snapshot.shootoutHomeResults.getOrNull(i)
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(when (res) { true -> ElectricLime; false -> BroadcastCrimson; null -> StadiumElevated })
                )
            }
        }
        Text("PÊNALTIS", style = MaterialTheme.typography.labelSmall, color = BroadcastGold)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0 until 5) {
                val res = snapshot.shootoutAwayResults.getOrNull(i)
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(when (res) { true -> ElectricLime; false -> BroadcastCrimson; null -> StadiumElevated })
                )
            }
        }
        Text(snapshot.awayClub.shortName, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun MatchOverlayDialog(
    snapshot: MatchSnapshot,
    isPaused: Boolean,
    showTactics: Boolean,
    onToggleTactics: () -> Unit,
    onResume: () -> Unit,
    onStartSecondHalf: () -> Unit,
    onChangeTactics: (Formation, TacticalMentality) -> Unit,
    onSubstitute: (String, PlayerProfile) -> Unit,
    onExitMatch: () -> Unit
) {
    val isFulltime = snapshot.phase == MatchPhase.FULLTIME
    val isHalftime = snapshot.phase == MatchPhase.HALFTIME

    var selectedFormation by remember { mutableStateOf(snapshot.homeClub.formation) }
    var selectedMentality by remember { mutableStateOf(snapshot.homeClub.mentality) }
    var selectedOutId by remember { mutableStateOf<String?>(null) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC040814))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        Surface(
            color = StadiumNavy,
            shape = RoundedCornerShape(18.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .border(1.5.dp, StadiumBorder, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            isFulltime -> "FIM DE JOGO"
                            isHalftime -> "INTERVALO"
                            else -> "PARTIDA PAUSADA"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = ElectricLime
                    )
                    Text(
                        text = "${snapshot.homeClub.shortName} ${snapshot.stats.homeGoals} - ${snapshot.stats.awayGoals} ${snapshot.awayClub.shortName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }

                if (!showTactics) {
                    // Match Statistics Summary
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(StadiumCard)
                            .padding(12.dp)
                    ) {
                        StatCompareRow("Posse de Bola", "${snapshot.stats.homePossessionPct}%", "${snapshot.stats.awayPossessionPct}%")
                        StatCompareRow("Finalizações (No Gol)", "${snapshot.stats.homeShots} (${snapshot.stats.homeShotsOnTarget})", "${snapshot.stats.awayShots} (${snapshot.stats.awayShotsOnTarget})")
                        StatCompareRow("Defesas do Goleiro", "${snapshot.stats.homeSaves}", "${snapshot.stats.awaySaves}")
                        StatCompareRow("Passes Certos", "${snapshot.stats.homePassesCompleted}/${snapshot.stats.homePasses}", "${snapshot.stats.awayPassesCompleted}/${snapshot.stats.awayPasses}")
                        StatCompareRow("Desarmes / Faltas", "${snapshot.stats.homeTackles} / ${snapshot.stats.homeFouls}", "${snapshot.stats.awayTackles} / ${snapshot.stats.awayFouls}")
                        StatCompareRow("Escanteios / Imped.", "${snapshot.stats.homeCorners} / ${snapshot.stats.homeOffsides}", "${snapshot.stats.awayCorners} / ${snapshot.stats.awayOffsides}")
                    }

                    // Key Events
                    if (snapshot.events.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 110.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(StadiumObsidian)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(snapshot.events) { ev ->
                                val icon = when (ev.type) {
                                    MatchEventType.GOAL -> "⚽"
                                    MatchEventType.YELLOW_CARD -> "🟨"
                                    MatchEventType.RED_CARD -> "🟥"
                                    MatchEventType.SUBSTITUTION -> "🔄"
                                    MatchEventType.SAVE -> "🧤"
                                }
                                Text(
                                    text = "${ev.minute}' $icon ${ev.playerName} (${if (ev.side == TeamSide.HOME) snapshot.homeClub.shortName else snapshot.awayClub.shortName})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                } else {
                    // Tactics & Substitutions Panel
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        Text("Formação & Mentalidade", style = MaterialTheme.typography.titleMedium, color = BroadcastCyan)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Formation.entries.take(3).forEach { form ->
                                FilterChip(
                                    selected = selectedFormation == form,
                                    onClick = {
                                        selectedFormation = form
                                        onChangeTactics(form, selectedMentality)
                                    },
                                    label = { Text(form.displayName, fontSize = 11.sp) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Formation.entries.drop(3).forEach { form ->
                                FilterChip(
                                    selected = selectedFormation == form,
                                    onClick = {
                                        selectedFormation = form
                                        onChangeTactics(form, selectedMentality)
                                    },
                                    label = { Text(form.displayName, fontSize = 11.sp) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(TacticalMentality.DEFENSIVE, TacticalMentality.BALANCED, TacticalMentality.ATTACKING).forEach { ment ->
                                FilterChip(
                                    selected = selectedMentality == ment,
                                    onClick = {
                                        selectedMentality = ment
                                        onChangeTactics(selectedFormation, ment)
                                    },
                                    label = { Text(ment.label, fontSize = 11.sp) }
                                )
                            }
                        }

                        val subsLeft = 5 - if (snapshot.humanSide == TeamSide.HOME) snapshot.homeSubsUsed else snapshot.awaySubsUsed
                        Text("Substituições (Restam $subsLeft)", style = MaterialTheme.typography.titleMedium, color = BroadcastCyan)
                        val pitchPlayers = snapshot.players.filter { it.side == snapshot.humanSide && !it.isSentOff }
                        val bench = if (snapshot.humanSide == TeamSide.HOME) snapshot.homeBench else snapshot.awayBench
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                items(pitchPlayers) { p ->
                                    val sel = selectedOutId == p.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (sel) StadiumElevated else Color.Transparent)
                                            .clickable { selectedOutId = p.id }
                                            .padding(6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${p.role.label} ${p.profile.name}", fontSize = 11.sp, color = Color.White)
                                        Text("${p.stamina.toInt()}%", fontSize = 11.sp, color = if (p.stamina < 35f) BroadcastCrimson else ElectricLime)
                                    }
                                }
                            }
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                items(bench) { b ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(enabled = selectedOutId != null && subsLeft > 0) {
                                                selectedOutId?.let { outId ->
                                                    onSubstitute(outId, b)
                                                    selectedOutId = null
                                                }
                                            }
                                            .padding(6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${b.primaryRole.label} ${b.name}", fontSize = 11.sp, color = if (selectedOutId != null) ElectricLime else TextSecondary)
                                        Text("${b.attributes.overall}", fontSize = 11.sp, color = BroadcastGold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isFulltime) {
                        OutlinedButton(
                            onClick = onToggleTactics,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(if (showTactics) "ESTATÍSTICAS" else "TÁTICA / SUBS", fontSize = 12.sp)
                        }
                    }

                    Button(
                        onClick = {
                            when {
                                isFulltime -> onExitMatch()
                                isHalftime -> onStartSecondHalf()
                                else -> onResume()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = StadiumObsidian),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("match_overlay_primary_btn")
                    ) {
                        Text(
                            text = when {
                                isFulltime -> "FINALIZAR"
                                isHalftime -> "2º TEMPO"
                                else -> "CONTINUAR"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (!isFulltime) {
                        TextButton(
                            onClick = onExitMatch,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("SAIR", color = BroadcastCrimson)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCompareRow(label: String, homeVal: String, awayVal: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(homeVal, style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.width(74.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        Text(awayVal, style = MaterialTheme.typography.labelLarge, color = Color.White, textAlign = TextAlign.End, modifier = Modifier.width(74.dp))
    }
}
