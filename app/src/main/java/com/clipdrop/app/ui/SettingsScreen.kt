package com.clipdrop.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clipdrop.app.data.Quality
import com.clipdrop.app.data.ThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val c = LocalClip.current
    val s by vm.settings.collectAsState()
    var confirmHistory by remember { mutableStateOf(false) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Ajustes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        Group("APARIENCIA") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { SelectChip(it.label, s.theme == it, { vm.setTheme(it) }) }
            }
        }
        Group("DESCARGAS") {
            Text("Calidad predeterminada", fontWeight = FontWeight.Medium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Quality.entries.forEach { SelectChip(it.label, s.quality == it, { vm.setDefaultQuality(it) }) }
            }
            SwitchRow("Solo descargar con Wi-Fi", "Ahorra datos móviles", s.wifiOnly, vm::setWifiOnly)
            SwitchRow("Copiar a la galería automáticamente", "Movies/ClipDrop o Music/ClipDrop (MediaStore)", s.autoSaveGallery, vm::setAutoSave)
            SwitchRow("Descarga directa al compartir", "Al compartir un enlace a ClipDrop, descarga en segundo plano y abre la Cola", s.directShare, vm::setDirectShare)
            SwitchRow("Detectar enlace copiado", "Sugiere el enlace del portapapeles al abrir la app", s.detectClipboard, vm::setDetectClipboard)
            Text(
                "Carpeta de destino: almacenamiento de la app (Android/data/com.clipdrop.app/files/ClipDrop). " +
                    "Usa «Guardar en galería» o el interruptor de arriba para copiarlos a Movies / Music.",
                color = c.textSecondary, style = MaterialTheme.typography.bodySmall,
            )
        }
        Group("MOTOR") {
            Text(
                "yt-dlp" + if (vm.engineVersion.isNotBlank()) " · ${vm.engineVersion}" else "",
                fontWeight = FontWeight.Medium,
            )
            Text("Actualízalo si alguna plataforma deja de funcionar.", color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(vm::updateEngine, enabled = !vm.updating, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                if (vm.updating) CircularProgressIndicator(Modifier.size(18.dp), color = c.accent, strokeWidth = 2.dp)
                else Text("Actualizar motor yt-dlp", color = c.accent)
            }
        }
        Group("DATOS") {
            OutlinedButton(vm::clearCache, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Limpiar caché", color = c.text)
            }
            OutlinedButton({ confirmHistory = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Borrar historial y archivos", color = c.text)
            }
        }
        Text("ClipDrop 1.0 · Sin anuncios, sin rastreadores", color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
    }

    if (confirmHistory) AlertDialog(
        onDismissRequest = { confirmHistory = false },
        title = { Text("Borrar historial") },
        text = { Text("Se eliminarán todas las descargas guardadas y sus archivos.") },
        confirmButton = { TextButton({ confirmHistory = false; vm.clearHistory() }) { Text("Borrar", color = c.accent) } },
        dismissButton = { TextButton({ confirmHistory = false }) { Text("Cancelar", color = c.textSecondary) } },
    )
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    ClipCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(title)
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalClip.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(sub, color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked, onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = androidx.compose.ui.graphics.Color.White, checkedTrackColor = c.accent,
                uncheckedThumbColor = c.textSecondary, uncheckedTrackColor = c.card, uncheckedBorderColor = c.border,
            ),
        )
    }
}
