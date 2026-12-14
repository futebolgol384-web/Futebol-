package com.example.ui.menus

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.career.ManagerCareerState
import com.example.career.PlayerCareerState
import com.example.ui.theme.*
import com.example.viewmodel.AppScreen

@Composable
fun MainMenuScreen(
    playerCareer: PlayerCareerState?,
    managerCareer: ManagerCareerState?,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(StadiumObsidian, StadiumNavy, Color(0xFF0A1D19))
                )
            )
    ) {
        // Stadium pitch & floodlight background graphic
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ElectricLime.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(w * 0.78f, h * 0.25f),
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = Offset(w * 0.78f, h * 0.25f)
            )
            drawCircle(
                color = Color(0x16FFFFFF),
                radius = minOf(w, h) * 0.34f,
                center = Offset(w * 0.5f, h * 0.5f),
                style = Stroke(width = 3f)
            )
            drawLine(
                color = Color(0x16FFFFFF),
                start = Offset(w * 0.5f, 0f),
                end = Offset(w * 0.5f, h),
                strokeWidth = 3f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Console Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ElectricLime)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("EA FC DEPTH • STICKMAN EDITION", style = MaterialTheme.typography.labelSmall, color = StadiumObsidian)
                    }
                    Text(
                        text = "VNX SOCCER ULTIMATE",
                        style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 1.4.sp),
                        color = Color.White
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("OFFLINE READY", style = MaterialTheme.typography.labelSmall, color = BroadcastCyan)
                    IconButton(
                        onClick = { onNavigate(AppScreen.SETTINGS) },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StadiumCard)
                            .border(1.dp, StadiumBorder, RoundedCornerShape(12.dp))
                            .testTag("menu_settings_btn")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Configurações", tint = Color.White)
                    }
                }
            }

            // Landscape Two-Column Console Grid
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Left Featured Hero Card: Quick Match
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF19452A), Color(0xFF0E2538))
                            )
                        )
                        .border(2.dp, ElectricLime, RoundedCornerShape(18.dp))
                        .clickable { onNavigate(AppScreen.QUICK_MATCH_SETUP) }
                        .padding(20.dp)
                        .testTag("menu_quick_match_btn")
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ElectricLime.copy(alpha = 0.2f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text("JOGO RÁPIDO 11v11", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                            }
                            Text("PARTIDA RÁPIDA", style = MaterialTheme.typography.displayLarge.copy(fontSize = 30.sp), color = Color.White)
                            Text(
                                "Partidas em tempo real a 60 FPS com câmera aérea inclinada, formações táticas, replays de gol e física independente da bola.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE2E8F0)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ESCOLHER CLUBES & ESTÁDIO", style = MaterialTheme.typography.labelLarge, color = ElectricLime)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ElectricLime)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Jogar", tint = StadiumObsidian, modifier = Modifier.size(30.dp))
                            }
                        }
                    }
                }

                // Right 2x2 Mode Matrix
                Column(
                    modifier = Modifier
                        .weight(1.4f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MenuModeCard(
                            title = "CARREIRA JOGADOR",
                            subtitle = if (playerCareer != null) {
                                "${playerCareer.player.name} • OVR ${playerCareer.player.attributes.overall}"
                            } else {
                                "Crie seu craque, treine e assine contratos"
                            },
                            icon = Icons.Filled.Person,
                            accent = BroadcastCyan,
                            onClick = { onNavigate(AppScreen.PLAYER_CAREER) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("menu_player_career_btn")
                        )
                        MenuModeCard(
                            title = "CARREIRA TÉCNICO",
                            subtitle = if (managerCareer != null) {
                                "Temp. ${managerCareer.seasonNumber} • Rodada ${managerCareer.currentRound}"
                            } else {
                                "Táticas, elenco, mercado, empréstimos e base"
                            },
                            icon = Icons.Filled.Shield,
                            accent = BroadcastGold,
                            onClick = { onNavigate(AppScreen.MANAGER_CAREER) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("menu_manager_career_btn")
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MenuModeCard(
                            title = "COPAS & TORNEIOS",
                            subtitle = "Champions Crown, Libertadores, Mundial e Seleções",
                            icon = Icons.Filled.EmojiEvents,
                            accent = ElectricLime,
                            onClick = { onNavigate(AppScreen.TOURNAMENTS) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("menu_tournaments_btn")
                        )
                        MenuModeCard(
                            title = "CONTROLES & TELA",
                            subtitle = "Analógico, botões, transparência, zoom e nível IA",
                            icon = Icons.Filled.Tune,
                            accent = BroadcastOrange,
                            onClick = { onNavigate(AppScreen.SETTINGS) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("menu_controls_btn")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(StadiumCard)
            .border(1.dp, StadiumBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = Color.White)
        }
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 2)
    }
}
