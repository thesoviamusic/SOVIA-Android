package com.mochyy.mochymusic.sovia.cloud

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Explicit bounded snapshots of online liked songs and locally-created playlists.
 * No raw DB, credentials, local paths, artwork URLs, or audio are uploaded.
 * Restore is additive; existing playlists are not overwritten. */
internal class SoviaLibraryBackup(private val db: MusicDatabase) {
    private val auth = FirebaseAuth.getInstance()
    private val cloud = FirebaseFirestore.getInstance()
    private val maxChars = 180000
    private val maxTracks = 2000
    private val maxLists = 100
    private val maxEntries = 4000
    private data class Track(val id: String, val title: String, val duration: Int)
    private data class ListData(val id: String, val name: String, val ids: List<String>)
    private data class Snapshot(val tracks: Map<String, Track>, val likes: List<String>, val lists: List<ListData>)
    private fun checkUid(uid: String) {
        check(SoviaHistoryPolicy.enabled) { "Cloud backup disabled" }
        check(auth.currentUser?.uid == uid) { "Account changed" }
    }
    private suspend fun owner(): String {
        val uid = auth.currentUser?.uid ?: error("Sign in first")
        checkUid(uid)
        check(db.soviaCloudOwner()?.uid == uid) { "Bind this library in Cloud History first" }
        checkUid(uid)
        return uid
    }
    private fun ref(uid: String) = cloud.collection("soviaCloudV1").document(uid).collection("library").document("snapshot")
    private suspend fun <T> Task<T>.resultAwait(): T = suspendCancellableCoroutine { c ->
        addOnCompleteListener { t ->
            if (c.isActive) {
                if (t.isCanceled) c.cancel()
                else if (t.isSuccessful) c.resume(t.result)
                else c.resumeWithException(t.exception ?: IllegalStateException("Cloud request failed"))
            }
        }
    }
    private fun validId(s: String) = s.length in 1..512 && !s.contains('/') && s.none { Character.isISOControl(it) }
    private fun text(s: String, max: Int) = s.filterNot { Character.isISOControl(it) }.take(max).ifBlank { "Unknown" }
    private fun online(s: SongEntity) = !s.isLocal && !s.isUploaded && s.localUri.isNullOrBlank() && validId(s.id)
    private fun validPlaylist(id: String) = validId(id) && id.startsWith("LP") && id != PlaylistEntity.LIKED_PLAYLIST_ID && id != PlaylistEntity.DOWNLOADED_PLAYLIST_ID
    private fun parse(raw: String): Snapshot {
        check(raw.length <= maxChars && raw.toByteArray(Charsets.UTF_8).size <= 720000)
        val root = JSONObject(raw)
        check(root.keys().asSequence().toSet() == setOf("tracks", "likes", "playlists"))
        val tracks = linkedMapOf<String, Track>()
        val ts = root.getJSONArray("tracks")
        check(ts.length() <= maxTracks)
        for (i in 0 until ts.length()) {
            val t = ts.getJSONObject(i)
            check(t.keys().asSequence().toSet() == setOf("id", "title", "duration"))
            val id = t.get("id") as? String ?: error("Invalid ID")
            val title = t.get("title") as? String ?: error("Invalid title")
            val dur = t.get("duration")
            check(dur is Int && dur in -1..604800)
            check(validId(id) && title.isNotBlank() && title.length <= 512 && title.none { Character.isISOControl(it) })
            check(tracks.put(id, Track(id,title,dur)) == null)
        }
        fun ids(a: JSONArray, max: Int): List<String> {
            check(a.length() <= max)
            return (0 until a.length()).map { i ->
                val id = a.get(i) as? String ?: error("Invalid track reference")
                check(id in tracks); id
            }
        }
        val likes = ids(root.getJSONArray("likes"), maxTracks)
        check(likes.distinct().size == likes.size)
        val ps = root.getJSONArray("playlists")
        check(ps.length() <= maxLists)
        val seen = hashSetOf<String>()
        var total = 0
        val lists = (0 until ps.length()).map { i ->
            val p = ps.getJSONObject(i)
            check(p.keys().asSequence().toSet() == setOf("id", "name", "tracks"))
            val id = p.get("id") as? String ?: error("Invalid playlist")
            val name = p.get("name") as? String ?: error("Invalid name")
            check(validPlaylist(id) && seen.add(id) && name.isNotBlank() && name.length <= 256 && name.none { Character.isISOControl(it) })
            val entries = ids(p.getJSONArray("tracks"),maxEntries)
            total += entries.size; check(total <= maxEntries)
            ListData(id,name,entries)
        }
        return Snapshot(tracks, likes, lists)
    }
    suspend fun backup(): String = withContext(Dispatchers.IO) {
        val uid = owner()
        val tracks = linkedMapOf<String, Track>()
        fun add(song: SongEntity): String? {
            if (!online(song)) return null
            tracks[song.id] = Track(song.id,text(song.title,512),song.duration.coerceIn(-1,604800))
            check(tracks.size <= maxTracks) { "Library exceeds snapshot limit" }
            return song.id
        }
        val likes = db.likedSongsByRowIdAsc().first().mapNotNull { add(it.song) }.distinct()
        val lists = JSONArray()
        var entryCount = 0
        for (p in db.playlistsByCreateDateAsc().first()) {
            checkUid(uid)
            val e = p.playlist
            if (!validPlaylist(e.id) || e.browseId != null || !e.isEditable || e.isAutoSync || e.isLocal) continue
            val ids = db.playlistSongs(e.id).first().mapNotNull { add(it.song.song) }
            entryCount += ids.size
            check(entryCount <= maxEntries && lists.length() < maxLists) { "Library exceeds snapshot limit" }
            lists.put(JSONObject().put("id",e.id).put("name",text(e.name,256)).put("tracks",JSONArray(ids)))
        }
        val ts = JSONArray()
        tracks.values.forEach { t -> ts.put(JSONObject().put("id",t.id).put("title",t.title).put("duration",t.duration)) }
        val payload = JSONObject().put("tracks",ts).put("likes",JSONArray(likes)).put("playlists",lists).toString()
        parse(payload)
        check(db.soviaCloudOwner()?.uid == uid)
        checkUid(uid)
        cloud.runTransaction { transaction ->
            checkUid(uid)
            transaction.set(ref(uid), mapOf("schemaVersion" to 1L, "payload" to payload))
            true
        }.resultAwait()
        "Saved ${likes.size} liked tracks and ${lists.length()} playlists."
    }
    suspend fun restore(): String = withContext(Dispatchers.IO) {
        val uid = owner()
        val doc = ref(uid).get(Source.SERVER).resultAwait()
        checkUid(uid)
        if (!doc.exists()) return@withContext "No library snapshot found."
        check(doc.getLong("schemaVersion") == 1L)
        val snapshot = parse(doc.getString("payload") ?: error("Missing snapshot"))
        var likes = 0; var lists = 0; var skipped = 0
        db.withTransaction {
            checkUid(uid)
            check(soviaCloudOwnerBlocking()?.uid == uid)
            val now = LocalDateTime.now()
            fun ensure(id: String): SongEntity? {
                val old = getSongByIdBlocking(id)?.song
                if (old != null) return old.takeIf { online(it) }
                val t = snapshot.tracks.getValue(id)
                val created = SongEntity(id=t.id,title=t.title,duration=t.duration)
                insert(created)
                return getSongByIdBlocking(id)?.song?.takeIf { online(it) }
            }
            for (id in snapshot.likes) {
                checkUid(uid)
                val song = ensure(id) ?: continue
                if (!song.liked) {
                    update(song.copy(liked=true,likedDate=now,inLibrary=song.inLibrary ?: now,addedByLike=song.addedByLike || song.inLibrary == null))
                    likes++
                }
            }
            for (p in snapshot.lists) {
                checkUid(uid)
                if (playlistEntityBlocking(p.id) != null) { skipped++; continue }
                insert(PlaylistEntity(id=p.id,name=p.name,bookmarkedAt=now))
                var position = 0
                for (id in p.ids) {
                    if (ensure(id) != null) insert(PlaylistSongMap(playlistId=p.id,songId=id,position=position++))
                }
                lists++
            }
            checkUid(uid)
        }
        "Restored $likes likes and $lists playlists; $skipped existing playlists kept."
    }
    suspend fun deleteSnapshot(): String {
        val uid = owner()
        cloud.runTransaction { tx -> checkUid(uid); tx.delete(ref(uid)); true }.resultAwait()
        return "Cloud library snapshot deleted. Local library unchanged."
    }
}
