package com.sovia.music.lyrics

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** Use a single descriptor owner, including when parsing or I/O fails. */
fun readEmbeddedLyrics(context: Context, uri: Uri): String? {
    return try {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { stream ->
            EmbeddedLyrics.find(PositionalLyricsSource(stream.channel))
        }
    } catch (_: Exception) {
        null
    }
}

private class PositionalLyricsSource(private val file: FileChannel) : EmbeddedLyrics.Source {
    override val size = file.size()

    override fun read(position: Long, length: Int): ByteArray {
        if (position !in 0L until size || length <= 0) return ByteArray(0)
        val bytes = ByteArray(minOf(length.toLong(),size-position).toInt())
        val target = ByteBuffer.wrap(bytes)
        while (target.hasRemaining()) {
            val offset = position + target.position()
            if (file.read(target,offset) <= 0) break
        }
        return if (target.hasRemaining()) bytes.copyOf(target.position()) else bytes
    }
}
