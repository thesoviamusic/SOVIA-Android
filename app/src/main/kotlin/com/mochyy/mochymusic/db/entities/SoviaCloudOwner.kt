package com.mochyy.mochymusic.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A local library can be bound to one Firebase account. It is not a login credential. */
@Entity(tableName = "sovia_cloud_owner")
data class SoviaCloudOwner(
    @PrimaryKey val slot: Int = 1,
    val uid: String,
    val enabled: Boolean = false,
)
