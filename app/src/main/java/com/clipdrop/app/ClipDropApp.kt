package com.clipdrop.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.clipdrop.app.download.Engine
import kotlin.concurrent.thread

class ClipDropApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Descargas", NotificationManager.IMPORTANCE_LOW)
        )
        thread(name = "engine-init") {
            // Si falla aquí, Engine.ensure() lo reintenta y muestra el error real.
            runCatching { Engine.init(applicationContext) }
        }
    }

    companion object { const val CHANNEL_ID = "downloads" }
}
