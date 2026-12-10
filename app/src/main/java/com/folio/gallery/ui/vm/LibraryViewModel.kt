package com.folio.gallery.ui.vm

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.folio.gallery.container
import com.folio.gallery.data.Access
import com.folio.gallery.data.MediaFile
import com.folio.gallery.data.TypeFilter
import com.folio.gallery.data.db.*
import com.folio.gallery.data.prefs.AppSettings
import com.folio.gallery.data.prefs.Keys
import com.folio.gallery.domain.GridEntry
import com.folio.gallery.domain.Library
import com.folio.gallery.domain.SearchIndex
import android.Manifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class PhotosState(val items: List<MediaFile>, val entries: List<GridEntry>)

object Permissions {
    /** The exact set to request on this Android version. */
    fun required(): Array<String> = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        Build.VERSION.SDK_INT >= 29 -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

    fun current(ctx: Context): Access {
        fun granted(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
        return when {
            Build.VERSION.SDK_INT >= 34 -> when {
                granted(Manifest.permission.READ_MEDIA_IMAGES) || granted(Manifest.permission.READ_MEDIA_VIDEO) -> Access.Full
                granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> Access.Partial
                else -> Access.Denied
            }
            Build.VERSION.SDK_INT >= 33 ->
                if (granted(Manifest.permission.READ_MEDIA_IMAGES) || granted(Manifest.permission.READ_MEDIA_VIDEO)) Access.Full else Access.Denied
            else -> if (granted(Manifest.permission.READ_EXTERNAL_STORAGE)) Access.Full else Access.Denied
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class LibraryViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    private val dao = c.db.folioDao()

    val settings: StateFlow<AppSettings> =
        c.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _access = MutableStateFlow(Permissions.current(app))
    val access: StateFlow<Access> = _access.asStateFlow()
    fun refreshAccess() { _access.value = Permissions.current(getApplication()) }

    val filter = MutableStateFlow(TypeFilter.All)

    /** null while the first load is still running. */
    val media: StateFlow<List<MediaFile>?> = _access
        .flatMapLatest { a ->
            if (a == Access.Denied) flowOf(emptyList()) else c.mediaSource.observe(false)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val order = Comparator<MediaFile> { a, b ->
        val t = b.sortTime.compareTo(a.sortTime)
        if (t != 0) t else b.id.compareTo(a.id)
    }

    val sortedAll: StateFlow<List<MediaFile>?> = combine(media, settings.map { it.sortNewest }.distinctUntilChanged()) { m, newest ->
        m?.let { if (newest) it.sortedWith(order) else it.sortedWith(order.reversed()) }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val photos: StateFlow<PhotosState?> = combine(sortedAll, filter) { all, f ->
        all?.let {
            val items = when (f) {
                TypeFilter.All -> it
                TypeFilter.Photos -> it.filter { m -> !m.isVideo }
                TypeFilter.Videos -> it.filter { m -> m.isVideo }
            }
            PhotosState(items, Library.groupByDate(items))
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val albums = sortedAll.map { Library.buildAlbums(it.orEmpty()) }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<Set<Long>> = dao.favoriteIds().map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val collections = dao.collections().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val collectionItems: StateFlow<Map<Long, List<Long>>> = dao.collectionItems()
        .map { rows -> rows.groupBy({ it.collectionId }, { it.mediaId }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // ---- Search ----
    val query = MutableStateFlow("")
    private val index = sortedAll.map { SearchIndex(it.orEmpty()) }.flowOn(Dispatchers.Default)
    val searchResults: StateFlow<List<MediaFile>> =
        combine(index, favorites, query.debounce(120)) { idx, favs, q -> idx.search(q, favs) }
            .flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recentSearches = dao.recentSearches().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Suggestions come only from what is actually in the library. */
    val suggestions: StateFlow<List<String>> = combine(albums, sortedAll, favorites) { albums, all, favs ->
        val list = ArrayList<String>()
        if (all?.any { it.isVideo } == true) list += "Videos"
        if (all?.any { !it.isVideo } == true) list += "Photos"
        if (favs.isNotEmpty()) list += "Favorites"
        albums.sortedByDescending { it.count }.take(6).forEach { list += it.name }
        list.distinct()
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---- Recently deleted (Android 11+ system recycle bin) ----
    val trash: StateFlow<List<MediaFile>?> = _access
        .flatMapLatest { a -> if (a == Access.Denied) flowOf(emptyList()) else c.mediaSource.observe(true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // ---- Mutations ----
    fun setFilter(f: TypeFilter) { filter.value = f }

    fun setFavorite(ids: Collection<Long>, favorite: Boolean) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        ids.chunked(400).forEach { part ->
            if (favorite) dao.addFavorites(part.map { FavoriteEntity(it, now) }) else dao.removeFavorites(part)
        }
    }

    fun createCollection(name: String, ids: Collection<Long> = emptyList()) = viewModelScope.launch {
        val cid = dao.insertCollection(CollectionEntity(name = name.trim(), createdAt = System.currentTimeMillis()))
        if (ids.isNotEmpty()) addToCollectionNow(cid, ids)
    }

    fun addToCollection(cid: Long, ids: Collection<Long>) = viewModelScope.launch { addToCollectionNow(cid, ids) }

    private suspend fun addToCollectionNow(cid: Long, ids: Collection<Long>) {
        val now = System.currentTimeMillis()
        ids.chunked(400).forEach { part -> dao.addCollectionItems(part.map { CollectionItemEntity(cid, it, now) }) }
    }

    fun removeFromCollection(cid: Long, ids: Collection<Long>) = viewModelScope.launch {
        ids.chunked(400).forEach { dao.removeCollectionItems(cid, it) }
    }

    fun renameCollection(cid: Long, name: String) = viewModelScope.launch { dao.renameCollection(cid, name.trim()) }
    fun deleteCollection(cid: Long) = viewModelScope.launch { dao.deleteCollection(cid) }

    fun saveSearch(term: String) = viewModelScope.launch {
        val t = term.trim()
        if (t.length >= 2) dao.saveSearch(SearchEntity(t, System.currentTimeMillis()))
    }
    fun removeSearch(term: String) = viewModelScope.launch { dao.deleteSearch(term) }
    fun clearSearches() = viewModelScope.launch { dao.clearSearches() }

    fun <T> setSetting(key: androidx.datastore.preferences.core.Preferences.Key<T>, value: T) =
        viewModelScope.launch { c.settings.set(key, value) }

    val keys = Keys
}
