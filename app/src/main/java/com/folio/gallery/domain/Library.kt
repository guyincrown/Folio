package com.folio.gallery.domain

import com.folio.gallery.data.Album
import com.folio.gallery.data.MediaFile
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** A row in the photo grid: either a date header or one media tile. */
sealed interface GridEntry {
    val key: String
    data class Header(val label: String, val ids: List<Long>, val day: Long) : GridEntry {
        override val key get() = "h:$day"
    }
    data class Media(val item: MediaFile) : GridEntry {
        override val key get() = "m:${item.id}"
    }
}

object Library {
    private val zone: ZoneId get() = ZoneId.systemDefault()

    /** [items] must already be sorted. Consecutive items from the same day share a header. */
    fun groupByDate(items: List<MediaFile>): List<GridEntry> {
        if (items.isEmpty()) return emptyList()
        val today = LocalDate.now(zone)
        val out = ArrayList<GridEntry>(items.size + 64)
        var currentDay = Long.MIN_VALUE
        var bucket = ArrayList<MediaFile>()
        fun flush() {
            if (bucket.isEmpty()) return
            val date = LocalDate.ofEpochDay(currentDay)
            out += GridEntry.Header(label(date, today), bucket.map { it.id }, currentDay)
            bucket.forEach { out += GridEntry.Media(it) }
            bucket = ArrayList()
        }
        for (m in items) {
            val day = Instant.ofEpochMilli(m.sortTime).atZone(zone).toLocalDate().toEpochDay()
            if (day != currentDay) { flush(); currentDay = day }
            bucket += m
        }
        flush()
        return out
    }

    private fun label(d: LocalDate, today: LocalDate): String {
        val diff = today.toEpochDay() - d.toEpochDay()
        val loc = Locale.getDefault()
        return when {
            diff == 0L -> "Today"
            diff == 1L -> "Yesterday"
            diff in 2..6 -> d.dayOfWeek.getDisplayName(TextStyle.FULL, loc)
            d.year == today.year -> d.format(DateTimeFormatter.ofPattern("EEE, d MMM", loc))
            else -> d.format(DateTimeFormatter.ofPattern("d MMM yyyy", loc))
        }
    }

    fun buildAlbums(items: List<MediaFile>): List<Album> =
        items.groupBy { it.bucketId }.map { (id, list) ->
            val cover = list.maxByOrNull { it.sortTime }!!
            Album(id, list.first().bucketName, list.size, cover, cover.sortTime, list.sumOf { it.size }, cover.folderPath)
        }

    /** Resolves a viewer / grid "source" string to the list of media it represents. */
    fun resolve(
        source: String,
        sortedAll: List<MediaFile>,
        favorites: Set<Long>,
        collectionItems: Map<Long, List<Long>>,
        searchResults: List<MediaFile>,
    ): List<MediaFile> = when {
        source == "all" -> sortedAll
        source == "videos" -> sortedAll.filter { it.isVideo }
        source == "favorites" -> sortedAll.filter { it.id in favorites }
        source == "search" -> searchResults
        source.startsWith("album:") -> {
            val id = source.removePrefix("album:").toLongOrNull()
            sortedAll.filter { it.bucketId == id }
        }
        source.startsWith("col:") -> {
            val ids = collectionItems[source.removePrefix("col:").toLongOrNull()].orEmpty().toSet()
            sortedAll.filter { it.id in ids }
        }
        else -> emptyList()
    }

    fun formatDuration(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var v = bytes.toDouble(); var i = -1
        while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
        return if (v >= 100) "%.0f %s".format(v, units[i]) else "%.1f %s".format(v, units[i])
    }
}

/**
 * Search over real library metadata only: file name, album name, media type, extension, year, month, favorites.
 * No image recognition of any kind.
 */
class SearchIndex(items: List<MediaFile>) {
    private class Row(val item: MediaFile, val text: String)

    private val rows: List<Row>

    init {
        val monthCache = HashMap<Int, String>()
        val zone = ZoneId.systemDefault()
        rows = items.map { m ->
            val dt = Instant.ofEpochMilli(m.sortTime).atZone(zone)
            val key = dt.year * 100 + dt.monthValue
            val month = monthCache.getOrPut(key) {
                "${dt.year} ${dt.month.getDisplayName(TextStyle.FULL, Locale.getDefault())}"
            }
            val type = if (m.isVideo) "video videos movie" else "photo photos image picture"
            val shot = if (m.bucketName.equals("Screenshots", true)) " screenshot screenshots" else ""
            Row(m, "${m.name} ${m.bucketName} ${m.mime} ${m.name.substringAfterLast('.', "")} $type$shot $month".lowercase())
        }
    }

    fun search(query: String, favorites: Set<Long>): List<MediaFile> {
        val tokens = query.lowercase().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        val wantsFav = tokens.any { it == "favorite" || it == "favorites" || it == "favourite" || it == "favourites" }
        val rest = tokens.filterNot { it.startsWith("favorite") || it.startsWith("favourite") }
        return rows.filter { r ->
            (!wantsFav || r.item.id in favorites) && rest.all { r.text.contains(it) }
        }.map { it.item }
    }
}

/** Finds files with byte-identical content: group by size first, then confirm with a full SHA-256. */
object DuplicateFinder {
    suspend fun find(items: List<MediaFile>, resolver: android.content.ContentResolver, onProgress: (done: Int, total: Int) -> Unit): List<List<MediaFile>> {
        val candidates = items.filter { it.size > 0 }.groupBy { it.size }.values.filter { it.size > 1 }.flatten()
        val byHash = HashMap<String, MutableList<MediaFile>>()
        var done = 0
        val buf = ByteArray(64 * 1024)
        for (m in candidates) {
            currentCoroutineContext().ensureActive()
            try {
                val md = MessageDigest.getInstance("SHA-256")
                resolver.openInputStream(m.uri)?.use { input ->
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        md.update(buf, 0, n)
                    }
                }
                val hex = md.digest().joinToString("") { "%02x".format(it) }
                byHash.getOrPut("${m.size}:$hex") { mutableListOf() } += m
            } catch (_: Exception) { /* unreadable file: skip, never guess */ }
            done++
            if (done % 5 == 0 || done == candidates.size) onProgress(done, candidates.size)
        }
        return byHash.values.filter { it.size > 1 }.map { g -> g.sortedBy { it.sortTime } }.sortedByDescending { it[0].size * it.size }
    }
}
