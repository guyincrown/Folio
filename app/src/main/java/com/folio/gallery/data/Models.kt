package com.folio.gallery.data

import android.net.Uri

/** One photo or video from MediaStore. Named MediaFile to avoid clashing with Media3's MediaItem. */
data class MediaFile(
    val id: Long,
    val uri: Uri,
    val name: String,
    val mime: String,
    val isVideo: Boolean,
    /** Capture time if known, otherwise modification time (epoch millis). */
    val sortTime: Long,
    val size: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val bucketId: Long,
    val bucketName: String,
    /** Parent directory on disk (display only). */
    val folderPath: String,
    /** Epoch millis when the system recycle bin purges this item (0 if not trashed). */
    val trashExpires: Long = 0L,
)

data class Album(
    val bucketId: Long,
    val name: String,
    val count: Int,
    val cover: MediaFile,
    val newest: Long,
    val totalBytes: Long,
    val folderPath: String,
)

enum class Access { Full, Partial, Denied }
enum class TypeFilter { All, Photos, Videos }
