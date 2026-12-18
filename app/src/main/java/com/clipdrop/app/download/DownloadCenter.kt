package com.clipdrop.app.download

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.clipdrop.app.data.Platform
import com.clipdrop.app.data.Quality
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.ffmpeg.FFmpeg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Inicialización segura (una sola vez) de yt-dlp y ffmpeg. */
object Engine {
    @Volatile private var done = false
    private val lock = Any()

    fun init(ctx: Context) {
        if (done) return
        synchronized(lock) {
            if (done) return
            val app = ctx.applicationContext
            YoutubeDL.getInstance().init(app)
            FFmpeg.getInstance().init(app)
            done = true
        }
    }

    /** Garantiza el motor listo antes de analizar, descargar o actualizar. */
    suspend fun ensure(ctx: Context) = withContext(Dispatchers.IO) { init(ctx) }
}

enum class TaskStatus { QUEUED, RUNNING, DONE, FAILED, CANCELED }

data class DownloadTask(
    val id: String,
    val url: String,
    val titulo: String,
    val plataforma: Platform,
    val miniatura: String,
    val duracion: Long,
    val quality: Quality,
    val status: TaskStatus = TaskStatus.QUEUED,
    val progress: Float = 0f,
    val speed: String = "",
    val eta: Long = -1,
    val error: String? = null,
    /** true = aún falta obtener título/miniatura (lo hace el servicio en segundo plano). */
    val resolve: Boolean = false,
) {
    val active get() = status == TaskStatus.QUEUED || status == TaskStatus.RUNNING
}

object DownloadCenter {
    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks

    fun get(id: String) = _tasks.value.firstOrNull { it.id == id }

    fun update(id: String, f: (DownloadTask) -> DownloadTask) =
        _tasks.update { l -> l.map { if (it.id == id) f(it) else it } }

    fun enqueue(ctx: Context, task: DownloadTask) {
        _tasks.update { it + task }
        kick(ctx)
    }

    fun retry(ctx: Context, id: String) {
        update(id) { it.copy(status = TaskStatus.QUEUED, progress = 0f, speed = "", error = null) }
        kick(ctx)
    }

    fun cancel(id: String) {
        val t = get(id) ?: return
        if (!t.active) return
        update(id) { it.copy(status = TaskStatus.CANCELED, speed = "") }
        runCatching { YoutubeDL.getInstance().destroyProcessById(id) }
    }

    fun remove(id: String) = _tasks.update { l -> l.filterNot { it.id == id && !it.active } }

    fun clearFinished() = _tasks.update { l -> l.filter { it.active } }

    private fun kick(ctx: Context) {
        try {
            ContextCompat.startForegroundService(ctx, Intent(ctx, DownloadService::class.java))
        } catch (e: Throwable) {
            _tasks.update { l -> l.map { if (it.active) it.copy(status = TaskStatus.FAILED, error = "No se pudo iniciar el servicio: ${e.javaClass.simpleName}") else it } }
        }
    }
}
