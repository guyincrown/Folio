package com.folio.gallery

import android.app.Application
import android.content.Context
import androidx.room.Room
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.folio.gallery.data.db.FolioDatabase
import com.folio.gallery.data.media.MediaOps
import com.folio.gallery.data.media.MediaStoreSource
import com.folio.gallery.data.prefs.SettingsRepository
import com.folio.gallery.data.vault.VaultRepository

class FolioApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /** Bounded memory cache, no disk cache (all images are local files; nothing is downloaded). */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(VideoFrameDecoder.Factory()) }
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.18).build() }
        .diskCachePolicy(CachePolicy.DISABLED)
        .crossfade(false)
        .build()
}

/** Tiny manual dependency container: no DI framework needed at this size. */
class AppContainer(app: Application) {
    val db: FolioDatabase = Room.databaseBuilder(app, FolioDatabase::class.java, "folio.db").build()
    val settings = SettingsRepository(app)
    val mediaSource = MediaStoreSource(app)
    val mediaOps = MediaOps(app)
    val vault = VaultRepository(app, db.vaultDao(), mediaOps)
}

val Context.container: AppContainer get() = (applicationContext as FolioApp).container
