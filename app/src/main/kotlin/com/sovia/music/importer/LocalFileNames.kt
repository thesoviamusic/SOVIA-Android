package com.sovia.music.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

object LocalFileNames {
    enum class Kind { Audio, Lyrics, Image, Other }
    data class Guess(val artist: String?, val title: String)

    private val byExtension: Map<String,Kind> = buildMap {
        for (ext in "mp3 m4a aac flac ogg opus wav wma alac aiff aif ape mka webm oga wv dsf dff amr 3gp".split(' ')) put(ext,Kind.Audio)
        for (ext in "lrc elrc lrcx ttml xml srt vtt ass ssa txt yrc qrc krc".split(' ')) put(ext,Kind.Lyrics)
        for (ext in "jpg jpeg png webp bmp gif heic heif avif".split(' ')) put(ext,Kind.Image)
    }
    private val unsupported = "wma aiff aif ape wv dsf dff".split(' ').toHashSet()
    private val unsupportedMimes = setOf(
        "audio/x-ms-wma","audio/aiff","audio/x-aiff","audio/ape","audio/x-ape","audio/x-monkeys-audio",
        "audio/wavpack","audio/x-wavpack","audio/dsf","audio/x-dsf","audio/dff","audio/x-dff","audio/x-dsd",
    )
    private val covers = listOf("cover","folder","front","album","albumart","artwork","albumartsmall")
        .withIndex().associate { it.value to it.index }
    private val trackPrefix = Regex("^(?:\\d{1,3}\\s*[.)_-]\\s*|0\\d\\s+)(?=\\S)")
    private val separator = Regex("\\s+[-–—]\\s+")
    private val spaces = Regex("\\s+")

    private fun extension(name: String) = name.substringAfterLast('.',"").lowercase()

    fun kind(name: String, mime: String? = null): Kind {
        val ext = byExtension[extension(name)]
        return when {
            ext == Kind.Lyrics -> Kind.Lyrics
            ext == Kind.Audio || mime?.startsWith("audio/") == true -> Kind.Audio
            ext == Kind.Image || mime?.startsWith("image/") == true -> Kind.Image
            else -> Kind.Other
        }
    }

    fun canPlay(name: String, mime: String? = null): Boolean =
        extension(name) !in unsupported && mime?.lowercase() !in unsupportedMimes

    fun of(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.path?.let { File(it).name }
        val displayName = try {
            context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
            }
        } catch (_: Exception) { null }
        if (!displayName.isNullOrBlank()) return displayName
        val leaf = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: return null
        return leaf.takeIf { '.' in it && it.substringBeforeLast('.').isNotBlank() }
    }

    fun withoutExtension(name: String): String =
        if (byExtension.containsKey(extension(name))) name.substringBeforeLast('.') else name

    fun guess(fileName: String): Guess {
        val stem = withoutExtension(fileName).trim().let {
            if (' ' !in it) it.replace('_',' ') else it
        }
        val clean = spaces.replace(trackPrefix.replaceFirst(stem,"")," ").trim()
        val split = separator.find(clean)
        if (split != null) {
            val artist = clean.substring(0,split.range.first).trim()
            val title = clean.substring(split.range.last+1).trim()
            if (artist.isNotBlank() && title.isNotBlank()) return Guess(artist,title)
        }
        return Guess(null,clean)
    }

    fun matchKey(fileName: String): String =
        spaces.replace(withoutExtension(fileName).lowercase().replace('_',' ')," ").trim()

    fun folderCoverRank(fileName: String): Int? = covers[matchKey(fileName)]
}
