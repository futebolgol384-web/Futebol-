package com.example.ui.menus

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.career.ManagerCareerState
import com.example.career.PlayerCareerState
import com.example.engine.MatchMode
import com.example.ui.theme.*
import com.example.viewmodel.AppScreen

@Composable
fun MainMenuScreen(
    playerCareer: PlayerCareerState?,
    managerCareer: ManagerCareerState?,
    soundEnabled: Boolean,
    goldTrophies: Int = 0,
    silverTrophies: Int = 0,
    bronzeTrophies: Int = 0,
    onToggleSound: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onOpenQuickSetup: (MatchMode) -> Unit,
    onStartTraining: () -> Unit,
    onStartBeach: () -> Unit,
    onStartStreet: () -> Unit,
    onStartShootout: () -> Unit,
    onStartGoldenGoal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val menuBackdrop = remember {
        try {
            context.assets.open("stickman2014/ui/MenuStart-hd.jpg").use {
                BitmapFactory.decodeStream(it)?.asImageBitmap()
            }
        } catch (_: Throwable) {
            null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(StadiumObsidian, StadiumNavy, Color(0xFF0A1D19))
                )
            )
    ) {
        if (menuBackdrop != null) {
            Image(
                bitmap = menuBackdrop,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.20f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xCC060B18), Color(0xAA0A1628), Color(0xD8060B18))
                        )
                    )
            )
        }

        // Stadium pitch & floodlight background graphic
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ElectricLime.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(w * 0.78f, h * 0.25f),
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = Offset(w * 0.78f, h * 0.25f)
            )
            drawCircle(
                color = Color(0x14FFFFFF),
                radius = minOf(w, h) * 0.34f,
                center = Offset(w * 0.5f, h * 0.5f),
                style = Stroke(width = 3f)
            )
            drawLine(
                color = Color(0x14FFFFFF),
                start = Offset(w * 0.5f, 0f),
                end = Offset(w * 0.5f, h),
                strokeWidth = 3f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Console Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ElectricLime)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("STICKMAN EVOLUTION", style = MaterialTheme.typography.labelSmall, color = StadiumObsidian)
                    }
                    Text(
                        text = "VNX SOCCER",
                        style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 1.4.sp),
                        color = Color.White
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (goldTrophies + silverTrophies + bronzeTrophies > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(StadiumCard)
                                .border(1.dp, BroadcastGold.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = "Troféus", tint = BroadcastGold, modifier = Modifier.size(16.dp))
                            Text(
                                text = "O:$goldTrophies P:$silverTrophies B:$bronzeTrophies",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StadiumCard)
                            .border(1.dp, StadiumBorder, RoundedCornerShape(12.dp))
                            .testTag("menu_audio_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = if (soundEnabled) "Silenciar áudio" else "Ativar áudio",
                            tint = if (soundEnabled) ElectricLime else TextSecondary
                        )
                    }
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
                    .padding(top = 8.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left Featured Hero Card: Quick Match & Friendly
                Box(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF19452A), Color(0xFF0E2538))
                            )
                        )
                        .border(2.dp, ElectricLime, RoundedCornerShape(18.dp))
                        .clickable { onOpenQuickSetup(MatchMode.STANDARD) }
                        .padding(14.dp)
                        .testTag("menu_quick_match_btn")
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ElectricLime.copy(alpha = 0.22f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text("EA FC TÁTICO • 2014 CLASSICS", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                            }
                            Text(
                                "PARTIDA RÁPIDA",
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 24.sp),
                                color = Color.White
                            )
                            Text(
                                "11v11 a 60 FPS com gramados 2014, linhas de passe inteligentes e modos clássicos.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE2E8F0),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onStartGoldenGoal,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .testTag("menu_golden_goal_btn")
                                ) {
                                    Text("GOL DE OURO", fontSize = 11.sp, color = BroadcastGold, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onStartShootout,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .testTag("menu_shootout_btn")
                                ) {
                                    Text("PÊNALTIS", fontSize = 11.sp, color = BroadcastCyan, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onOpenQuickSetup(MatchMode.STANDARD) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = StadiumObsidian),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("JOGAR", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onOpenQuickSetup(MatchMode.FRIENDLY) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("menu_friendly_btn")
                                ) {
                                    Text("AMISTOSO", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Right 3x2 Mode Matrix covering all modes cleanly
                Column(
                    modifier = Modifier
                        .weight(1.45f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MenuModeCard(
                            title = "CARREIRA JOGADOR",
                            subtitle = if (playerCareer != null) {
                                "${playerCareer.player.name} • OVR ${playerCareer.player.attributes.overall}"
                            } else {
                                "Crie seu craque, treine e evolua"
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
                                "Táticas, mercado, empréstimos e base"
                            },
                            icon = Icons.Filled.Shield,
                            accent = BroadcastGold,
                            onClick = { onNavigate(AppScreen.MANAGER_CAREER) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("menu_manager_career_btn")
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MenuModeCard(
                            title = "COPAS & LIGAS",
                            subtitle = "Torneios, Campeonatos e Seleções",
                            icon = Icons.Filled.EmojiEvents,
                            accent = ElectricLime,
                            onClick = { onNavigate(AppScreen.TOURNAMENTS) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("menu_tournaments_btn")
                        )
                        MenuModeCard(
                            title = "TREINAMENTO",
                            subtitle = "Ataque livre, faltas e pênaltis",
                            icon = Icons.Filled.SportsSoccer,
                            accent = BroadcastCyan,
                            onClick = onStartTraining,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("menu_training_btn")
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MenuModeCard(
                            title = "BEACH SOCCER",
                            subtitle = "Areia 5v5 e futebol rápido",
                            icon = Icons.Filled.WbSunny,
                            accent = BroadcastGold,
                            onClick = onStartBeach,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("menu_beach_btn")
                        )
                        MenuModeCard(
                            title = "STREET SOCCER",
                            subtitle = "Quadra 5v5 com paredes de rebote",
                            icon = Icons.Filled.Bolt,
                            accent = BroadcastOrange,
                            onClick = onStartStreet,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("menu_street_btn")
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
            .clip(RoundedCornerShape(14.dp))
            .background(StadiumCard)
            .border(1.dp, StadiumBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
