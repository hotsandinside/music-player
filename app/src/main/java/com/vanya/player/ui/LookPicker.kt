package com.vanya.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Карточка «Оформление» с тремя миниатюрами тем. */
@Composable
fun LookPicker() {
    val current by LookState.current
    Panel(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text("Оформление", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LookId.entries.forEach { id ->
                    LookTile(id, selected = id == current, modifier = Modifier.weight(1f)) { LookState.set(id) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                current.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private class Swatch(
    val bg: Brush,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val art: Color,
)

private fun swatch(id: LookId, dark: Boolean): Swatch = when (id) {
    LookId.IVORY -> if (dark) {
        Swatch(Brush.verticalGradient(listOf(Color(0xFF15120F), Color(0xFF15120F))), Color(0xFFEDE4D3), Color(0xFF7B7064), Color(0xFFE0A082), Color(0xFF322C24))
    } else {
        Swatch(Brush.verticalGradient(listOf(Color(0xFFF7F2E8), Color(0xFFF7F2E8))), Color(0xFF1C1915), Color(0xFF9A8F82), Color(0xFF8C3B22), Color(0xFFE3DAC6))
    }
    LookId.GLASS -> Swatch(
        Brush.linearGradient(listOf(Color(0xFF2B2A5A), Color(0xFF0A0A10), Color(0xFF4A1F3A))),
        Color.White, Color.White.copy(alpha = 0.55f), Color.White, Color.White.copy(alpha = 0.18f),
    )
    LookId.EXPRESSIVE -> if (dark) {
        Swatch(Brush.verticalGradient(listOf(Color(0xFF1C1B22), Color(0xFF141218))), Color(0xFFE6E1E9), Color(0xFF938F99), Color(0xFFCFBCFF), Color(0xFF4F378B))
    } else {
        Swatch(Brush.verticalGradient(listOf(Color(0xFFF3EDF7), Color(0xFFFDF7FF))), Color(0xFF1D1B20), Color(0xFF79747E), Color(0xFF6750A4), Color(0xFFEADDFF))
    }
}

@Composable
private fun LookTile(id: LookId, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val sw = swatch(id, dark)
    val look = Look.of(id)
    val tileShape = RoundedCornerShape(if (look.editorial) 12.dp else 20.dp)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.74f)
                .clip(tileShape)
                .background(sw.bg)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) cs.primary else cs.outlineVariant,
                    shape = tileShape,
                )
                .clickable(onClick = onClick)
                .padding(10.dp),
        ) {
            Column {
                // Заголовок в шрифте темы.
                Text(
                    "Аа",
                    color = sw.ink,
                    fontSize = 22.sp,
                    fontFamily = when (id) {
                        LookId.IVORY -> Playfair
                        LookId.GLASS -> Manrope
                        LookId.EXPRESSIVE -> Unbounded
                    },
                    fontWeight = when (id) {
                        LookId.IVORY -> FontWeight.Normal
                        LookId.GLASS -> FontWeight.ExtraBold
                        LookId.EXPRESSIVE -> FontWeight.Bold
                    },
                )
                Spacer(Modifier.height(8.dp))
                repeat(2) { i ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                        Box(
                            Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(look.artCorner.coerceAtMost(6.dp)))
                                .background(sw.art),
                        )
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Box(
                                Modifier
                                    .height(4.dp)
                                    .fillMaxWidth(if (i == 0) 0.9f else 0.65f)
                                    .clip(CircleShape)
                                    .background(if (i == 0) sw.ink.copy(alpha = 0.85f) else sw.muted),
                            )
                            Spacer(Modifier.height(3.dp))
                            Box(
                                Modifier
                                    .height(3.dp)
                                    .fillMaxWidth(0.5f)
                                    .clip(CircleShape)
                                    .background(sw.muted),
                            )
                        }
                    }
                }
            }
            // Кнопка Play в стиле темы.
            val playShape = when (id) {
                LookId.EXPRESSIVE -> morphShape(0f)
                else -> CircleShape
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(if (id == LookId.EXPRESSIVE) 30.dp else 26.dp)
                    .clip(playShape)
                    .background(if (id == LookId.GLASS) Color.White.copy(alpha = 0.2f) else sw.accent)
                    .then(if (id == LookId.GLASS) Modifier.border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape) else Modifier),
            )
            if (id == LookId.IVORY) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(0.55f)
                        .height(1.dp)
                        .background(sw.accent),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = cs.primary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
            }
            Text(
                id.title,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) cs.primary else cs.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}
