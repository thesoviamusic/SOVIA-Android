package com.sovia.music.sovia.cloud

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.*
import com.sovia.music.db.entities.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.Instant
import java.time.ZoneOffset
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Do not enable until the existing deployed Firestore rules have been reviewed and emulator tests pass. */
internal object SoviaHistoryPolicy {
    const val enabled = true
}

private suspend fun <T> Task<T>.soviaAwait(): T = suspendCancellableCoroutine { c ->
    addOnCompleteListener { task ->
        if (c.isActive) {
            if (task.isCanceled) c.cancel()
            else if (task.isSuccessful) c.resume(task.result)
            else c.resumeWithException(task.exception ?: IllegalStateException("Cloud request failed"))
        }
    }
}

/** Additive, user-initiated history backups only. Never copies credentials or audio files. */
internal class SoviaHistoryBackup(private val db: MusicDatabase) {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val pageSize = 100
    private val maxDurationMs = 604800000L
    private val idPattern = Regex("^[0-9a-f]{32}$")

    private fun requireCurrent(uid: String) {
        check(SoviaHistoryPolicy.enabled) { "Cloud history is not enabled in this build." }
        check(auth.currentUser?.uid == uid) { "Account changed. Sign in again." }
    }

    private suspend fun owner(): String {
        val uid = auth.currentUser?.uid ?: error("Sign in first.")
        requireCurrent(uid)
        check(db.soviaCloudOwner()?.uid == uid) { "This library is not bound to this account." }
        return uid
    }

    private fun events(uid: String) = firestore.collection("soviaCloudV1").document(uid).collection("listeningEvents")

    /** Explicitly invoked from the confirmation dialog. Does not grant a different account access. */
    suspend fun bind() {
        val uid = auth.currentUser?.uid ?: error("Sign in first.")
        requireCurrent(uid)
        db.soviaInsertCloudOwner(SoviaCloudOwner(uid = uid))
        check(db.soviaCloudOwner()?.uid == uid) { "This library belongs to another account." }
    }

    private fun safeText(value: String?, maximum: Int): String =
        value.orEmpty().filterNot { Character.isISOControl(it) }.take(maximum)

    suspend fun backup(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val uid = owner()
        var after = 0L
        var saved = 0
        var skipped = 0
        while (true) {
            requireCurrent(uid)
            val page = db.soviaHistoryPage(after, pageSize)
            if (page.isEmpty()) break
            for (event in page) {
                requireCurrent(uid)
                val song = db.getSongById(event.songId)
                // Local and privately uploaded items may reveal personal filenames/identifiers.
                if (song == null || song.song.isLocal || song.song.isUploaded ||
                    !idPattern.matches(event.syncId) || event.songId.length !in 1..1024 ||
                    event.songId.contains('/') || event.playTime !in 0L..maxDurationMs) {
                    skipped++
                    continue
                }
                val stamp = event.timestamp.toInstant(ZoneOffset.UTC).toEpochMilli()
                if (stamp <= 0L) { skipped++; continue }
                val title = safeText(song.song.title, 512).ifBlank { "Unknown track" }
                val artist = song.artists.firstOrNull { !it.isLocal && !it.isPrivatelyOwnedArtist }
                val album = song.album?.takeUnless { it.isLocal || it.isUploaded }
                val artistId = safeText(artist?.id, 512)
                val albumId = safeText(album?.id, 512)
                val payload: Map<String, Any> = mapOf(
                    "songId" to event.songId,
                    "timestampMs" to stamp,
                    "playTimeMs" to event.playTime,
                    "title" to title,
                    "durationSec" to song.song.duration.coerceIn(-1, 604800),
                    "artistId" to artistId,
                    "artistName" to safeText(artist?.name, 512),
                    "albumId" to albumId,
                    "albumTitle" to safeText(album?.title, 512),
                )
                val ref = events(uid).document(event.syncId)
                // Transaction handles concurrent devices without overwriting immutable event payloads.
                val created = firestore.runTransaction { tx ->
                    requireCurrent(uid)
                    val prior = tx.get(ref)
                    if (prior.exists()) {
                        check(prior.getString("songId") == event.songId &&
                            prior.getLong("timestampMs") == stamp && prior.getLong("playTimeMs") == event.playTime) {
                            "Conflicting listening event identity. Backup stopped."
                        }
                        false
                    } else {
                        tx.set(ref, payload)
                        true
                    }
                }.soviaAwait()
                if (created) saved++
            }
            after = page.last().id
        }
        saved to skipped
    }

    suspend fun restore(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val uid = owner()
        var after: String? = null
        var added = 0
        var skipped = 0
        while (true) {
            requireCurrent(uid)
            val query = events(uid).orderBy(FieldPath.documentId()).limit(pageSize.toLong())
            val page = (after?.let { query.startAfter(it) } ?: query).get(Source.SERVER).soviaAwait()
            if (page.isEmpty) break
            for (document in page.documents) {
                requireCurrent(uid)
                val key = document.id
                val songId = document.getString("songId").orEmpty()
                val stamp = document.getLong("timestampMs") ?: 0L
                val played = document.getLong("playTimeMs") ?: -1L
                val title = safeText(document.getString("title"), 512)
                if (!idPattern.matches(key) || songId.length !in 1..1024 || songId.contains('/') ||
                    stamp <= 0 || played !in 0L..maxDurationMs || title.isBlank()) {
                    skipped++
                    continue
                }
                val timestamp = runCatching { LocalDateTime.ofInstant(Instant.ofEpochMilli(stamp), ZoneOffset.UTC) }.getOrNull()
                if (timestamp == null) { skipped++; continue }
                val artistId = safeText(document.getString("artistId"), 512)
                val artistName = safeText(document.getString("artistName"), 512)
                val albumId = safeText(document.getString("albumId"), 512)
                val albumTitle = safeText(document.getString("albumTitle"), 512)
                val duration = (document.getLong("durationSec") ?: -1L).coerceIn(-1L, 604800L).toInt()
                db.withTransaction {
                    requireCurrent(uid)
                    check(soviaCloudOwnerBlocking()?.uid == uid) { "Library owner changed." }
                    if (soviaHistoryEventBlocking(key) == null) {
                        // Preserve existing library metadata and favourites; only fill missing rows.
                        val existing = getSongByIdBlocking(songId)
                        if (existing == null) {
                            if (albumId.isNotBlank() && albumTitle.isNotBlank()) {
                                insert(AlbumEntity(id = albumId, title = albumTitle, songCount = 0, duration = 0))
                            }
                            insert(SongEntity(id = songId, title = title, duration = duration,
                                albumId = albumId.takeIf { it.isNotBlank() && albumTitle.isNotBlank() },
                                albumName = albumTitle.takeIf { it.isNotBlank() }))
                            if (artistId.isNotBlank() && artistName.isNotBlank()) {
                                insert(ArtistEntity(id = artistId, name = artistName))
                                insert(SongArtistMap(songId, artistId, 0))
                            }
                            if (albumId.isNotBlank() && albumTitle.isNotBlank()) {
                                insert(SongAlbumMap(songId, albumId, 0))
                            }
                        }
                        val row = soviaInsertRestoredHistory(Event(songId = songId, timestamp = timestamp,
                            playTime = played, syncId = key))
                        if (row != -1L) {
                            incrementTotalPlayTime(songId, played)
                            added++
                        }
                    }
                }
            }
            after = page.documents.last().id
        }
        added to skipped
    }
}
