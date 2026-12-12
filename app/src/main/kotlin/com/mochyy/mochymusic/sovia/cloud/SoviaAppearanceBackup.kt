package com.mochyy.mochymusic.sovia.cloud

import android.content.Context
import androidx.datastore.preferences.core.*
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.utils.dataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Explicit snapshots only. No credentials, files, tokens, source configuration or device IDs. */
internal class SoviaAppearanceBackup(context: Context, private val db: MusicDatabase) {
    private val store = context.applicationContext.dataStore
    private val auth = FirebaseAuth.getInstance()
    private val cloud = FirebaseFirestore.getInstance()
    private val booleans = listOf("dynamicTheme", "pureBlack", "pureBlackMiniPlayer", "discRotatingAnimation", "canvasThumbnailAnimation")
    private val choices = mapOf(
        "homeStyle" to setOf("MOCHYY", "LISTEN_NOW", "HOP_IN"),
        "playlistStyle" to setOf("FLOW", "CLASSIC", "MINIMAL"),
        "playerStyle" to setOf("FLAGSHIP", "TURNTABLE", "VIDEO", "IPOD", "POSTER", "TIMELINE", "LYRICS", "BEDSIDE", "BEDSIDE_TILES"),
        "ipodTheme" to setOf("SILVER", "BLACK", "U2", "TRUE_DARK")
    )
    private fun checkUid(uid: String) {
        check(SoviaHistoryPolicy.enabled) { "Cloud is not enabled in this build" }
        check(auth.currentUser?.uid == uid) { "Account changed" }
    }
    private suspend fun owner(): String {
        val uid = auth.currentUser?.uid ?: error("Sign in first")
        checkUid(uid)
        check(db.soviaCloudOwner()?.uid == uid) { "Bind this library in Cloud History first" }
        checkUid(uid)
        return uid
    }
    private fun ref(uid: String) = cloud.collection("soviaCloudV1").document(uid).collection("preferences").document("appearance")
    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { c ->
        addOnCompleteListener { t ->
            if (c.isActive) {
                if (t.isCanceled) c.cancel()
                else if (t.isSuccessful) c.resume(t.result)
                else c.resumeWithException(t.exception ?: IllegalStateException("Cloud operation failed"))
            }
        }
    }
    suspend fun backup(): Int {
        val uid = owner()
        val prefs = store.data.first()
        val values = mutableMapOf<String, Any>("schemaVersion" to 1L)
        for (name in booleans) prefs[booleanPreferencesKey(name)]?.let { values[name] = it }
        for ((name, allowed) in choices) prefs[stringPreferencesKey(name)]?.takeIf { it in allowed }?.let { values[name] = it }
        prefs[intPreferencesKey("selectedThemeColor")]?.let { values["selectedThemeColor"] = it.toLong() }
        checkUid(uid)
        // Online transaction avoids an offline write being queued for a different login session.
        cloud.runTransaction { transaction ->
            checkUid(uid)
            transaction.set(ref(uid), values)
            true
        }.awaitResult()
        return values.size - 1
    }
    suspend fun restore(): Int {
        val uid = owner()
        val document = ref(uid).get(Source.SERVER).awaitResult()
        checkUid(uid)
        if (!document.exists()) return 0
        check(document.getLong("schemaVersion") == 1L) { "Unsupported settings version" }
        val values = document.data ?: error("Missing settings")
        val allowedKeys = booleans.toSet() + choices.keys + setOf("selectedThemeColor", "schemaVersion")
        check(values.keys.all { it in allowedKeys }) { "Unexpected settings" }
        var count = 0
        // Validate the entire snapshot before making an atomic DataStore edit.
        for (name in booleans) check(!values.containsKey(name) || values[name] is Boolean)
        for ((name, allowed) in choices) check(!values.containsKey(name) || (values[name] as? String) in allowed)
        val color = values["selectedThemeColor"]
        check(!values.containsKey("selectedThemeColor") || (color is Long && color in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()))
        check(db.soviaCloudOwner()?.uid == uid)
        store.edit { prefs ->
            checkUid(uid)
            for (name in booleans) (values[name] as? Boolean)?.let { prefs[booleanPreferencesKey(name)] = it; count++ }
            for (name in choices.keys) (values[name] as? String)?.let { prefs[stringPreferencesKey(name)] = it; count++ }
            (color as? Long)?.let { prefs[intPreferencesKey("selectedThemeColor")] = it.toInt(); count++ }
        }
        return count
    }
}
