package com.sovia.music.db.entities

import com.mochyy.mochymusic.db.entities.SongEntity

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDateTime

@Immutable
@Entity(
    tableName = "event",
    indices = [Index(value = ["syncId"], unique = true)],
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(index = true) val songId: String,
    val timestamp: LocalDateTime,
    val playTime: Long,
    // Stable across backups, devices and future cloud restores.
    @ColumnInfo(defaultValue = "''")
    val syncId: String = java.util.UUID.randomUUID().toString().replace("-", ""),
)
