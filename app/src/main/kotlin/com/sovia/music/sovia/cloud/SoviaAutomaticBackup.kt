package com.sovia.music.sovia.cloud

import android.content.Context
import androidx.datastore.preferences.core.*
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.*
import com.sovia.music.db.entities.*
import com.sovia.music.utils.dataStore
import com.mochyy.mochymusic.playback.PlayerConnection
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Atomic chunked account backup. No background uploads without explicit consent.
 * A revision comparison prevents a stale phone from overwriting a newer backup. */
internal class SoviaAutomaticBackup(context: Context, private val db: MusicDatabase) {
    private val app = context.applicationContext
    private val store = app.dataStore
    private val auth = FirebaseAuth.getInstance()
    private val cloud = FirebaseFirestore.getInstance()
    private val local = app.getSharedPreferences("sovia_auto_backup_v2", Context.MODE_PRIVATE)
    private val pattern = Regex("^[0-9a-f]{32}$")
    private val maxBytes = SoviaChunkBackup.MAX_RAW
    private val maxEvents = SoviaChunkBackup.MAX_EVENTS
    private val maxPlayed = 604800000L
    // SOVIA R12: profile photos remain local-only.
    private val resumeKey = stringPreferencesKey("soviaCloudResumeV2")
    private fun revision() = UUID.randomUUID().toString().replace("-", "")
    private fun validId(id: String) = id.length in 1..512 && '/' !in id && id.none { Character.isISOControl(it) }
    private fun clean(s: String?, max: Int) = s.orEmpty().filterNot { Character.isISOControl(it) }.take(max)
    private fun online(s: SongEntity) = !s.isLocal && !s.isUploaded && s.localUri.isNullOrBlank() && validId(s.id)
    private fun ref(uid: String) = cloud.collection("soviaCloudV2").document(uid).collection("state").document("backup")
    private suspend fun <T> Task<T>.awaitCloud(): T = suspendCancellableCoroutine { c ->
        addOnCompleteListener { t -> if(c.isActive) {
            if(t.isCanceled) c.cancel() else if(t.isSuccessful) c.resume(t.result)
            else c.resumeWithException(t.exception ?: IllegalStateException("Cloud request failed"))
        } }
    }
    private fun verify(uid: String) {
        check(SoviaHistoryPolicy.enabled) { "Cloud not released" }
        check(auth.currentUser?.uid == uid) { "Account changed" }
    }
    private suspend fun verifyOwner(uid: String) { verify(uid); check(db.soviaCloudOwner()?.uid == uid); verify(uid) }
    private fun stateKey(uid: String, field: String) = "$uid:$field"
    private fun expected(uid: String) = local.getString(stateKey(uid,"revision"), null)
    fun active(uid: String) = expected(uid) != null && local.getBoolean(stateKey(uid,"active"),false)
    fun status(uid: String) = local.getString(stateKey(uid,"status"), "Not enabled").orEmpty()
    private fun state(uid: String, rev: String?, enabled: Boolean, message: String) {
        check(local.edit().putString(stateKey(uid,"revision"),rev).putBoolean(stateKey(uid,"active"),enabled)
            .putString(stateKey(uid,"status"),message).commit()) { "Could not persist backup state" }
    }
    private fun pause(uid: String, message: String) { state(uid,expected(uid),false,message) }
    suspend fun disable(uid: String) = lock.withLock { pause(uid,"Automatic backup paused") }
    private suspend fun bind(uid: String) { verify(uid); db.soviaInsertCloudOwner(SoviaCloudOwner(uid=uid)); verifyOwner(uid) }

    data class Resume(val id: String, val position: Long)
    /** Player reads must stay on its application thread. Only an online item already in Room is saved. */
    private suspend fun current(player: PlayerConnection?): Resume? = withContext(Dispatchers.Main.immediate) {
        val p = runCatching { player?.player }.getOrNull() ?: return@withContext null
        val id = p.currentMediaItem?.mediaId ?: return@withContext null
        if(!validId(id) || p.currentPosition !in 0L..maxPlayed) null else Resume(id,p.currentPosition)
    }
    suspend fun resumePoint(): Resume? {
        val uid = auth.currentUser?.uid ?: return null
        verifyOwner(uid)
        val raw = store.data.first()[resumeKey] ?: return null
        return runCatching { val j=JSONObject(raw); if(j.getString("uid")!=uid) null else Resume(j.getString("id"),j.getLong("position")) }.getOrNull()
    }
    private data class Track(val id:String,val title:String,val duration:Int,val artistId:String,val artist:String,val albumId:String,val album:String)
    private data class Play(val key:String,val id:String,val stamp:Long,val time:Long)
    private data class Snapshot(val library:String,val prefs:JSONObject,val tracks:Map<String,Track>,val events:List<Play>,val resume:Resume?)
    private suspend fun capture(uid:String,player:PlayerConnection?):String {
        val point=current(player)
        return withContext(Dispatchers.IO) {
            verifyOwner(uid)
            val tracks=linkedMapOf<String,Track>()
            suspend fun add(id:String):Boolean {
                if(id in tracks) return true
                val song=db.getSongById(id) ?: return false
                if(!online(song.song)) return false
                val artist=song.artists.firstOrNull { !it.isLocal && !it.isPrivatelyOwnedArtist && validId(it.id) }
                val album=song.album?.takeIf { !it.isLocal && !it.isUploaded && validId(it.id) }
                tracks[id]=Track(id,clean(song.song.title,512).ifBlank { "Unknown track" },song.song.duration.coerceIn(-1,604800),artist?.id.orEmpty(),clean(artist?.name,512),album?.id.orEmpty(),clean(album?.title,512))
                return true
            }
            val events=JSONArray();var after=0L
            while(true) {
                verify(uid)
                val page=db.soviaHistoryPage(after,100)
                if(page.isEmpty()) break
                for(e in page) {
                    val stamp=e.timestamp.toInstant(ZoneOffset.UTC).toEpochMilli()
                    if(!pattern.matches(e.syncId) || e.playTime !in 0L..maxPlayed || stamp<=0 || !add(e.songId)) continue
                    check(events.length()<maxEvents) { "History exceeds device safety limit; previous backup retained" }
                    events.put(JSONArray(listOf(e.syncId,e.songId,stamp,e.playTime)))
                }
                after=page.last().id
            }
            val resumed=point?.takeIf { add(it.id) }
            // A restored position survives until there is a real current online track on this device.
            val old=resumePoint()
            val finalPoint=resumed ?: old?.takeIf { add(it.id) }
            val rows=JSONArray();tracks.values.forEach { t -> rows.put(JSONArray(listOf(t.id,t.title,t.duration,t.artistId,t.artist,t.albumId,t.album))) }
            val root=JSONObject().put("library",JSONObject(SoviaLibraryBackup(db).capturePayload(uid)))
                .put("preferences",JSONObject(SoviaAppearanceBackup(app,db).captureValues(uid)))
                .put("tracks",rows).put("events",events).put("photo", "")
                .put("resume",finalPoint?.let { JSONArray(listOf(it.id,it.position)) } ?: JSONObject.NULL)
            val raw=root.toString();check(raw.toByteArray(Charsets.UTF_8).size<=maxBytes) { "Backup exceeds device safety limit; previous backup retained" }
            parse(raw);verifyOwner(uid);raw
        }
    }
    private fun parse(raw:String):Snapshot {
        check(raw.toByteArray(Charsets.UTF_8).size<=maxBytes)
        val j=JSONObject(raw);check(j.keys().asSequence().toSet()==setOf("library","preferences","tracks","events","photo","resume"))
        val tracks=linkedMapOf<String,Track>();val rows=j.getJSONArray("tracks");check(rows.length()<=maxEvents+1)
        for(i in 0 until rows.length()) {
            val a=rows.getJSONArray(i);check(a.length()==7)
            val t=Track(a.getString(0),a.getString(1),a.getInt(2),a.getString(3),a.getString(4),a.getString(5),a.getString(6))
            check(validId(t.id) && t.title.isNotBlank() && t.title.length<=512 && t.duration in -1..604800)
            check((t.artistId.isEmpty()||validId(t.artistId))&&(t.albumId.isEmpty()||validId(t.albumId))&&t.artist.length<=512&&t.album.length<=512)
            check(tracks.put(t.id,t)==null)
        }
        val ev=j.getJSONArray("events");check(ev.length()<=maxEvents);val keys=hashSetOf<String>()
        val plays=(0 until ev.length()).map { i -> val a=ev.getJSONArray(i);check(a.length()==4);val e=Play(a.getString(0),a.getString(1),a.getLong(2),a.getLong(3));check(pattern.matches(e.key)&&keys.add(e.key)&&e.id in tracks&&e.stamp>0&&e.time in 0L..maxPlayed);e }
        val resume=if(j.isNull("resume")) null else j.getJSONArray("resume").let { a -> check(a.length()==2);Resume(a.getString(0),a.getLong(1)).also { check(it.id in tracks && it.position in 0L..maxPlayed) } }
        return Snapshot(j.getJSONObject("library").toString(),j.getJSONObject("preferences"),tracks,plays,resume)
    }
    private suspend fun applySnapshot(uid:String,raw:String) = withContext(Dispatchers.IO) {
        verifyOwner(uid);val snap=parse(raw)
        val lib=SoviaLibraryBackup(db);val prefs=SoviaAppearanceBackup(app,db)
        lib.validatePayload(snap.library);prefs.validateValues(snap.prefs)
        // Idempotent insert-only restore, not a destructive merge into another device's library.
        db.withTransaction {
            verify(uid);check(soviaCloudOwnerBlocking()?.uid==uid)
            for(t in snap.tracks.values) {
                val existing=getSongByIdBlocking(t.id)?.song
                if(existing!=null) { check(online(existing)) { "Local track conflicts with backup" };continue }
                if(t.albumId.isNotEmpty()&&t.album.isNotBlank()) insert(AlbumEntity(id=t.albumId,title=t.album,songCount=0,duration=0))
                insert(SongEntity(id=t.id,title=t.title,duration=t.duration,albumId=t.albumId.takeIf { it.isNotEmpty()&&t.album.isNotBlank() },albumName=t.album.takeIf { it.isNotBlank() }))
                if(t.artistId.isNotEmpty()&&t.artist.isNotBlank()) { insert(ArtistEntity(id=t.artistId,name=t.artist));insert(SongArtistMap(t.id,t.artistId,0)) }
                if(t.albumId.isNotEmpty()&&t.album.isNotBlank()) insert(SongAlbumMap(t.id,t.albumId,0))
            }
            for(e in snap.events) {
                verify(uid)
                if(soviaHistoryEventBlocking(e.key)==null) {
                    val timestamp=LocalDateTime.ofInstant(Instant.ofEpochMilli(e.stamp),ZoneOffset.UTC)
                    if(soviaInsertRestoredHistory(Event(songId=e.id,timestamp=timestamp,playTime=e.time,syncId=e.key))!=-1L) incrementTotalPlayTime(e.id,e.time)
                }
            }
        }
        lib.restorePayload(uid,snap.library);prefs.applyValues(uid,snap.prefs)
        // Do not read, replace or delete any local profile picture on restore.
        store.edit { p ->
            verify(uid)
            if (snap.resume != null) {
                p[resumeKey] = JSONObject().put("uid", uid).put("id", snap.resume.id)
                    .put("position", snap.resume.position).toString()
            } else p.remove(resumeKey)
        }
    }
    private fun chunkRef(uid: String, id: String) = cloud.collection("soviaCloudV3").document(uid).collection("chunks").document(id)
    private fun version(doc: com.google.firebase.firestore.DocumentSnapshot): Long {
        if (!doc.exists()) return 0L
        val v = doc.getLong("schemaVersion") ?: error("Missing backup version")
        check(v == 2L || v == 3L) { "Unsupported backup version" }
        return v
    }
    private fun previousPieces(doc: com.google.firebase.firestore.DocumentSnapshot): Map<String, Int> {
        if (version(doc) != 3L || doc.getBoolean("deleted") == true) return emptyMap()
        return SoviaChunkBackup.readManifest(doc.getString("payload") ?: error("Missing backup manifest")).unique
    }
    private suspend fun load(uid: String, doc: com.google.firebase.firestore.DocumentSnapshot): String = withContext(Dispatchers.IO) {
        verifyOwner(uid)
        check(doc.exists() && doc.getBoolean("deleted") == false) { "No backup available" }
        val payload = doc.getString("payload") ?: error("Missing backup payload")
        if (version(doc) == 2L) {
            check(payload.toByteArray(Charsets.UTF_8).size <= 720000)
            return@withContext JSONObject(payload).put("photo", "").toString()
        }
        val manifest = SoviaChunkBackup.readManifest(payload)
        val pieces = linkedMapOf<String, String>()
        // Bound the number of concurrent requests. A changed revision is retried, never merged.
        for (ids in manifest.unique.keys.chunked(4)) {
            verify(uid)
            val batch = coroutineScope {
                ids.map { id -> async {
                    val item = chunkRef(uid, id).get(Source.SERVER).awaitCloud()
                    check(item.exists() && item.getLong("schemaVersion") == 3L) { "Missing backup piece; retry restore" }
                    id to (item.getString("payload") ?: error("Missing backup piece payload"))
                } }.awaitAll()
            }
            pieces.putAll(batch)
        }
        val raw = SoviaChunkBackup.unpack(manifest, pieces)
        verifyOwner(uid)
        val latest = ref(uid).get(Source.SERVER).awaitCloud()
        check(latest.getString("revision") == doc.getString("revision") && latest.getBoolean("deleted") == false) {
            "Backup changed during restore; retry on an empty device"
        }
        raw
    }
    private suspend fun replace(uid: String, prior: String?, payload: String, deleted: Boolean = false): String {
        val packed = if (deleted) null else withContext(Dispatchers.IO) { SoviaChunkBackup.pack(payload) }
        return replacePacked(uid, prior, packed)
    }
    private suspend fun replacePacked(uid: String, prior: String?, packed: SoviaChunkBackup.Packed?): String {
        verifyOwner(uid)
        val next = revision()
        cloud.runTransaction { tx ->
            verify(uid)
            val doc = tx.get(ref(uid))
            val actual = doc.getString("revision")
            if (actual != prior || (doc.exists() && actual == null)) throw IllegalStateException("Newer backup on another device; automatic backup paused")
            val old = previousPieces(doc)
            val pieces = packed?.pieces.orEmpty()
            SoviaChunkBackup.checkDelta(old, pieces)
            // All changed pieces, removed pieces and the manifest commit atomically.
            // A failed transaction leaves the entire previous revision intact.
            for ((id, value) in pieces) if (id !in old) {
                tx.set(chunkRef(uid, id), mapOf("schemaVersion" to 3L, "payload" to value))
            }
            for (id in old.keys - pieces.keys) tx.delete(chunkRef(uid, id))
            tx.set(ref(uid), mapOf("schemaVersion" to 3L, "revision" to next, "previous" to (prior ?: ""),
                "payload" to (packed?.manifest ?: ""), "deleted" to (packed == null)))
            true
        }.awaitCloud()
        verify(uid)
        return next
    }
    /** Initial cloud creation is explicit. Existing account backups are never silently replaced. */
    suspend fun start(uid:String,player:PlayerConnection?)=lock.withLock {
        bind(uid);val doc=ref(uid).get(Source.SERVER).awaitCloud();verify(uid)
        check(!doc.exists()||doc.getBoolean("deleted")==true) { "Backup exists. Restore it on an empty device instead." }
        val raw=capture(uid,player);val next=replace(uid,doc.getString("revision"),raw)
        state(uid,next,true,"Backup saved")
    }
    suspend fun restore(uid:String)=lock.withLock {
        bind(uid);val doc=ref(uid).get(Source.SERVER).awaitCloud();verify(uid)
        check(doc.exists()&&doc.getBoolean("deleted")==false&&version(doc) in 2L..3L) { "No backup available" }
        val rev=doc.getString("revision")?.takeIf { pattern.matches(it) } ?: error("Invalid backup revision")
        val pending=local.getString(stateKey(uid,"restoring"),null)
        if(pending!=rev) {
            check(db.soviaHistoryPage(0,1).isEmpty()&&db.likedSongsByRowIdAsc().first().isEmpty()&&db.playlistsByCreateDateAsc().first().isEmpty()) { "Restore requires an empty listening history and library; existing local data was not changed" }
            check(local.edit().putString(stateKey(uid,"restoring"),rev).commit())
        }
        pause(uid,"Restoring account backup")
        val raw=load(uid,doc)
        applySnapshot(uid,raw)
        val next=replace(uid,rev,raw)
        state(uid,next,true,"Restored; automatic backup enabled on this device")
        local.edit().remove(stateKey(uid,"restoring")).commit()
    }
    suspend fun resumeBackup(uid:String)=lock.withLock {
        verifyOwner(uid);val prior=expected(uid)?:error("No previous backup on this device")
        val doc=ref(uid).get(Source.SERVER).awaitCloud();verify(uid)
        check(doc.getString("revision")==prior&&doc.getBoolean("deleted")==false) { "Another device owns the latest backup" }
        state(uid,prior,true,"Automatic backup enabled")
    }
    suspend fun sync(uid:String,player:PlayerConnection?)=lock.withLock {
        if(!active(uid)) return@withLock
        verifyOwner(uid);val prior=expected(uid)?:return@withLock
        val raw=capture(uid,player)
        val doc=ref(uid).get(Source.SERVER).awaitCloud();verify(uid)
        if(doc.getString("revision")!=prior||doc.getBoolean("deleted")!=false) { pause(uid,"Backup changed on another device; automatic backup paused");return@withLock }
        val packed=withContext(Dispatchers.IO) { SoviaChunkBackup.pack(raw) }
        if(version(doc)==3L && doc.getString("payload")==packed.manifest) { state(uid,prior,true,"Up to date");return@withLock }
        val next=try { replacePacked(uid,prior,packed) } catch(e:IllegalStateException) { pause(uid,"Backup conflict; automatic backup paused");throw e }
        state(uid,next,true,"Backup saved")
    }
    suspend fun deleteBackup(uid:String)=lock.withLock {
        verifyOwner(uid);pause(uid,"Deleting cloud backup")
        val doc=ref(uid).get(Source.SERVER).awaitCloud();verify(uid)
        if(doc.exists()) { val rev=doc.getString("revision")?:error("Invalid revision");val next=replace(uid,rev,"",true);state(uid,next,false,"Cloud backup deleted; local data unchanged") }
        else state(uid,null,false,"No cloud backup")
    }
    companion object { private val lock=Mutex() }
}
