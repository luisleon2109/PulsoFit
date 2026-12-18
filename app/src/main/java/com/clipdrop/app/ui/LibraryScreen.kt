package com.clipdrop.app.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.clipdrop.app.data.DescargaItem
import com.clipdrop.app.util.Files
import java.io.File

@Composable
fun LibraryScreen(vm: MainViewModel) {
    val c = LocalClip.current
    val ctx = LocalContext.current
    val items by vm.items.collectAsState()
    val settings by vm.settings.collectAsState()
    var type by remember { mutableStateOf("todo") }
    var plat by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf<DescargaItem?>(null) }

    val platforms = items.map { it.plataforma }.distinct().sorted()
    val filtered = items.filter {
        (type == "todo" || it.tipo == type) && (plat == null || it.plataforma == plat)
    }

    Column(Modifier.fillMaxSize().padding(top = 16.dp)) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Descargas", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton({ vm.setGrid(!settings.gridView) }) {
                Icon(if (settings.gridView) Icons.Default.ViewList else Icons.Default.GridView, "Cambiar vista", tint = c.text)
            }
        }
        LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { SelectChip("Todo", type == "todo", { type = "todo" }) }
            item { SelectChip("Videos", type == "video", { type = "video" }) }
            item { SelectChip("Audio", type == "audio", { type = "audio" }) }
        }
        if (platforms.isNotEmpty()) {
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { SelectChip("Todas", plat == null, { plat = null }) }
                items(platforms) { p -> SelectChip(p, plat == p, { plat = if (plat == p) null else p }) }
            }
        }

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Aún no hay descargas", color = c.textSecondary)
            }
        } else if (settings.gridView) {
            LazyVerticalGrid(
                GridCells.Adaptive(160.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                gridItems(filtered, key = { it.id }) { GridCard(it, vm) { playing = it } }
            }
        } else {
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(filtered, key = { it.id }) { ListCard(it, vm) { playing = it } }
            }
        }
    }
    playing?.let { PlayerDialog(it) { playing = null } }
}

@Composable
private fun Thumb(item: DescargaItem, modifier: Modifier) {
    val c = LocalClip.current
    val ctx = LocalContext.current
    val file = File(item.rutaArchivo)
    Box(modifier.background(c.border), contentAlignment = Alignment.Center) {
        if (item.tipo == "video" && file.exists()) {
            AsyncImage(
                model = coil3.request.ImageRequest.Builder(ctx).data(file).build(),
                contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            )
        } else if (item.miniaturaUrl.isNotBlank()) {
            AsyncImage(item.miniaturaUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        if (item.tipo == "audio") Icon(Icons.Default.MusicNote, null, tint = c.accent, modifier = Modifier.size(32.dp))
        else Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(32.dp))
    }
}

private fun meta(item: DescargaItem): String =
    listOf(item.plataforma, item.calidad, formatSize(item.tamanoBytes), formatDuration(item.duracionSegundos))
        .filter { it.isNotBlank() }.joinToString(" · ")

@Composable
private fun GridCard(item: DescargaItem, vm: MainViewModel, onPlay: () -> Unit) {
    val c = LocalClip.current
    ClipCard(Modifier.fillMaxWidth().clickable(onClick = onPlay)) {
        Column {
            Thumb(item, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                    Text(meta(item), color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                }
                ItemMenu(item, vm, onPlay)
            }
        }
    }
}

@Composable
private fun ListCard(item: DescargaItem, vm: MainViewModel, onPlay: () -> Unit) {
    val c = LocalClip.current
    ClipCard(Modifier.fillMaxWidth().clickable(onClick = onPlay)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(item, Modifier.width(110.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(item.titulo, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text(meta(item), color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
            }
            ItemMenu(item, vm, onPlay)
        }
    }
}

@Composable
private fun ItemMenu(item: DescargaItem, vm: MainViewModel, onPlay: () -> Unit) {
    val ctx = LocalContext.current
    val c = LocalClip.current
    var open by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val exists = File(item.rutaArchivo).exists()
    Box {
        IconButton({ open = true }) { Icon(Icons.Default.MoreVert, "Opciones", tint = c.textSecondary) }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text("Reproducir") }, { open = false; onPlay() }, enabled = exists)
            DropdownMenuItem({ Text("Compartir") }, { open = false; Files.share(ctx, item) }, enabled = exists)
            DropdownMenuItem({ Text("Abrir con otra app") }, { open = false; runCatching { Files.openExternal(ctx, item) } }, enabled = exists)
            DropdownMenuItem({ Text("Guardar en galería") }, { open = false; vm.saveToGallery(item) }, enabled = exists)
            DropdownMenuItem({ Text("Eliminar", color = c.accent) }, { open = false; confirm = true })
        }
    }
    if (confirm) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Eliminar") },
        text = { Text("Se borrará «${item.titulo}» del dispositivo.") },
        confirmButton = { androidx.compose.material3.TextButton({ confirm = false; vm.delete(item) }) { Text("Eliminar", color = c.accent) } },
        dismissButton = { androidx.compose.material3.TextButton({ confirm = false }) { Text("Cancelar", color = c.textSecondary) } },
    )
}

@Composable
private fun PlayerDialog(item: DescargaItem, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(item.rutaArchivo))))
            prepare(); playWhenReady = true
        }
    }
    DisposableEffect(Unit) { onDispose { player.release() } }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                factory = { PlayerView(it).apply { this.player = player; if (item.tipo == "audio") controllerShowTimeoutMs = 0 } },
                modifier = Modifier.fillMaxSize(),
            )
            if (item.tipo == "audio") Icon(
                Icons.Default.MusicNote, null, tint = LocalClip.current.accent,
                modifier = Modifier.align(Alignment.Center).size(96.dp),
            )
            Text(
                item.titulo, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 40.dp, end = 64.dp),
            )
            IconButton(onClose, Modifier.align(Alignment.TopEnd).padding(top = 28.dp)) {
                Icon(Icons.Default.Close, "Cerrar", tint = Color.White)
            }
        }
    }
}
