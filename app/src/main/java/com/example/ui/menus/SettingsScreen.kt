package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.unit.dp
import com.example.model.ControlMode
import com.example.model.ControlSettings
import com.example.model.Difficulty
import com.example.model.MatchSettings
import com.example.ui.theme.*

@Composable
fun SettingsScreen(
    controlSettings: ControlSettings,
    matchSettings: MatchSettings,
    onUpdateControls: (ControlSettings) -> Unit,
    onUpdateMatch: (MatchSettings) -> Unit,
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
        ScreenTopBar(title = "CONFIGURAÇÕES", subtitle = "Controles mobile, câmera e regras", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Gameplay & Camera Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StadiumCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("JOGABILIDADE & CÂMERA", style = MaterialTheme.typography.titleMedium, color = ElectricLime)

                Text("Dificuldade da IA: ${matchSettings.difficulty.label}", color = Color.White)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Difficulty.entries) { diff ->
                        FilterChip(
                            selected = matchSettings.difficulty == diff,
                            onClick = { onUpdateMatch(matchSettings.copy(difficulty = diff)) },
                            label = { Text(diff.label) }
                        )
                    }
                }

                Text("Duração de cada tempo: ${matchSettings.halfDurationSeconds / 60}m ${matchSettings.halfDurationSeconds % 60}s", color = Color.White)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(90, 120, 180, 240)) { sec ->
                        FilterChip(
                            selected = matchSettings.halfDurationSeconds == sec,
                            onClick = { onUpdateMatch(matchSettings.copy(halfDurationSeconds = sec)) },
                            label = { Text("${sec / 60}m${if (sec % 60 > 0) "30" else ""}") }
                        )
                    }
                }

                Text("Zoom da Câmera: ${"%.2f".format(matchSettings.cameraZoom)}x", color = Color.White)
                Slider(
                    value = matchSettings.cameraZoom,
                    onValueChange = { onUpdateMatch(matchSettings.copy(cameraZoom = it)) },
                    valueRange = 0.75f..1.35f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Exibir Radar Tático (Minimapa)", color = Color.White)
                    Switch(
                        checked = matchSettings.showMinimap,
                        onCheckedChange = { onUpdateMatch(matchSettings.copy(showMinimap = it)) }
                    )
                }
            }

            // Touch Controls Customization Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StadiumCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("CONTROLES MOBILE", style = MaterialTheme.typography.titleMedium, color = BroadcastCyan)
                    TextButton(onClick = { onUpdateControls(ControlSettings()) }) {
                        Text("RESTAURAR PADRÃO", color = BroadcastGold)
                    }
                }

                Text("Modo de Controle (Stickman 2014): ${controlSettings.controlMode.label}", color = Color.White)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ControlMode.entries) { mode ->
                        FilterChip(
                            selected = controlSettings.controlMode == mode,
                            onClick = { onUpdateControls(controlSettings.copy(controlMode = mode)) },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Text("Tamanho do Analógico: ${(controlSettings.analogScale * 100).toInt()}%", color = Color.White)
                Slider(
                    value = controlSettings.analogScale,
                    onValueChange = { onUpdateControls(controlSettings.copy(analogScale = it)) },
                    valueRange = 0.75f..1.35f
                )

                Text("Tamanho dos Botões: ${(controlSettings.buttonsScale * 100).toInt()}%", color = Color.White)
                Slider(
                    value = controlSettings.buttonsScale,
                    onValueChange = { onUpdateControls(controlSettings.copy(buttonsScale = it)) },
                    valueRange = 0.75f..1.35f
                )

                Text("Transparência dos Controles: ${(controlSettings.opacity * 100).toInt()}%", color = Color.White)
                Slider(
                    value = controlSettings.opacity,
                    onValueChange = { onUpdateControls(controlSettings.copy(opacity = it)) },
                    valueRange = 0.35f..1.0f
                )

                Text("Posição Analógico (Horizontal): ${controlSettings.analogOffsetX.toInt()}dp", color = Color.White)
                Slider(
                    value = controlSettings.analogOffsetX,
                    onValueChange = { onUpdateControls(controlSettings.copy(analogOffsetX = it)) },
                    valueRange = -12f..60f
                )

                Text("Posição Botões (Vertical): ${controlSettings.buttonsOffsetY.toInt()}dp", color = Color.White)
                Slider(
                    value = controlSettings.buttonsOffsetY,
                    onValueChange = { onUpdateControls(controlSettings.copy(buttonsOffsetY = it)) },
                    valueRange = -50f..10f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Troca automática em bolas aéreas", color = Color.White)
                    Switch(
                        checked = matchSettings.autoSwitchOnAirBalls,
                        onCheckedChange = { onUpdateMatch(matchSettings.copy(autoSwitchOnAirBalls = it)) }
                    )
                }
            }

            // Audio & Ambience Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StadiumCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ÁUDIO & TORCIDA (2014)", style = MaterialTheme.typography.titleMedium, color = BroadcastGold)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Efeitos sonoros (chute, apito, rede)", color = Color.White)
                    Switch(
                        checked = matchSettings.soundEnabled,
                        onCheckedChange = { onUpdateMatch(matchSettings.copy(soundEnabled = it)) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Música de menu & torcida no estádio", color = Color.White)
                    Switch(
                        checked = matchSettings.musicEnabled,
                        onCheckedChange = { onUpdateMatch(matchSettings.copy(musicEnabled = it)) }
                    )
                }

                Text("Volume geral: ${(matchSettings.sfxVolume * 100).toInt()}%", color = Color.White)
                Slider(
                    value = matchSettings.sfxVolume,
                    onValueChange = { onUpdateMatch(matchSettings.copy(sfxVolume = it)) },
                    valueRange = 0f..1f
                )
            }
        }
    }
}
