package com.folio.gallery.data.vault

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaDataSource
import android.media.MediaMetadataRetriever
import android.util.LruCache
import com.folio.gallery.data.MediaFile
import com.folio.gallery.data.db.VaultDao
import com.folio.gallery.data.db.VaultEntity
import com.folio.gallery.data.media.MediaOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class ImportResult(val imported: List<MediaFile>, val failed: Int)

/** Stores encrypted private media in app-private, no-backup storage. */
class VaultRepository(private val context: Context, private val dao: VaultDao, private val ops: MediaOps) {
    // Decoded thumbnails live in memory only and are dropped on lock. Nothing plaintext is written to disk.
    private val thumbs = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 16).toInt().coerceAtMost(24 * 1024 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    val items = dao.items()

    private val dir: File get() = File(context.noBackupFilesDir, "vault").apply { mkdirs() }
    private fun fileOf(id: String) = File(dir, "$id.bin")

    fun clearCaches() = thumbs.evictAll()

    suspend fun import(items: List<MediaFile>): ImportResult = withContext(Dispatchers.IO) {
        val ok = ArrayList<MediaFile>()
        var failed = 0
        for (m in items) {
            val id = UUID.randomUUID().toString()
            val target = fileOf(id)
            try {
                val dataKey = VaultCrypto.newDataKey()
                val plain = context.contentResolver.openInputStream(m.uri)?.use { input ->
                    target.outputStream().buffered().use { out -> VaultCrypto.encrypt(input, out, dataKey) }
                } ?: throw IllegalStateException("cannot open ${m.name}")
                dao.insert(
                    VaultEntity(
                        id = id,
                        nameBlob = VaultCrypto.wrap(m.name.toByteArray()),
                        keyBlob = VaultCrypto.wrap(dataKey),
                        mime = m.mime, isVideo = m.isVideo, width = m.width, height = m.height,
                        durationMs = m.durationMs, plainSize = plain, takenAt = m.sortTime,
                        addedAt = System.currentTimeMillis(),
                    )
                )
                ok += m
            } catch (e: Exception) {
                target.delete()
                failed++
            }
        }
        ImportResult(ok, failed)
    }

    fun openReader(e: VaultEntity): VaultCrypto.Reader =
        VaultCrypto.Reader(fileOf(e.id), VaultCrypto.unwrap(e.keyBlob), e.plainSize)

    fun nameOf(e: VaultEntity): String = String(VaultCrypto.unwrap(e.nameBlob))

    suspend fun delete(e: VaultEntity) = withContext(Dispatchers.IO) {
        fileOf(e.id).delete()
        dao.delete(e.id)
        thumbs.remove(e.id)
    }

    /** Decrypts into a NEW file in Pictures/Folio (or Movies/Folio), then removes it from the vault if it succeeded. */
    suspend fun restore(e: VaultEntity): Boolean = withContext(Dispatchers.IO) {
        try {
            val name = nameOf(e)
            val uri = openReader(e).use { r ->
                ops.writeNew(name, e.mime, e.isVideo) { out -> r.inputStream().copyTo(out) }
            }
            if (uri != null) { delete(e); true } else false
        } catch (ex: Exception) { false }
    }

    suspend fun thumbnail(e: VaultEntity, targetPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        thumbs.get(e.id)?.let { return@withContext it }
        val bmp = try {
            if (e.isVideo) videoFrame(e, targetPx) else decodeImage(e, targetPx)
        } catch (ex: Throwable) { null }
        if (bmp != null) thumbs.put(e.id, bmp)
        bmp
    }

    suspend fun fullImage(e: VaultEntity): Bitmap? = withContext(Dispatchers.IO) {
        try { decodeImage(e, 2560) } catch (ex: Throwable) { null }
    }

    private fun decodeImage(e: VaultEntity, targetPx: Int): Bitmap? = openReader(e).use { r ->
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeStream(r.inputStream(), null, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetPx && bounds.outHeight / (sample * 2) >= targetPx) sample *= 2
        BitmapFactory.decodeStream(r.inputStream(), null, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun videoFrame(e: VaultEntity, targetPx: Int): Bitmap? {
        val reader = openReader(e)
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(object : MediaDataSource() {
                override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int) =
                    reader.readAt(position, buffer, offset, size)
                override fun getSize() = reader.plainSize
                override fun close() {}
            })
            val frame = retriever.getFrameAtTime(0) ?: return null
            val scale = targetPx.toFloat() / maxOf(frame.width, frame.height)
            if (scale < 1f) Bitmap.createScaledBitmap(frame, (frame.width * scale).toInt(), (frame.height * scale).toInt(), true) else frame
        } finally {
            retriever.release()
            reader.close()
        }
    }
}
