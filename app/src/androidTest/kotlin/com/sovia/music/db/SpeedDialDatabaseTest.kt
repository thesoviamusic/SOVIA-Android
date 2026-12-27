package com.sovia.music.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mochyy.mochymusic.db.InternalDatabase
import com.sovia.music.db.daos.SpeedDialDao
import com.sovia.music.db.entities.SpeedDialItem
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SpeedDialDatabaseTest {
    private lateinit var room: InternalDatabase
    private lateinit var database: MusicDatabase

    @Before
    fun setUp() {
        room = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            InternalDatabase::class.java,
        ).allowMainThreadQueries().build()
        database = MusicDatabase(room)
    }

    @After
    fun tearDown() {
        room.close()
    }

    @Test
    fun concurrentPinsNeverExceedTheConfiguredCapacity() = runBlocking {
        (1..24).map { index ->
            async {
                database.pinToSpeedDial(
                    SpeedDialItem(
                        id = "item-$index",
                        title = "Item $index",
                        type = "SONG",
                        createDate = index.toLong(),
                    ),
                )
            }
        }.awaitAll()

        assertEquals(SpeedDialDao.MaxPinned, room.speedDialDao.count())
    }

    @Test
    fun refreshingAnExistingPinDoesNotEvictAnotherItem() = runBlocking {
        (1..SpeedDialDao.MaxPinned).forEach { index ->
            database.pinToSpeedDial(
                SpeedDialItem(
                    id = "item-$index",
                    title = "Item $index",
                    type = "SONG",
                    createDate = index.toLong(),
                ),
            )
        }

        database.pinToSpeedDial(
            SpeedDialItem(
                id = "item-1",
                title = "Updated item",
                type = "SONG",
                createDate = 1L,
            ),
        )

        assertEquals(SpeedDialDao.MaxPinned, room.speedDialDao.count())
        assertTrue(room.speedDialDao.isPinnedNow("item-1"))
        assertTrue(room.speedDialDao.isPinnedNow("item-9"))
    }

    @Test
    fun suspendingDatabaseTransactionsRollBackOnFailure() = runBlocking {
        try {
            database.withTransaction {
                speedDialDao.insert(
                    SpeedDialItem(
                        id = "rollback",
                        title = "Rollback",
                        type = "SONG",
                    ),
                )
                throw IllegalStateException("force rollback")
            }
        } catch (_: IllegalStateException) {
            // Expected: Room rolls back the transaction.
        }

        assertEquals(0, room.speedDialDao.count())
    }

    @Test
    fun invalidItemKindsAreRejectedBeforePersistence() = runBlocking {
        try {
            database.pinToSpeedDial(
                SpeedDialItem(id = "invalid", title = "Invalid", type = "VIDEO"),
            )
            fail("Unsupported speed dial type should be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected: invalid data never reaches Room.
        }

        assertEquals(0, room.speedDialDao.count())
    }

    @Test
    fun addingANewPinEvictsTheOldestItem() = runBlocking {
        (1..SpeedDialDao.MaxPinned).forEach { index ->
            database.pinToSpeedDial(
                SpeedDialItem(
                    id = "item-$index",
                    title = "Item $index",
                    type = "SONG",
                    createDate = index.toLong(),
                ),
            )
        }

        database.pinToSpeedDial(
            SpeedDialItem(id = "item-new", title = "Newest", type = "SONG", createDate = 99L),
        )

        assertEquals(SpeedDialDao.MaxPinned, room.speedDialDao.count())
        assertFalse(room.speedDialDao.isPinnedNow("item-1"))
        assertTrue(room.speedDialDao.isPinnedNow("item-new"))
    }
}
