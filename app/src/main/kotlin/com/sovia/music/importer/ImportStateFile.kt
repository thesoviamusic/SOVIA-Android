package com.sovia.music.importer

import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException

/** Shared atomic persistence for import/sync journals; callers serialize access with their existing locks. */
internal fun readImportState(file: File): String? {
    return try {
        AtomicFile(file).readFully().toString(Charsets.UTF_8)
    } catch (_: FileNotFoundException) {
        null
    }
}

internal fun writeImportState(file: File, value: String) {
    val atomic = AtomicFile(file)
    val bytes = value.toByteArray(Charsets.UTF_8)
    val stream = atomic.startWrite()
    try {
        stream.write(bytes)
        atomic.finishWrite(stream)
    } catch (e: Exception) {
        atomic.failWrite(stream)
        throw e
    }
}

internal fun deleteImportState(file: File): Boolean {
    AtomicFile(file).delete()
    return !file.exists() && !File(file.path + ".bak").exists() && !File(file.path + ".new").exists()
}
