package com.clipdrop.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.clipdrop.app.data.LinkUtils
import com.clipdrop.app.data.Quality
import com.clipdrop.app.data.SettingsStore
import com.clipdrop.app.data.readable
import com.clipdrop.app.download.DownloadCenter
import com.clipdrop.app.download.DownloadTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Receptor transparente de "Compartir": encola la descarga en segundo plano,
 * avisa con un Toast y se cierra para no interrumpir la app de origen.
 * No hace red ni llama a yt-dlp: eso lo hace DownloadService en Dispatchers.IO.
 */
class ShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent?.getStringExtra(Intent.EXTRA_TEXT)
        val raw = LinkUtils.extractUrl(text)
        if (raw == null) {
            Toast.makeText(this, "No se encontró un enlace válido", Toast.LENGTH_SHORT).show()
            finish(); return
        }
        val url = LinkUtils.normalize(raw)
        val music = LinkUtils.isMusic(raw)

        lifecycleScope.launch {
            try {
                val st = withContext(Dispatchers.IO) { SettingsStore(applicationContext).current() }
                if (!st.directShare) {
                    // Sin descarga directa: abrir ClipDrop para analizar y elegir calidad
                    startActivity(
                        Intent(this@ShareActivity, MainActivity::class.java)
                            .setAction(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, text)
                    )
                } else {
                    val platform = LinkUtils.detect(url)
                    DownloadCenter.enqueue(
                        applicationContext,
                        DownloadTask(
                            id = UUID.randomUUID().toString().take(8), url = url,
                            titulo = "Descarga de ${platform.label}", plataforma = platform,
                            miniatura = "", duracion = 0,
                            quality = if (music) Quality.MP3 else st.quality, resolve = true,
                        )
                    )
                    Toast.makeText(this@ShareActivity, "Descarga iniciada", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Throwable) {
                Toast.makeText(this@ShareActivity, "No se pudo iniciar: ${e.readable()}", Toast.LENGTH_LONG).show()
            }
            finish()
        }
    }
}
