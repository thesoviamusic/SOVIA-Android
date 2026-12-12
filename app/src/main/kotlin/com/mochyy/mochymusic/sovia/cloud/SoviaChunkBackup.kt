package com.mochyy.mochymusic.sovia.cloud

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** Independent sections and content-addressed compressed pieces. No picture data is stored. */
internal object SoviaChunkBackup {
    const val MAX_RAW = 32 * 1024 * 1024
    const val MAX_EVENTS = 200_000
    private const val PIECE = 192 * 1024
    private const val MAX_PARTS = 180
    private const val MAX_ENCODED = 270_000
    private const val MAX_MANIFEST = 64_000
    private const val MAX_DELTA = 6L * 1024 * 1024
    // Bound the complete stored footprint so even deletion or full replacement fits one transaction.
    private const val MAX_FOOTPRINT = MAX_DELTA / 2
    private val names = listOf("library", "preferences", "tracks", "events", "resume")
    private val idPattern = Regex("^[0-9a-f]{64}$")
    data class Part(val id: String, val size: Int)
    data class Manifest(val sections: Map<String, List<Part>>) {
        val unique: Map<String, Int> get() = sections.values.flatten().associate { it.id to it.size }
    }
    data class Packed(val manifest: String, val pieces: Map<String, String>)
    private fun digest(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.US_ASCII)).joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun encode(raw: ByteArray): String {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(raw) }
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP).also {
            check(it.length in 1..MAX_ENCODED)
        }
    }
    private fun decode(part: Part, value: String): ByteArray {
        check(value.length == part.size && value.length in 1..MAX_ENCODED && digest(value) == part.id) { "Cloud backup piece failed integrity check" }
        val out = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(Base64.decode(value, Base64.NO_WRAP))).use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                check(out.size() + n <= PIECE) { "Cloud backup piece exceeds decoded limit" }
                out.write(buffer, 0, n)
            }
        }
        return out.toByteArray().also { check(it.isNotEmpty()) }
    }
    fun pack(raw: String): Packed {
        check(raw.toByteArray(Charsets.UTF_8).size <= MAX_RAW) { "Backup exceeds device safety limit" }
        val source = JSONObject(raw)
        check(source.keys().asSequence().toSet() == names.toSet() + "photo")
        val chunks = linkedMapOf<String, String>()
        val sections = JSONObject()
        var count = 0
        var total = 0L
        for (name in names) {
            // Separate sections keep append-only history from shifting likes and preferences.
            val bytes = source.get(name).toString().toByteArray(Charsets.UTF_8)
            total += bytes.size
            check(total <= MAX_RAW)
            val refs = JSONArray()
            var offset = 0
            while (offset < bytes.size) {
                check(++count <= MAX_PARTS) { "Backup exceeds chunk safety limit" }
                val end = minOf(offset + PIECE, bytes.size)
                val value = encode(bytes.copyOfRange(offset, end))
                val id = digest(value)
                chunks[id] = value
                refs.put(JSONArray(listOf(id, value.length)))
                offset = end
            }
            check(refs.length() > 0)
            sections.put(name, refs)
        }
        val manifest = JSONObject().put("format", "sovia-chunks-1").put("sections", sections).toString()
        readManifest(manifest)
        check(chunks.values.sumOf { it.length.toLong() + 8192 } <= MAX_FOOTPRINT) {
            "Compressed backup exceeds current atomic safety limit; previous backup retained"
        }
        return Packed(manifest, chunks)
    }
    fun readManifest(raw: String): Manifest {
        check(raw.length in 1..MAX_MANIFEST)
        val root = JSONObject(raw)
        check(root.keys().asSequence().toSet() == setOf("format", "sections") && root.getString("format") == "sovia-chunks-1")
        val sections = root.getJSONObject("sections")
        check(sections.keys().asSequence().toSet() == names.toSet())
        val unique = hashMapOf<String, Int>()
        var total = 0
        val result = names.associateWith { name ->
            val list = sections.getJSONArray(name)
            check(list.length() in 1..MAX_PARTS)
            (0 until list.length()).map { i ->
                check(++total <= MAX_PARTS)
                val row = list.getJSONArray(i)
                check(row.length() == 2)
                val id = row.getString(0)
                val size = row.get(1) as? Int ?: error("Invalid cloud piece size")
                check(idPattern.matches(id) && size in 1..MAX_ENCODED)
                val old = unique.put(id, size)
                check(old == null || old == size)
                Part(id, size)
            }
        }
        return Manifest(result)
    }
    fun unpack(manifest: Manifest, pieces: Map<String, String>): String {
        check(pieces.keys == manifest.unique.keys)
        val root = JSONObject()
        var total = 0L
        for (name in names) {
            val out = ByteArrayOutputStream()
            for (part in manifest.sections.getValue(name)) {
                val bytes = decode(part, pieces.getValue(part.id))
                total += bytes.size
                check(total <= MAX_RAW) { "Cloud backup exceeds decoded safety limit" }
                out.write(bytes)
            }
            val tokener = JSONTokener(out.toString("UTF-8"))
            val value = tokener.nextValue()
            check(tokener.nextClean() == '\u0000')
            root.put(name, value)
        }
        // Compatibility with the existing validated V2 data model, never a cloud picture.
        return root.put("photo", "").toString().also {
            check(it.toByteArray(Charsets.UTF_8).size <= MAX_RAW)
        }
    }
    fun checkDelta(previous: Map<String, Int>, next: Map<String, String>) {
        val added = next.keys - previous.keys
        val removed = previous.keys - next.keys
        // Firestore's request includes deleted document and index sizes, not just added bytes.
        val estimate = added.sumOf { next.getValue(it).length.toLong() + 8192 } +
            removed.sumOf { previous.getValue(it).toLong() + 8192 }
        check(added.size + removed.size + 1 <= 400 && estimate <= MAX_DELTA) {
            "Backup change exceeds safe transaction size; previous backup retained"
        }
    }
}
