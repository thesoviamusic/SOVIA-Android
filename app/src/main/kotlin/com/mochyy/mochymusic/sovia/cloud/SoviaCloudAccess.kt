package com.mochyy.mochymusic.sovia.cloud

import com.google.firebase.auth.FirebaseAuth
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.SoviaCloudOwner

/** Local binding guard only. No Firestore access or upload is performed here.
 *  Before wiring sync, isolate each account's local playback/library and review legacy data.
 */
class SoviaCloudAccess(private val database: MusicDatabase) {
    enum class State { SignedOut, Unbound, WrongAccount, Disabled, Bound }

    private fun currentUid(): String? =
        runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
            ?.takeIf { it.isNotBlank() }

    suspend fun state(): State {
        val uid = currentUid() ?: return State.SignedOut
        val owner = database.soviaCloudOwner() ?: return State.Unbound
        if (currentUid() != uid) return State.SignedOut
        if (owner.uid != uid) return State.WrongAccount
        return if (owner.enabled) State.Bound else State.Disabled
    }

    /** Requires explicit user confirmation of which account owns this local library.
     *  Binding does NOT approve uploading old history, and sync remains disabled.
     */
    suspend fun bindDisabled(confirmed: Boolean): State {
        if (!confirmed) return state()
        val uid = currentUid() ?: return State.SignedOut
        database.soviaInsertCloudOwner(SoviaCloudOwner(uid = uid))
        return state()
    }

    /** Fail closed on logout or ownership mismatch; never replace the owner. */
    suspend fun disableForCurrentAccount() {
        val uid = currentUid() ?: return
        database.soviaDisableCloudOwner(uid)
    }
}
