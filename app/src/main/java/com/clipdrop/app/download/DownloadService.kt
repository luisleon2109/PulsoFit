package com.clipdrop.app.download

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.clipdrop.app.ClipDropApp
import com.clipdrop.app.MainActivity
import com.clipdrop.app.R
import com.clipdrop.app.data.AppDatabase
import com.clipdrop.app.data.DescargaItem
import com.clipdrop.app.data.Platform
import com.clipdrop.app.data.Quality
import com.clipdrop.app.data.SettingsStore
import com.clipdrop.app.data.readable
import com.clipdrop.app.util.Files
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Semaphore(2)
    private val started = ConcurrentHashMap.newKeySet<String>()
    private val finalNotified = ConcurrentHashMap.newKeySet<String>()
    private val lastPct = ConcurrentHashMap<String, Int>()
    private lateinit var nm: NotificationManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        nm = getSystemService(NotificationManager::class.java)
        startFg(summary(0))
        scope.launch {
            DownloadCenter.tasks.collect { onTasks(it) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startFg(summary(DownloadCenter.tasks.value.count { it.active }))
        if (intent?.action == ACTION_CANCEL) {
            intent.getStringExtra(EXTRA_ID)?.let { DownloadCenter.cancel(it) }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun startFg(n: Notification) {
        try {
            startForeground(FG_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } catch (e: Throwable) {
            // p. ej. ForegroundServiceStartNotAllowedException: no cerrar la app
            stopSelf()
        }
    }

    // ---------- Notificaciones ----------

    private fun openApp() = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun summary(n: Int): Notification =
        NotificationCompat.Builder(this, ClipDropApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle("ClipDrop")
            .setContentText(if (n == 0) "Preparando…" else "$n descarga(s) activa(s)")
            .setContentIntent(openApp())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setGroup("clipdrop")
            .setGroupSummary(true)
            .build()

    private fun cancelAction(id: String): NotificationCompat.Action {
        val pi = PendingIntent.getService(
            this, id.hashCode(),
            Intent(this, DownloadService::class.java).setAction(ACTION_CANCEL).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Action.Builder(0, "Cancelar", pi).build()
    }

    private fun taskNotification(t: DownloadTask): Notification {
        val b = NotificationCompat.Builder(this, ClipDropApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(t.titulo)
            .setContentIntent(openApp())
            .setOnlyAlertOnce(true)
            .setGroup("clipdrop")
        when (t.status) {
            TaskStatus.QUEUED -> b.setContentText("En cola").setOngoing(true)
                .setProgress(0, 0, true).addAction(cancelAction(t.id))
            TaskStatus.RUNNING -> {
                val pct = t.progress.toInt().coerceIn(0, 100)
                val extra = listOf(t.speed, if (t.eta > 0) "${t.eta}s" else "").filter { it.isNotBlank() }
                b.setContentText("$pct%" + if (extra.isNotEmpty()) " · " + extra.joinToString(" · ") else "")
                    .setOngoing(true).setProgress(100, pct, t.progress <= 0f).addAction(cancelAction(t.id))
            }
            TaskStatus.DONE -> b.setContentText("Descarga completada").setAutoCancel(true)
            TaskStatus.FAILED -> b.setContentText("Error: ${t.error ?: "desconocido"}").setAutoCancel(true)
            TaskStatus.CANCELED -> {}
        }
        return b.build()
    }

    private fun onTasks(list: List<DownloadTask>) {
        for (t in list) {
            when (t.status) {
                TaskStatus.QUEUED -> {
                    if (started.add(t.id)) run(t.id)
                    nm.notify(t.id.hashCode(), taskNotification(t))
                }
                TaskStatus.RUNNING -> {
                    val pct = t.progress.toInt()
                    if (lastPct.put(t.id, pct) != pct) nm.notify(t.id.hashCode(), taskNotification(t))
                }
                TaskStatus.DONE, TaskStatus.FAILED ->
                    if (finalNotified.add(t.id)) nm.notify(t.id.hashCode(), taskNotification(t))
                TaskStatus.CANCELED -> nm.cancel(t.id.hashCode())
            }
            // reintento: permitir volver a arrancar
            if (t.status == TaskStatus.QUEUED) finalNotified.remove(t.id)
        }
        val active = list.count { it.active }
        if (active == 0) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            nm.notify(FG_ID, summary(active))
        }
    }

    // ---------- Descarga ----------

    private fun run(id: String) {
        scope.launch {
            gate.withPermit {
                val first = DownloadCenter.get(id)
                if (first == null || first.status != TaskStatus.QUEUED) { started.remove(id); return@withPermit }
                var task = first
                DownloadCenter.update(id) { it.copy(status = TaskStatus.RUNNING, progress = 0f) }
                val dir = Files.downloadsDir(this@DownloadService)
                try {
                    val settings = SettingsStore(this@DownloadService).current()
                    val cm = getSystemService(ConnectivityManager::class.java)
                    if (settings.wifiOnly && cm.isActiveNetworkMetered)
                        error("«Solo Wi-Fi» está activo y no hay conexión Wi-Fi")

                    Engine.ensure(this@DownloadService)
                    if (task.resolve) {
                        // Descarga directa desde "compartir": obtener título y miniatura aquí, fuera del hilo principal
                        val info = YoutubeDL.getInstance().getInfo(task.url)
                        DownloadCenter.update(id) {
                            it.copy(
                                titulo = info.title ?: it.titulo, miniatura = info.thumbnail ?: "",
                                duracion = (info.duration ?: 0).toLong(), resolve = false,
                            )
                        }
                        task = DownloadCenter.get(id) ?: throw InterruptedException()
                        if (task.status == TaskStatus.CANCELED) throw InterruptedException()
                    }
                    // (player_client, usar -f). El último intento deja que yt-dlp elija solo el formato.
                    val attempts = buildList {
                        add("android,ios,mweb" to true)
                        if (task.plataforma == Platform.YOUTUBE) add("tv_embedded,android" to true)
                        add("web,mweb,android" to false)
                        add("" to false) // clientes por defecto de yt-dlp
                    }
                    var lastError: Throwable? = null
                    var ok = false
                    for ((n, attempt) in attempts.withIndex()) {
                        val (client, useFormat) = attempt
                        // Sin -f solo si el fallo anterior fue por formato no disponible
                        if (!useFormat && lastError?.message?.contains("format is not available", true) != true) continue
                        if (DownloadCenter.get(id)?.status == TaskStatus.CANCELED) throw InterruptedException()
                        if (n > 0) DownloadCenter.update(id) { it.copy(progress = 0f, speed = "") }
                        try {
                            val req = buildRequest(task, dir, client, useFormat)
                            YoutubeDL.getInstance().execute(req, id) { progress, eta, line ->
                                val speed = SPEED.find(line)?.groupValues?.get(1) ?: ""
                                DownloadCenter.update(id) {
                                    if (it.status != TaskStatus.RUNNING) it
                                    else it.copy(
                                        progress = progress.coerceAtLeast(it.progress), eta = eta,
                                        speed = speed.ifBlank { it.speed },
                                    )
                                }
                            }
                            ok = true
                            break
                        } catch (e: Throwable) {
                            if (e is kotlinx.coroutines.CancellationException) throw e
                            if (DownloadCenter.get(id)?.status == TaskStatus.CANCELED) throw e
                            lastError = e
                            // limpiar parciales antes del reintento con otro player_client
                            dir.listFiles { f -> f.name.startsWith("cd_$id") }?.forEach { it.delete() }
                        }
                    }
                    if (!ok) throw lastError ?: IllegalStateException("Falló la descarga")
                    if (DownloadCenter.get(id)?.status == TaskStatus.CANCELED) throw InterruptedException()
                    val item = finish(task, dir, settings.autoSaveGallery)
                    AppDatabase.get(this@DownloadService).dao().insertar(item)
                    DownloadCenter.update(id) { it.copy(status = TaskStatus.DONE, progress = 100f, speed = "") }
                } catch (e: Throwable) {
                    val canceled = DownloadCenter.get(id)?.status == TaskStatus.CANCELED
                    if (!canceled) {
                        val msg = e.readable()
                        DownloadCenter.update(id) { it.copy(status = TaskStatus.FAILED, error = msg, speed = "") }
                    }
                    dir.listFiles { f -> f.name.startsWith("cd_$id") }?.forEach { it.delete() }
                } finally {
                    started.remove(id)
                }
            }
        }
    }

    private fun buildRequest(t: DownloadTask, dir: File, client: String, useFormat: Boolean): YoutubeDLRequest {
        val req = YoutubeDLRequest(t.url)
        req.addOption("--no-playlist")
        req.addOption("--no-mtime")
        req.addOption("--retries", "5")
        req.addOption("--fragment-retries", "5")
        if (t.plataforma == Platform.YOUTUBE) {
            // Evita el 403 de YouTube: clientes alternativos, IPv4 y sin caché de firmas antigua
            if (client.isNotEmpty()) req.addOption("--extractor-args", "youtube:player_client=$client")
            req.addOption("--force-ipv4")
            req.addOption("--rm-cache-dir")
            req.addOption("--no-check-certificates")
        }
        req.addOption("-o", File(dir, "cd_${t.id}.%(ext)s").absolutePath)
        if (t.quality.audioOnly) {
            // Formato flexible: FFmpeg extrae/convierte el audio
            if (useFormat) req.addOption("-f", "ba/b")
            req.addOption("-x")
            req.addOption("--audio-format", "mp3")
            req.addOption("--audio-quality", "0")
        } else {
            if (useFormat) {
                val sel = when (t.quality) {
                    Quality.BEST -> "best[ext=mp4]/best/bv*+ba/b"
                    else -> {
                        val h = t.quality.key
                        "best[height<=$h][ext=mp4]/best[height<=$h]/best[ext=mp4]/best/bv*+ba/b"
                    }
                }
                req.addOption("-f", sel)
            }
            req.addOption("--merge-output-format", "mp4")
        }
        return req
    }

    private fun finish(t: DownloadTask, dir: File, autoSave: Boolean): DescargaItem {
        val produced = dir.listFiles { f ->
            f.name.startsWith("cd_${t.id}.") &&
                f.extension.lowercase() !in setOf("part", "ytdl", "json", "jpg", "png", "webp", "temp")
        }?.maxByOrNull { it.length() } ?: error("No se encontró el archivo descargado")

        val safe = t.titulo.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), " ").trim().take(80).ifBlank { "clipdrop" }
        var target = File(dir, "$safe.${produced.extension}")
        var n = 1
        while (target.exists()) target = File(dir, "$safe (${n++}).${produced.extension}")
        val final = if (produced.renameTo(target)) target else produced

        val audio = t.quality.audioOnly
        val item = DescargaItem(
            titulo = t.titulo, plataforma = t.plataforma.label, urlOrigen = t.url,
            rutaArchivo = final.absolutePath, tipo = if (audio) "audio" else "video",
            calidad = t.quality.label, tamanoBytes = final.length(),
            fechaMillis = System.currentTimeMillis(), duracionSegundos = t.duracion,
            miniaturaUrl = t.miniatura,
        )
        if (autoSave) Files.saveToGallery(this, item)
        return item
    }

    companion object {
        const val FG_ID = 1001
        const val ACTION_CANCEL = "com.clipdrop.app.CANCEL"
        const val EXTRA_ID = "id"
        private val SPEED = Regex("""at\s+([0-9.]+\s?[KMG]?i?B/s)""")
    }
}
