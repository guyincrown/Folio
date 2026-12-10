package com.folio.gallery.data.media

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.folio.gallery.data.MediaFile
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.Dispatchers
import java.io.File

/** Reads photos and videos from MediaStore and re-emits whenever the library changes. */
class MediaStoreSource(private val context: Context) {
    private val resolver = context.contentResolver

    fun observe(trashed: Boolean): Flow<List<MediaFile>> = callbackFlow<Unit> {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { trySend(Unit) }
        }
        resolver.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer)
        resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
        trySend(Unit)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }
        .conflate()
        .transform {
            emit(load(trashed))
            delay(400) // rate-limit reloads while the library is busy (e.g. a burst of photos)
        }
        .flowOn(Dispatchers.IO)

    fun load(trashed: Boolean): List<MediaFile> {
        if (trashed && Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        return try {
            query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false, trashed) +
                query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, trashed)
        } catch (_: SecurityException) {
            emptyList() // permission was revoked while running
        }
    }

    private fun query(base: Uri, isVideo: Boolean, trashed: Boolean): List<MediaFile> {
        val proj = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.Images.ImageColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.Images.ImageColumns.BUCKET_ID,
            MediaStore.Images.ImageColumns.BUCKET_DISPLAY_NAME,
            @Suppress("DEPRECATION") MediaStore.MediaColumns.DATA,
        )
        if (isVideo) proj += MediaStore.Video.VideoColumns.DURATION
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) proj += MediaStore.MediaColumns.DATE_EXPIRES

        val args = Bundle()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            args.putInt(
                MediaStore.QUERY_ARG_MATCH_TRASHED,
                if (trashed) MediaStore.MATCH_ONLY else MediaStore.MATCH_EXCLUDE,
            )
        }

        val out = ArrayList<MediaFile>()
        resolver.query(base, proj.toTypedArray(), args, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val iName = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val iMime = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val iTaken = c.getColumnIndexOrThrow(MediaStore.Images.ImageColumns.DATE_TAKEN)
            val iMod = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
            val iSize = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val iW = c.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
            val iH = c.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
            val iBid = c.getColumnIndexOrThrow(MediaStore.Images.ImageColumns.BUCKET_ID)
            val iBname = c.getColumnIndexOrThrow(MediaStore.Images.ImageColumns.BUCKET_DISPLAY_NAME)
            @Suppress("DEPRECATION")
            val iData = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
            val iDur = if (isVideo) c.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.DURATION) else -1
            val iExp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_EXPIRES) else -1

            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val taken = c.getLong(iTaken)
                val modified = c.getLong(iMod) * 1000L
                val path = c.getString(iData).orEmpty()
                out += MediaFile(
                    id = id,
                    uri = ContentUris.withAppendedId(base, id),
                    name = c.getString(iName) ?: "Unnamed",
                    mime = c.getString(iMime) ?: if (isVideo) "video/*" else "image/*",
                    isVideo = isVideo,
                    sortTime = if (taken > 0) taken else modified,
                    size = c.getLong(iSize),
                    width = c.getInt(iW),
                    height = c.getInt(iH),
                    durationMs = if (iDur >= 0) c.getLong(iDur) else 0L,
                    bucketId = c.getLong(iBid),
                    bucketName = c.getString(iBname) ?: "Unknown",
                    folderPath = if (path.isEmpty()) "" else File(path).parent.orEmpty(),
                    trashExpires = if (iExp >= 0) c.getLong(iExp) * 1000L else 0L,
                )
            }
        }
        return out
    }
}
