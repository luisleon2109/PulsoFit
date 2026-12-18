package com.clipdrop.app.data

import android.net.Uri

enum class Platform(val label: String) {
    YOUTUBE("YouTube"), TIKTOK("TikTok"), INSTAGRAM("Instagram"),
    FACEBOOK("Facebook"), X("X"), OTHER("Enlace")
}

enum class Quality(val key: String, val label: String, val audioOnly: Boolean = false) {
    BEST("best", "Mejor calidad"),
    P1080("1080", "1080p"),
    P720("720", "720p"),
    P480("480", "480p"),
    MP3("mp3", "Solo audio MP3", true);

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: BEST
    }
}

/** Error real y legible: nunca "null". */
fun Throwable.readable(): String {
    val raw = message ?: cause?.message ?: stackTraceToString().take(180)
    val last = raw.lines().lastOrNull { it.isNotBlank() } ?: raw
    return javaClass.simpleName + ": " + last.take(240)
}

object LinkUtils {
    fun isMusic(url: String): Boolean =
        runCatching { Uri.parse(url).host?.lowercase() == "music.youtube.com" }.getOrDefault(false)

    /** Extrae la URL y limpia YouTube / YouTube Music (si=, feature=, pp=, etc.). */
    fun normalize(url: String): String {
        val u = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return url.trim()
        val host = u.host?.lowercase() ?: return url.trim()
        val id: String? = when {
            host == "youtu.be" -> u.pathSegments.firstOrNull()
            host == "youtube.com" || host.endsWith(".youtube.com") ->
                if (u.path == "/watch") u.getQueryParameter("v")
                else if (u.pathSegments.firstOrNull() in setOf("shorts", "live", "embed")) u.pathSegments.getOrNull(1)
                else null
            else -> null
        }
        return if (!id.isNullOrBlank() && !id.contains('/')) "https://www.youtube.com/watch?v=$id" else url.trim()
    }

    private val urlRegex = Regex("""https?://[^\s]+""", RegexOption.IGNORE_CASE)

    fun extractUrl(text: String?): String? =
        text?.let { urlRegex.find(it)?.value?.trimEnd('.', ',', ')', ';') }

    fun detect(url: String): Platform {
        val host = runCatching { Uri.parse(url.trim()).host?.lowercase() }.getOrNull() ?: return Platform.OTHER
        fun h(vararg d: String) = d.any { host == it || host.endsWith(".$it") }
        return when {
            h("youtube.com", "youtu.be", "youtube-nocookie.com") -> Platform.YOUTUBE
            h("tiktok.com") -> Platform.TIKTOK
            h("instagram.com", "instagr.am") -> Platform.INSTAGRAM
            h("facebook.com", "fb.watch", "fb.com") -> Platform.FACEBOOK
            h("x.com", "twitter.com", "t.co") -> Platform.X
            else -> Platform.OTHER
        }
    }
}
