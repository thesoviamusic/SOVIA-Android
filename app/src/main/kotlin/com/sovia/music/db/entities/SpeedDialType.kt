package com.sovia.music.db.entities

/** Stable storage values for the supported quick-access item kinds. */
enum class SpeedDialType(val storedValue: String) {
    SONG("SONG"),
    ALBUM("ALBUM"),
    ARTIST("ARTIST"),
    PLAYLIST("PLAYLIST");

    companion object {
        fun fromStored(value: String): SpeedDialType? =
            entries.firstOrNull { it.storedValue == value }
    }
}
