package com.clipdrop.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clipdrop.app.data.Platform

@Composable
fun ClipCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = LocalClip.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = c.card,
        border = BorderStroke(1.dp, c.border),
        content = content,
    )
}

fun platformIcon(p: Platform): ImageVector = when (p) {
    Platform.YOUTUBE -> Icons.Default.PlayCircle
    Platform.TIKTOK -> Icons.Default.MusicNote
    Platform.INSTAGRAM -> Icons.Default.CameraAlt
    Platform.FACEBOOK -> Icons.Default.ThumbUp
    Platform.X -> Icons.Default.Tag
    Platform.OTHER -> Icons.Default.Link
}

/** Badge discreto de plataforma: icono + nombre, sin relleno. */
@Composable
fun PlatformBadge(p: Platform, modifier: Modifier = Modifier) {
    val c = LocalClip.current
    Row(
        modifier = modifier
            .border(1.dp, if (p == Platform.OTHER) c.border else c.accent.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            platformIcon(p), null, Modifier.padding(0.dp),
            tint = if (p == Platform.OTHER) c.textSecondary else c.accent,
        )
        Text(p.label, color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

/** Chip selector: borde y texto rojo cuando está seleccionado, nunca relleno. */
@Composable
fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalClip.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = c.card,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) c.accent else c.border),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            color = if (selected) c.accent else c.textSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier = modifier,
        style = MaterialTheme.typography.labelLarge,
        color = LocalClip.current.textSecondary,
    )
}

fun formatDuration(sec: Long): String {
    if (sec <= 0) return ""
    val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatSize(b: Long): String = when {
    b >= 1L shl 30 -> "%.1f GB".format(b / (1L shl 30).toDouble())
    b >= 1L shl 20 -> "%.1f MB".format(b / (1L shl 20).toDouble())
    b >= 1L shl 10 -> "%.0f KB".format(b / 1024.0)
    else -> "$b B"
}
