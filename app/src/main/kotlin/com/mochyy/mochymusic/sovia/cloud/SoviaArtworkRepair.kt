package com.mochyy.mochymusic.sovia.cloud

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.AlbumEntity
import com.mochyy.mochymusic.db.entities.ArtistEntity
import com.mochyy.mochymusic.db.entities.SongAlbumMap
import com.mochyy.mochymusic.db.entities.SongArtistMap
import com.music.innertube.YouTube
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Local-only recovery of missing catalog metadata. Never reads or writes a cloud snapshot. */
internal object SoviaArtworkRepair {
    private val lock = Mutex()
    private val songId = Regex("^[A-Za-z0-9_-]{11}$")
    private val artistId = Regex("^UC[A-Za-z0-9_-]{22}$")
    private val albumId = Regex("^MPRE[A-Za-z0-9_-]{1,120}$")
    data class Progress(val fixed: Int, val more: Boolean)

    suspend fun run(context: Context, db: MusicDatabase, uid: String): Progress = withContext(Dispatchers.IO) {
        lock.withLock {
            val auth = FirebaseAuth.getInstance()
            fun verify() { check(auth.currentUser?.uid == uid && SoviaHistoryPolicy.enabled) { "Account changed" } }
            verify()
            if (db.soviaCloudOwner()?.uid != uid) return@withLock Progress(0, false)
            val cursors = context.applicationContext.getSharedPreferences("sovia_catalog_repair_r14b", Context.MODE_PRIVATE)
            fun cursor(kind: String) = cursors.getString("$uid:$kind", "").orEmpty()
            fun advance(kind: String, ids: List<String>, limit: Int) {
                verify()
                cursors.edit().putString("$uid:$kind", if(ids.size < limit) "" else ids.last()).apply()
            }
            var fixed = 0
            // Exact catalog IDs, never guessed matches by title. Small batches with per-call timeouts.
            val songs = db.soviaMissingSongArtwork(cursor("songs"), 80)
            for (batch in songs.filter(songId::matches).chunked(40)) {
                verify()
                val items = withTimeoutOrNull(6000L) { YouTube.queue(videoIds=batch).getOrNull() }
                currentCoroutineContext().ensureActive()
                if (items == null) continue
                db.withTransaction {
                    verify(); check(soviaCloudOwnerBlocking()?.uid == uid)
                    for (item in items.distinctBy { it.id }) if(item.id in batch) {
                        verify()
                        val existing = getSongByIdBlocking(item.id) ?: continue
                        val song = existing.song
                        if(song.isLocal || song.isUploaded || !song.localUri.isNullOrBlank()) continue
                        SoviaArtworkUrls.safe(item.thumbnail)?.let { fixed += soviaFillSongArtwork(item.id,it) }
                        // Fill only absent relationships; never overwrite user data or existing catalog links.
                        if (existing.artists.isEmpty()) {
                            item.artists.filter { it.id?.let(artistId::matches) == true && it.name.isNotBlank() }
                                .distinctBy { it.id }.take(12).forEachIndexed { position, a ->
                                    val id = a.id ?: return@forEachIndexed
                                    insert(ArtistEntity(id=id,name=a.name.take(512)))
                                    insert(SongArtistMap(item.id,id,position))
                                }
                        }
                        val a = item.album
                        if (existing.album == null && song.albumId.isNullOrBlank() && a != null && albumId.matches(a.id) && a.name.isNotBlank()) {
                            insert(AlbumEntity(id=a.id,title=a.name.take(512),songCount=0,duration=0))
                            insert(SongAlbumMap(item.id,a.id,0))
                            soviaFillSongAlbum(item.id,a.id,a.name.take(512))
                        }
                    }
                }
            }
            advance("songs",songs,80)
            val artists = db.soviaMissingArtistArtwork(cursor("artists"),4)
            for (id in artists.filter(artistId::matches)) {
                verify()
                val item = withTimeoutOrNull(4000L) { YouTube.artist(id).getOrNull()?.artist }
                currentCoroutineContext().ensureActive()
                val url = item?.takeIf { it.id == id }?.thumbnail?.let(SoviaArtworkUrls::safe) ?: continue
                db.withTransaction { verify(); check(soviaCloudOwnerBlocking()?.uid==uid); fixed += soviaFillArtistArtwork(id,url) }
            }
            advance("artists",artists,4)
            val albums = db.soviaMissingAlbumArtwork(cursor("albums"),4)
            for (id in albums.filter(albumId::matches)) {
                verify()
                val item = withTimeoutOrNull(4000L) { YouTube.album(id,withSongs=false).getOrNull()?.album }
                currentCoroutineContext().ensureActive()
                val url = item?.takeIf { it.id == id }?.thumbnail?.let(SoviaArtworkUrls::safe) ?: continue
                db.withTransaction { verify(); check(soviaCloudOwnerBlocking()?.uid==uid); fixed += soviaFillAlbumArtwork(id,url) }
            }
            advance("albums",albums,4)
            verify()
            Progress(fixed, songs.size == 80 || artists.size == 4 || albums.size == 4)
        }
    }
}
