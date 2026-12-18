package com.clipdrop.app.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.clipdrop.app.data.DescargaItem
import java.io.File

object Files {
    fun downloadsDir(ctx: Context): File =
        File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "ClipDrop").also { it.mkdirs() }

    fun mimeOf(file: File, audio: Boolean): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase())
            ?: if (audio) "audio/*" else "video/*"

    fun uriOf(ctx: Context, file: File): Uri =
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)

    fun share(ctx: Context, item: DescargaItem) {
        val f = File(item.rutaArchivo)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = mimeOf(f, item.tipo == "audio")
            putExtra(Intent.EXTRA_STREAM, uriOf(ctx, f))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "Compartir").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openExternal(ctx: Context, item: DescargaItem) {
        val f = File(item.rutaArchivo)
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uriOf(ctx, f), mimeOf(f, item.tipo == "audio"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(Intent.createChooser(i, "Abrir con").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Copia el archivo a Movies/ClipDrop o Music/ClipDrop mediante MediaStore (Android 10+). */
    fun saveToGallery(ctx: Context, item: DescargaItem): Boolean {
        val src = File(item.rutaArchivo)
        if (!src.exists()) return false
        val audio = item.tipo == "audio"
        val collection = if (audio) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, src.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeOf(src, audio))
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                (if (audio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES) + "/ClipDrop"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(collection, values) ?: return false
        return try {
            resolver.openOutputStream(uri)!!.use { out -> src.inputStream().use { it.copyTo(out) } }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            false
        }
    }
}
