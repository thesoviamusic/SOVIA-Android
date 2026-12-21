package com.sovia.music.playback

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener

@UnstableApi
class LocalBypassDataSource(
    private val local: DataSource,
    private val cached: DataSource,
) : DataSource {
    private var active: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        local.addTransferListener(transferListener)
        if (local !== cached) cached.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        check(active == null) { "Close the previous source before opening another." }
        val selected = if (isOnPhone(dataSpec.uri)) local else cached
        active = selected
        return selected.open(dataSpec)
        // DataSource callers must close after a failed open as well.
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        checkNotNull(active) { "No open audio source." }.read(buffer, offset, length)

    override fun getUri(): Uri? = active?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        active?.responseHeaders.orEmpty()

    override fun close() {
        val source = active ?: return
        active = null
        source.close()
    }

    class Factory(private val local: DataSource.Factory, private val cached: DataSource.Factory) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            LocalBypassDataSource(local.createDataSource(), cached.createDataSource())
    }

    companion object {
        private val localSchemes = setOf("content", "file", "android.resource", "asset")
        fun isOnPhone(uri: Uri): Boolean = uri.scheme in localSchemes
    }
}
