package com.example.ui.menus

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ScreenTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StadiumCard)
                    .border(1.dp, StadiumBorder, RoundedCornerShape(12.dp))
                    .testTag("back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = Color.White
                )
            }
            Column {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = ElectricLime)
                }
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun ClubCrestBadge(
    crest: CrestDesign,
    shortName: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val primary = Color(crest.primaryArgb)
            val secondary = Color(crest.secondaryArgb)
            val accent = Color(crest.accentArgb)

            when (crest.shape) {
                CrestShape.SHIELD -> {
                    val path = Path().apply {
                        moveTo(w * 0.14f, h * 0.10f)
                        lineTo(w * 0.86f, h * 0.10f)
                        lineTo(w * 0.86f, h * 0.56f)
                        lineTo(w * 0.50f, h * 0.92f)
                        lineTo(w * 0.14f, h * 0.56f)
                        close()
                    }
                    drawPath(path, primary)
                    drawPath(path, secondary, style = Stroke(width = w * 0.07f))
                }
                CrestShape.CIRCLE -> {
                    drawCircle(primary, radius = w * 0.43f, center = Offset(w / 2f, h / 2f))
                    drawCircle(secondary, radius = w * 0.43f, center = Offset(w / 2f, h / 2f), style = Stroke(width = w * 0.07f))
                }
                CrestShape.DIAMOND -> {
                    val path = Path().apply {
                        moveTo(w * 0.5f, h * 0.08f)
                        lineTo(w * 0.90f, h * 0.5f)
                        lineTo(w * 0.5f, h * 0.92f)
                        lineTo(w * 0.10f, h * 0.5f)
                        close()
                    }
                    drawPath(path, primary)
                    drawPath(path, secondary, style = Stroke(width = w * 0.07f))
                }
            }

            // Inner accent star/emblem dot
            val starPts = 5
            val rOuter = w * 0.14f
            val rInner = w * 0.06f
            val cx = w * 0.5f
            val cy = h * 0.28f
            val star = Path()
            for (i in 0 until starPts * 2) {
                val r = if (i % 2 == 0) rOuter else rInner
                val a = (i * PI / starPts - PI / 2).toFloat()
                val px = cx + cos(a) * r
                val py = cy + sin(a) * r
                if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
            }
            star.close()
            drawPath(star, accent)
        }
        Text(
            text = shortName,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = (size.value * 0.22f).sp, fontWeight = FontWeight.Bold),
            color = if (crest.primaryArgb == 0xFFF8FAFC || crest.primaryArgb == 0xFFFFFFFF || crest.primaryArgb == 0xFFFACC15) Color(0xFF0F172A) else Color.White,
            modifier = Modifier.padding(top = size * 0.18f)
        )
    }
}

@Composable
fun KitPreviewJersey(
    kit: KitDesign,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val torso = Path().apply {
            moveTo(w * 0.28f, h * 0.12f)
            lineTo(w * 0.72f, h * 0.12f)
            lineTo(w * 0.92f, h * 0.34f)
            lineTo(w * 0.78f, h * 0.48f)
            lineTo(w * 0.72f, h * 0.40f)
            lineTo(w * 0.72f, h * 0.88f)
            lineTo(w * 0.28f, h * 0.88f)
            lineTo(w * 0.28f, h * 0.40f)
            lineTo(w * 0.22f, h * 0.48f)
            lineTo(w * 0.08f, h * 0.34f)
            close()
        }
        drawPath(torso, kit.primaryColor)
        when (kit.pattern) {
            KitPattern.VERTICAL_STRIPES -> {
                drawRect(kit.secondaryColor, topLeft = Offset(w * 0.42f, h * 0.14f), size = Size(w * 0.16f, h * 0.72f))
            }
            KitPattern.HOOPS -> {
                drawRect(kit.secondaryColor, topLeft = Offset(w * 0.28f, h * 0.44f), size = Size(w * 0.44f, h * 0.16f))
            }
            KitPattern.SASH -> {
                drawLine(kit.secondaryColor, Offset(w * 0.28f, h * 0.16f), Offset(w * 0.72f, h * 0.84f), strokeWidth = w * 0.14f)
            }
            KitPattern.SOLID -> Unit
        }
        drawPath(torso, Color(0x88FFFFFF), style = Stroke(width = 1.6f))
    }
}

@Composable
fun RatingBadge(ovr: Int, modifier: Modifier = Modifier) {
    val bg = when {
        ovr >= 85 -> BroadcastGold
        ovr >= 78 -> ElectricLime
        ovr >= 70 -> BroadcastCyan
        else -> StadiumElevated
    }
    val fg = if (ovr >= 70) StadiumObsidian else Color.White
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = "$ovr",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = fg
        )
    }
}

@Composable
fun FormationPitchMini(formation: Formation, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF14532D))
            .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(10.dp))
    ) {
        val w = size.width
        val h = size.height
        drawLine(Color(0x44FFFFFF), Offset(w / 2f, 0f), Offset(w / 2f, h), strokeWidth = 1.5f)
        drawCircle(Color(0x44FFFFFF), radius = h * 0.18f, center = Offset(w / 2f, h / 2f), style = Stroke(1.5f))
        for (slot in formation.slots) {
            val px = slot.baseX * w
            val py = slot.baseY * h
            drawCircle(
                color = if (slot.role == PositionRole.GK) BroadcastGold else ElectricLime,
                radius = 6f,
                center = Offset(px, py)
            )
            drawCircle(Color(0xFF0B132B), radius = 6f, center = Offset(px, py), style = Stroke(1.2f))
        }
    }
}
