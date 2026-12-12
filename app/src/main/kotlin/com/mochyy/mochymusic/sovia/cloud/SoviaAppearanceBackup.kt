package com.mochyy.mochymusic.sovia.cloud

import android.content.Context
import androidx.datastore.preferences.core.*
import com.google.firebase.auth.FirebaseAuth
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.utils.dataStore
import kotlinx.coroutines.flow.first

/** Explicit snapshots only. No credentials, files, tokens, source configuration or device IDs. */
internal class SoviaAppearanceBackup(context: Context, private val db: MusicDatabase) {
    private val store = context.applicationContext.dataStore
    private val auth = FirebaseAuth.getInstance()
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
    suspend fun captureValues(uid: String): Map<String, Any> {
        check(owner() == uid)
        val prefs = store.data.first()
        val values = mutableMapOf<String, Any>("schemaVersion" to 1L)
        for (name in booleans) prefs[booleanPreferencesKey(name)]?.let { values[name] = it }
        for ((name, allowed) in choices) prefs[stringPreferencesKey(name)]?.takeIf { it in allowed }?.let { values[name] = it }
        prefs[intPreferencesKey("selectedThemeColor")]?.let { values["selectedThemeColor"] = it.toLong() }
        checkUid(uid)
        return values
    }
    private fun checkedValues(json: org.json.JSONObject): Map<String, Any> {
        val values = json.keys().asSequence().associateWith { name ->
            val value = json.get(name)
            if ((name == "schemaVersion" || name == "selectedThemeColor") && value is Int) value.toLong() else value
        }
        check(values["schemaVersion"] == 1L) { "Unsupported settings version" }
        val allowedKeys = booleans.toSet() + choices.keys + setOf("selectedThemeColor", "schemaVersion")
        check(values.keys.all { it in allowedKeys }) { "Unexpected settings" }
        // Validate the entire snapshot before making an atomic DataStore edit.
        for (name in booleans) check(!values.containsKey(name) || values[name] is Boolean)
        for ((name, allowed) in choices) check(!values.containsKey(name) || (values[name] as? String) in allowed)
        val color = values["selectedThemeColor"]
        check(!values.containsKey("selectedThemeColor") || (color is Long && color in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()))
        return values
    }
    fun validateValues(json: org.json.JSONObject) { checkedValues(json) }
    suspend fun applyValues(uid: String, json: org.json.JSONObject): Int {
        check(owner() == uid)
        val values = checkedValues(json)
        val color = values["selectedThemeColor"]
        var count = 0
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
