package com.sovia.music.core.updater

import android.util.Base64
import com.sovia.music.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.i2p.crypto.eddsa.EdDSAEngine
import net.i2p.crypto.eddsa.EdDSAPublicKey
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.spec.X509EncodedKeySpec

/** The existing SOVIA signed manifest protocol. No upstream APK fallback. */
internal object SoviaSignedOta {
    private const val origin = "https://sovia-ota-enter-516710.web.app"
    private const val publicKey = "MCowBQYDK2VwAyEA+NAiGm22OE1JmTG6ZkgGktjlJUzyDFvMEMFXG/jvI7s="
    private val lock = Mutex()
    @Volatile private var current: GithubRelease? = null
    private var checkedAt = 0L

    fun officialAsset(url: String): Boolean {
        val u = url.toHttpUrlOrNull() ?: return false
        return u.isHttps && u.port == 443 && u.username.isEmpty() && u.password.isEmpty() &&
            u.host == "github.com" && u.encodedPath.startsWith("/thesoviamusic/sovia-updates/releases/download/") &&
            u.encodedPath.endsWith(".apk", ignoreCase = true)
    }
    private fun bytes(url: String, cap: Int): ByteArray {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 12000
            connection.readTimeout = 15000
            connection.setRequestProperty("Cache-Control", "no-cache")
            check(connection.responseCode == 200) { "SOVIA update server HTTP ${connection.responseCode}" }
            return connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    check(output.size() + n <= cap) { "Update manifest exceeds limit" }
                    output.write(buffer, 0, n)
                }
                output.toByteArray()
            }
        } finally { connection.disconnect() }
    }
    suspend fun latest(force: Boolean): Result<GithubRelease?> = withContext(Dispatchers.IO) {
        lock.withLock {
            try {
                val channel = when (BuildConfig.APPLICATION_ID) {
                    "com.sovia.music.dev" -> "dev"
                    "com.sovia.music" -> "prod"
                    else -> return@withLock Result.success<GithubRelease?>(null)
                }
                val now = android.os.SystemClock.elapsedRealtime()
                if (!force && current != null && now - checkedAt < 120000L) return@withLock Result.success(current)
                val raw = bytes("$origin/$channel.json", 65536)
                val sig = Base64.decode(bytes("$origin/$channel.json.sig", 512), Base64.DEFAULT)
                check(sig.size == 64) { "Invalid SOVIA manifest signature length" }
                val verifier = EdDSAEngine(MessageDigest.getInstance("SHA-512"))
                verifier.initVerify(EdDSAPublicKey(X509EncodedKeySpec(Base64.decode(publicKey, Base64.DEFAULT))))
                verifier.update(raw)
                check(verifier.verify(sig)) { "SOVIA manifest signature invalid" }
                val j = JSONObject(String(raw, Charsets.UTF_8))
                check(j.getString("packageName") == BuildConfig.APPLICATION_ID) { "Update package mismatch" }
                val codeRaw = j.get("versionCode")
                check(codeRaw is Int || codeRaw is Long) { "Invalid version code" }
                val code = (codeRaw as Number).toLong()
                check(code in 1..Int.MAX_VALUE.toLong()) { "Invalid version code" }
                val version = j.getString("versionName")
                check(version.isNotBlank() && version.length <= 80) { "Invalid version name" }
                val url = j.getString("apkUrl")
                val digest = j.getString("sha256").lowercase(java.util.Locale.ROOT)
                check(officialAsset(url) && digest.matches(Regex("[0-9a-f]{64}"))) { "Invalid signed APK destination or hash" }
                val notes = j.optString("notes").take(16000)
                val release = GithubRelease(title = "SOVIA $version", tag = "$channel-$code", version = version,
                    body = notes, htmlUrl = "https://github.com/thesoviamusic/sovia-updates/releases/tag/$channel-$code",
                    apkUrl = url, apkName = "sovia-$channel-$code.apk", apkSizeBytes = 0L,
                    publishedAt = "", soviaVersionCode = code, soviaSha256 = digest)
                current = release
                checkedAt = now
                Result.success<GithubRelease?>(release)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { Result.failure<GithubRelease?>(e) }
        }
    }
    fun acceptsArchive(file: File, code: Long): Boolean {
        val r = current ?: return false
        if (code != r.soviaVersionCode || code <= BuildConfig.VERSION_CODE.toLong()) return false
        if (file.name != r.apkName) return false
        val expected = r.soviaSha256 ?: return false
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(65536)
                while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
            }
            md.digest().joinToString("") { "%02x".format(it) } == expected
        }.getOrDefault(false)
    }
}
