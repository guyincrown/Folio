package com.folio.gallery.data.media

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.folio.gallery.data.MediaFile
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/** Outcome of a legacy (pre-Android 11) delete attempt. */
sealed interface LegacyDelete {
    data object Done : LegacyDelete
    /** Android 10 needs the user to grant write access to this one file first. */
    data class NeedsGrant(val sender: IntentSender, val remaining: List<MediaFile>) : LegacyDelete
    data class Failed(val reason: String) : LegacyDelete
}

/** Share, delete, trash and write operations. Nothing here deletes without the system or the user confirming. */
class MediaOps(private val context: Context) {
    private val resolver get() = context.contentResolver

    val canTrash: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun shareIntent(items: List<MediaFile>): Intent {
        val send = if (items.size == 1) Intent(Intent.ACTION_SEND).apply {
            type = items[0].mime
            putExtra(Intent.EXTRA_STREAM, items[0].uri)
        } else Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            val allVideo = items.all { it.isVideo }
            val allImage = items.none { it.isVideo }
            type = if (allVideo) "video/*" else if (allImage) "image/*" else "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(items.map { it.uri }))
        }
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, "Share").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    /** Android 11+: system dialog that moves items to / restores items from the recycle bin. */
    fun trashRequest(items: List<MediaFile>, trash: Boolean): IntentSender? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
            MediaStore.createTrashRequest(resolver, items.map { it.uri }, trash).intentSender
        else null

    /** Android 11+: system dialog that permanently deletes items. */
    fun deleteRequest(items: List<MediaFile>): IntentSender? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
            MediaStore.createDeleteRequest(resolver, items.map { it.uri }).intentSender
        else null

    /** Android 8-10 permanent delete. Only call after the user confirmed in Folio's own dialog. */
    fun legacyDelete(items: List<MediaFile>): LegacyDelete {
        for ((index, item) in items.withIndex()) {
            try {
                resolver.delete(item.uri, null, null)
            } catch (e: SecurityException) {
                // RecoverableSecurityException only exists on Android 10; checked by type to stay safe on 8-9.
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                    return LegacyDelete.NeedsGrant(e.userAction.actionIntent.intentSender, items.drop(index))
                }
                return LegacyDelete.Failed("Android did not allow deleting ${item.name}")
            }
        }
        return LegacyDelete.Done
    }

    /**
     * Writes a new file into Pictures/Folio or Movies/Folio via MediaStore.
     * Always creates a NEW file; never touches an existing one. Returns the new Uri or null.
     */
    fun writeNew(displayName: String, mime: String, isVideo: Boolean, writer: (OutputStream) -> Unit): Uri? {
        val folder = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$folder/Folio")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values) ?: return null
            try {
                resolver.openOutputStream(uri)?.use(writer) ?: throw IllegalStateException("no stream")
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                uri
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                null
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(folder), "Folio").apply { mkdirs() }
            val file = uniqueFile(dir, displayName)
            try {
                FileOutputStream(file).use(writer)
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mime), null)
                Uri.fromFile(file)
            } catch (e: Exception) {
                file.delete()
                null
            }
        }
    }

    private fun uniqueFile(dir: File, name: String): File {
        var f = File(dir, name)
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var i = 1
        while (f.exists()) { f = File(dir, if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext"); i++ }
        return f
    }
}
