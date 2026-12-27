package com.sovia.music.db

import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteOpenHelper
import com.mochyy.mochymusic.db.InternalDatabase
import com.sovia.music.db.daos.SpeedDialDao
import com.sovia.music.db.entities.SpeedDialItem
import com.sovia.music.db.entities.SpeedDialType
import com.music.innertube.models.YTItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

/**
 * App-facing database facade. Room schema ownership stays in the legacy InternalDatabase
 * package so existing on-device schema history and migrations remain stable.
 */
class MusicDatabase(
    private val delegate: InternalDatabase,
) : DatabaseDao by delegate.dao {
    val speedDialDao: SpeedDialDao
        get() = delegate.speedDialDao

    suspend fun pinToSpeedDial(item: SpeedDialItem) {
        require(item.id.isNotBlank()) { "A speed dial item must have an ID" }
        require(item.title.isNotBlank()) { "A speed dial item must have a title" }
        require(SpeedDialType.fromStored(item.type) != null) { "Unsupported speed dial type: ${item.type}" }
        delegate.withTransaction {
            if (!speedDialDao.isPinnedNow(item.id) && speedDialDao.count() >= SpeedDialDao.MaxPinned) {
                speedDialDao.oldest()?.let { speedDialDao.delete(it.id) }
            }
            speedDialDao.insert(item)
        }
    }

    fun pinnedItems(): Flow<List<YTItem>> =
        combine(speedDialDao.getAll(), playlistsByCreateDateAsc()) { pinned, playlists ->
            val covers = playlists.associate { it.id to it.thumbnailUrl }
            pinned.map { item ->
                val cover = if (item.type == SpeedDialType.PLAYLIST.storedValue) covers[item.id] ?: item.thumbnailUrl else item.thumbnailUrl
                item.copy(thumbnailUrl = cover).toYTItem()
            }
        }

    val openHelper: SupportSQLiteOpenHelper
        get() = delegate.openHelper

    fun query(block: MusicDatabase.() -> Unit) =
        with(delegate) {
            queryExecutor.execute {
                block(this@MusicDatabase)
            }
        }

    fun transaction(block: MusicDatabase.() -> Unit) =
        with(delegate) {
            transactionExecutor.execute {
                runInTransaction {
                    block(this@MusicDatabase)
                }
            }
        }

    suspend fun withTransaction(block: suspend MusicDatabase.() -> Unit) =
        with(delegate) {
            withContext(Dispatchers.IO) {
                runInTransaction {
                    kotlinx.coroutines.runBlocking {
                        block(this@MusicDatabase)
                    }
                }
            }
        }

    fun close() = delegate.close()
}
