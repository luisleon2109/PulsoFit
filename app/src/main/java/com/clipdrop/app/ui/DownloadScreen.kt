package com.clipdrop.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.clipdrop.app.data.Platform
import com.clipdrop.app.data.Quality

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadScreen(vm: MainViewModel, onQueued: () -> Unit) {
    val c = LocalClip.current
    val analysis = vm.analysis
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            buildAnnotatedString {
                append("Clip")
                withStyle(SpanStyle(color = c.accent)) { append("Drop") }
            },
            style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
        )
        Text("Pega un enlace de YouTube, TikTok, Instagram, Facebook o X.", color = c.textSecondary)

        vm.clipboardSuggestion?.let { link ->
            ClipCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Enlace copiado detectado", color = c.accent, style = MaterialTheme.typography.labelMedium)
                        Text(link, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = vm::useSuggestion) { Text("Usar", color = c.accent) }
                    TextButton(onClick = vm::dismissSuggestion) { Text("Ignorar", color = c.textSecondary) }
                }
            }
        }

        ClipCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("ENLACE", Modifier.weight(1f))
                    if (vm.url.isNotBlank()) PlatformBadge(vm.platform)
                }
                OutlinedTextField(
                    value = vm.url, onValueChange = vm::updateUrl, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("https://…", color = c.textSecondary) },
                    singleLine = true, shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent, unfocusedBorderColor = c.border,
                        cursorColor = c.accent, focusedTextColor = c.text, unfocusedTextColor = c.text,
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = vm::paste, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.ContentPaste, null, Modifier.size(18.dp), tint = c.text)
                        Spacer(Modifier.size(6.dp)); Text("Pegar", color = c.text)
                    }
                    OutlinedButton(onClick = { vm.updateUrl("") }, enabled = vm.url.isNotEmpty(), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.Close, null, Modifier.size(18.dp), tint = c.text)
                        Spacer(Modifier.size(6.dp)); Text("Limpiar", color = c.text)
                    }
                }
                Button(
                    onClick = vm::analyze, enabled = vm.url.isNotBlank() && analysis !is Analysis.Loading,
                    modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = androidx.compose.ui.graphics.Color.White),
                ) {
                    if (analysis is Analysis.Loading) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = androidx.compose.ui.graphics.Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Search, null, Modifier.size(20.dp)); Spacer(Modifier.size(8.dp))
                        Text("Analizar", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (analysis is Analysis.Error) {
            Text(analysis.msg, color = c.accent, style = MaterialTheme.typography.bodyMedium)
        }

        if (analysis is Analysis.Ok) {
            val info = analysis.info
            ClipCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (info.thumbnail.isNotBlank()) {
                        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))) {
                            AsyncImage(info.thumbnail, null, Modifier.fillMaxWidth(), contentScale = ContentScale.Crop)
                            val d = formatDuration(info.duration)
                            if (d.isNotEmpty()) Text(
                                d, color = androidx.compose.ui.graphics.Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .androidxBg().padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(info.title, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (info.uploader.isNotBlank()) Text(info.uploader, color = c.textSecondary, style = MaterialTheme.typography.bodySmall)

                    SectionTitle("FORMATO Y CALIDAD")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Quality.entries.forEach { q ->
                            SelectChip(q.label, vm.quality == q, { vm.quality = q })
                        }
                    }
                    Button(
                        onClick = { if (vm.download()) onQueued() },
                        modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = androidx.compose.ui.graphics.Color.White),
                    ) {
                        Icon(Icons.Default.Download, null, Modifier.size(20.dp)); Spacer(Modifier.size(8.dp))
                        Text("Descargar", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private fun Modifier.androidxBg(): Modifier =
    this.then(Modifier.background(androidx.compose.ui.graphics.Color(0xB3000000)))
