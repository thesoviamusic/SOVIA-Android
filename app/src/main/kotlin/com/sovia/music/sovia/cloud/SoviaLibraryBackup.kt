package com.sovia.music.sovia.cloud

import com.google.firebase.auth.FirebaseAuth
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.*
import com.sovia.music.db.entities.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime

/** Explicit bounded snapshots of online liked songs and locally-created playlists.
 * No raw DB, credentials, local paths, artwork URLs, or audio are uploaded.
 * Restore is additive; existing playlists are not overwritten. */
internal class SoviaLibraryBackup(private val db: MusicDatabase) {
    private val auth = FirebaseAuth.getInstance()
    private val maxChars = 8 * 1024 * 1024
    private val maxTracks = 20000
    private val maxLists = 1000
    private val maxEntries = 100000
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
    private fun validId(s: String) = s.length in 1..512 && !s.contains('/') && s.none { Character.isISOControl(it) }
    private fun text(s: String, max: Int) = s.filterNot { Character.isISOControl(it) }.take(max).ifBlank { "Unknown" }
    private fun online(s: SongEntity) = !s.isLocal && !s.isUploaded && s.localUri.isNullOrBlank() && validId(s.id)
    private fun validPlaylist(id: String) = validId(id) && id.startsWith("LP") && id != PlaylistEntity.LIKED_PLAYLIST_ID && id != PlaylistEntity.DOWNLOADED_PLAYLIST_ID
    private fun parse(raw: String): Snapshot {
        check(raw.length <= maxChars && raw.toByteArray(Charsets.UTF_8).size <= maxChars)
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
    suspend fun capturePayload(uid: String): String = withContext(Dispatchers.IO) {
        check(owner() == uid)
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
        payload
    }
    fun validatePayload(raw: String) { parse(raw) }
    suspend fun restorePayload(uid: String, raw: String): String = withContext(Dispatchers.IO) {
        check(owner() == uid)
        val snapshot = parse(raw)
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
                val song = ensure(id) ?: error("Local song conflicts with backup")
                if (!song.liked) {
                    update(song.copy(liked=true,likedDate=now,inLibrary=song.inLibrary ?: now,addedByLike=song.addedByLike || song.inLibrary == null))
                    likes++
                }
            }
            for (p in snapshot.lists) {
                checkUid(uid)
                val existing = playlistEntityBlocking(p.id)
                if (existing != null) {
                    check(existing.name == p.name && soviaPlaylistTrackIdsBlocking(p.id) == p.ids) { "Existing playlist conflicts with backup" }
                    skipped++; continue
                }
                insert(PlaylistEntity(id=p.id,name=p.name,bookmarkedAt=now))
                var position = 0
                for (id in p.ids) {
                    check(ensure(id) != null) { "Local song conflicts with backup" }
                    insert(PlaylistSongMap(playlistId=p.id,songId=id,position=position++))
                }
                lists++
            }
            checkUid(uid)
        }
        "Restored $likes likes and $lists playlists; $skipped existing playlists kept."
    }
}
