// ScrobbleSendWorker.kt

package com.sovia.music.scrobble

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sovia.music.di.ScrobblerEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import timber.log.Timber

/**
 * Sends the scrobbles that couldn't go out at the time. WorkManager runs it once there's a network,
 * even with the app closed, and tries again later (each time waiting longer) while a service is down.
 */
class ScrobbleSendWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val scrobbler = EntryPointAccessors.fromApplication(applicationContext, ScrobblerEntryPoint::class.java).scrobbler()
        return try {
            if (scrobbler.send()) Result.success() else Result.retry()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Scrobble send failed")
            Result.retry()
        }
    }
}
