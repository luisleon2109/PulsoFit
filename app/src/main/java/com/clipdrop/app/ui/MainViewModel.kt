package com.clipdrop.app.ui

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clipdrop.app.data.AppDatabase
import com.clipdrop.app.data.DescargaItem
import com.clipdrop.app.data.LinkUtils
import com.clipdrop.app.data.Platform
import com.clipdrop.app.data.Quality
import com.clipdrop.app.data.Settings
import com.clipdrop.app.data.readable
import com.clipdrop.app.data.SettingsStore
import com.clipdrop.app.data.ThemeMode
import com.clipdrop.app.download.DownloadCenter
import com.clipdrop.app.download.DownloadTask
import com.clipdrop.app.download.Engine
import com.clipdrop.app.util.Files
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class MediaInfo(val title: String, val thumbnail: String, val duration: Long, val uploader: String)

sealed interface Analysis {
    data object Idle : Analysis
    data object Loading : Analysis
    data class Ok(val info: MediaInfo, val url: String) : Analysis
    data class Error(val msg: String) : Analysis
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val dao = AppDatabase.get(app).dao()
    private val store = SettingsStore(app)

    val settings: StateFlow<Settings> =
        store.flow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val items: StateFlow<List<DescargaItem>> =
        dao.observarTodo().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val tasks = DownloadCenter.tasks
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    /** Pide a la UI pasar a la pestaña Cola. */
    val goQueue = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    var url by mutableStateOf("")
        private set
    var analysis by mutableStateOf<Analysis>(Analysis.Idle)
        private set
    var quality by mutableStateOf(Quality.BEST)
    var clipboardSuggestion by mutableStateOf<String?>(null)
        private set
    var updating by mutableStateOf(false)
        private set
    var engineVersion by mutableStateOf("")
        private set

    val platform: Platform get() = LinkUtils.detect(url)

    init {
        viewModelScope.launch { quality = store.current().quality }
        viewModelScope.launch {
            runCatching {
                Engine.ensure(ctx)
                engineVersion = withContext(Dispatchers.IO) { YoutubeDL.getInstance().version(ctx) ?: "" }
            }
        }
    }

    fun updateUrl(v: String) {
        url = v
        analysis = Analysis.Idle
        clipboardSuggestion = null
    }

    /** Llega un enlace desde otra app (ACTION_SEND): normaliza, analiza y, si procede, descarga directo. */
    fun onSharedText(text: String?) {
        val raw = LinkUtils.extractUrl(text) ?: return
        val link = LinkUtils.normalize(raw)
        val music = LinkUtils.isMusic(raw)
        updateUrl(link)
        viewModelScope.launch {
            try {
                val st = store.current()
                quality = if (music) Quality.MP3 else st.quality
                analysis = Analysis.Loading
                analysis = doAnalyze(link)
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                analysis = Analysis.Error(e.readable())
            }
        }
    }

    fun paste() {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()
        val link = LinkUtils.extractUrl(text)?.let { LinkUtils.normalize(it) } ?: text?.trim()
        if (link.isNullOrBlank()) messages.tryEmit("El portapapeles está vacío") else updateUrl(link)
    }

    fun checkClipboard() {
        if (!settings.value.detectClipboard) return
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val link = LinkUtils.extractUrl(cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString())
        clipboardSuggestion =
            if (link != null && link != url && LinkUtils.detect(link) != Platform.OTHER) link else null
    }

    fun useSuggestion() {
        clipboardSuggestion?.let { updateUrl(it) }
    }

    fun dismissSuggestion() { clipboardSuggestion = null }

    fun analyze() {
        val extracted = LinkUtils.extractUrl(url) ?: url.trim()
        if (!extracted.startsWith("http")) { analysis = Analysis.Error("Pega un enlace válido (http/https)"); return }
        val u = LinkUtils.normalize(extracted)
        if (u != url) url = u
        analysis = Analysis.Loading
        viewModelScope.launch { analysis = doAnalyze(u) }
    }

    private suspend fun doAnalyze(u: String): Analysis = try {
        Engine.ensure(ctx)
        val info = withContext(Dispatchers.IO) { YoutubeDL.getInstance().getInfo(u) }
        Analysis.Ok(
            MediaInfo(
                title = info.title ?: "Sin título",
                thumbnail = info.thumbnail ?: "",
                duration = (info.duration ?: 0).toLong(),
                uploader = info.uploader ?: "",
            ), u
        )
    } catch (e: Throwable) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Analysis.Error(e.readable())
    }

    /** Devuelve true si se encoló. */
    fun download(): Boolean {
        val a = analysis as? Analysis.Ok ?: return false
        DownloadCenter.enqueue(
            ctx,
            DownloadTask(
                id = UUID.randomUUID().toString().take(8), url = a.url, titulo = a.info.title,
                plataforma = LinkUtils.detect(a.url), miniatura = a.info.thumbnail,
                duracion = a.info.duration, quality = quality,
            )
        )
        return true
    }

    fun cancel(id: String) = DownloadCenter.cancel(id)
    fun retry(id: String) = DownloadCenter.retry(ctx, id)
    fun removeTask(id: String) = DownloadCenter.remove(id)
    fun clearFinished() = DownloadCenter.clearFinished()

    // ---- Galería ----
    fun delete(item: DescargaItem) = viewModelScope.launch(Dispatchers.IO) {
        File(item.rutaArchivo).delete()
        dao.eliminar(item.id)
    }

    fun saveToGallery(item: DescargaItem) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) { Files.saveToGallery(ctx, item) }
        messages.emit(
            if (ok) "Guardado en ${if (item.tipo == "audio") "Music" else "Movies"}/ClipDrop"
            else "No se pudo guardar el archivo"
        )
    }

    // ---- Ajustes ----
    fun setTheme(v: ThemeMode) = viewModelScope.launch { store.setTheme(v) }
    fun setDefaultQuality(v: Quality) = viewModelScope.launch { store.setQuality(v); quality = v }
    fun setWifiOnly(v: Boolean) = viewModelScope.launch { store.setWifiOnly(v) }
    fun setAutoSave(v: Boolean) = viewModelScope.launch { store.setAutoSave(v) }
    fun setDetectClipboard(v: Boolean) = viewModelScope.launch { store.setDetectClipboard(v) }
    fun setGrid(v: Boolean) = viewModelScope.launch { store.setGrid(v) }
    fun setDirectShare(v: Boolean) = viewModelScope.launch { store.setDirectShare(v) }

    fun updateEngine() {
        if (updating) return
        updating = true
        viewModelScope.launch {
            val msg = try {
                val st = withContext(Dispatchers.IO) {
                    Engine.init(ctx)
                    val yt = YoutubeDL.getInstance()
                    try {
                        yt.updateYoutubeDL(ctx, YoutubeDL.UpdateChannel.STABLE)
                    } catch (e: Throwable) {
                        // Respaldo automático al canal nightly
                        try {
                            yt.updateYoutubeDL(ctx, YoutubeDL.UpdateChannel.NIGHTLY)
                        } catch (e2: Throwable) {
                            throw IllegalStateException("stable → ${e.readable()} | nightly → ${e2.readable()}")
                        }
                    }
                }
                engineVersion = withContext(Dispatchers.IO) { YoutubeDL.getInstance().version(ctx) ?: "" }
                if (st == YoutubeDL.UpdateStatus.DONE) "yt-dlp actualizado a $engineVersion"
                else "yt-dlp ya está en la última versión ($engineVersion)"
            } catch (e: Throwable) {
                "No se pudo actualizar: ${e.readable()}"
            }
            updating = false
            messages.emit(msg)
        }
    }

    fun clearCache() = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            ctx.cacheDir.deleteRecursively()
            ctx.externalCacheDir?.deleteRecursively()
            // restos parciales de descargas
            Files.downloadsDir(ctx).listFiles { f -> f.name.startsWith("cd_") }?.forEach { it.delete() }
        }
        messages.emit("Caché limpiada")
    }

    fun clearHistory() = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            dao.obtenerTodo().forEach { File(it.rutaArchivo).delete() }
            dao.eliminarTodo()
        }
        messages.emit("Historial borrado")
    }
}
