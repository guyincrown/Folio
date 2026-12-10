package com.folio.gallery.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorites")
data class FavoriteEntity(@PrimaryKey val mediaId: Long, val addedAt: Long)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)

@Entity(tableName = "collection_items", primaryKeys = ["collectionId", "mediaId"])
data class CollectionItemEntity(val collectionId: Long, val mediaId: Long, val addedAt: Long)

@Entity(tableName = "searches")
data class SearchEntity(@PrimaryKey val term: String, val usedAt: Long)

/**
 * Index row for one encrypted private item. The file CONTENT is encrypted on disk.
 * The original name is stored encrypted (nameBlob); the data key is wrapped by the Keystore master key (keyBlob).
 */
@Entity(tableName = "vault_items")
data class VaultEntity(
    @PrimaryKey val id: String,
    val nameBlob: ByteArray,
    val keyBlob: ByteArray,
    val mime: String,
    val isVideo: Boolean,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val plainSize: Long,
    val takenAt: Long,
    val addedAt: Long,
)

@Dao
abstract class FolioDao {
    // Favorites
    @Query("SELECT mediaId FROM favorites") abstract fun favoriteIds(): Flow<List<Long>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun addFavorites(items: List<FavoriteEntity>)
    @Query("DELETE FROM favorites WHERE mediaId IN (:ids)") abstract suspend fun removeFavorites(ids: List<Long>)

    // Collections
    @Query("SELECT * FROM collections ORDER BY createdAt DESC") abstract fun collections(): Flow<List<CollectionEntity>>
    @Query("SELECT * FROM collection_items") abstract fun collectionItems(): Flow<List<CollectionItemEntity>>
    @Insert abstract suspend fun insertCollection(c: CollectionEntity): Long
    @Query("UPDATE collections SET name = :name WHERE id = :id") abstract suspend fun renameCollection(id: Long, name: String)
    @Insert(onConflict = OnConflictStrategy.IGNORE) abstract suspend fun addCollectionItems(items: List<CollectionItemEntity>)
    @Query("DELETE FROM collection_items WHERE collectionId = :cid AND mediaId IN (:ids)")
    abstract suspend fun removeCollectionItems(cid: Long, ids: List<Long>)
    @Query("DELETE FROM collection_items WHERE collectionId = :cid") abstract suspend fun clearCollectionItems(cid: Long)
    @Query("DELETE FROM collections WHERE id = :cid") abstract suspend fun deleteCollectionRow(cid: Long)
    @Transaction
    open suspend fun deleteCollection(cid: Long) { clearCollectionItems(cid); deleteCollectionRow(cid) }

    // Search history
    @Query("SELECT term FROM searches ORDER BY usedAt DESC LIMIT 10") abstract fun recentSearches(): Flow<List<String>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun saveSearch(s: SearchEntity)
    @Query("DELETE FROM searches WHERE term = :term") abstract suspend fun deleteSearch(term: String)
    @Query("DELETE FROM searches") abstract suspend fun clearSearches()
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items ORDER BY addedAt DESC") fun items(): Flow<List<VaultEntity>>
    @Query("SELECT * FROM vault_items WHERE id = :id") suspend fun get(id: String): VaultEntity?
    @Insert suspend fun insert(e: VaultEntity)
    @Query("DELETE FROM vault_items WHERE id = :id") suspend fun delete(id: String)
}

@Database(
    entities = [FavoriteEntity::class, CollectionEntity::class, CollectionItemEntity::class, SearchEntity::class, VaultEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class FolioDatabase : RoomDatabase() {
    abstract fun folioDao(): FolioDao
    abstract fun vaultDao(): VaultDao
}
