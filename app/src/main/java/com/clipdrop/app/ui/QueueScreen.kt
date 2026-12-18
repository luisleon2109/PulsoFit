package com.clipdrop.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clipdrop.app.download.DownloadTask
import com.clipdrop.app.download.TaskStatus

@Composable
fun QueueScreen(vm: MainViewModel) {
    val c = LocalClip.current
    val tasks by vm.tasks.collectAsState()
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cola", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (tasks.any { !it.active }) TextButton(onClick = vm::clearFinished) { Text("Limpiar finalizadas", color = c.accent) }
        }
        if (tasks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No hay descargas activas", color = c.textSecondary)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                items(tasks.reversed(), key = { it.id }) { TaskCard(it, vm) }
            }
        }
    }
}

@Composable
private fun TaskCard(t: DownloadTask, vm: MainViewModel) {
    val c = LocalClip.current
    ClipCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.titulo, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                PlatformBadge(t.plataforma, Modifier.padding(start = 8.dp))
            }
            val statusText = when (t.status) {
                TaskStatus.QUEUED -> "En cola"
                TaskStatus.RUNNING -> "Descargando · ${t.quality.label}"
                TaskStatus.DONE -> "Completada"
                TaskStatus.FAILED -> "Error: ${t.error ?: "desconocido"}"
                TaskStatus.CANCELED -> "Cancelada"
            }
            Text(statusText, color = if (t.status == TaskStatus.FAILED) c.accent else c.textSecondary, style = MaterialTheme.typography.bodySmall)
            if (t.active || t.status == TaskStatus.DONE) {
                val p = (t.progress / 100f).coerceIn(0f, 1f)
                if (t.status == TaskStatus.QUEUED || (t.status == TaskStatus.RUNNING && t.progress <= 0f))
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp), color = c.accent, trackColor = c.border)
                else
                    LinearProgressIndicator({ p }, Modifier.fillMaxWidth().height(4.dp), color = c.accent, trackColor = c.border)
                if (t.status == TaskStatus.RUNNING) {
                    val extra = listOf(t.speed, if (t.eta > 0) "${t.eta}s restantes" else "").filter { it.isNotBlank() }.joinToString(" · ")
                    Text("${t.progress.toInt().coerceIn(0, 100)}%" + if (extra.isNotEmpty()) " · $extra" else "", color = c.textSecondary, style = MaterialTheme.typography.labelMedium)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                when (t.status) {
                    TaskStatus.QUEUED, TaskStatus.RUNNING -> TextButton({ vm.cancel(t.id) }) { Text("Cancelar", color = c.accent) }
                    TaskStatus.FAILED, TaskStatus.CANCELED -> {
                        TextButton({ vm.removeTask(t.id) }) { Text("Quitar", color = c.textSecondary) }
                        TextButton({ vm.retry(t.id) }) { Text("Reintentar", color = c.accent) }
                    }
                    TaskStatus.DONE -> TextButton({ vm.removeTask(t.id) }) { Text("Quitar", color = c.textSecondary) }
                }
            }
        }
    }
}
