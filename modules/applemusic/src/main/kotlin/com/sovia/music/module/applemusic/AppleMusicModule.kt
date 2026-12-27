package com.sovia.music.module.applemusic

import com.sovia.music.module.api.AccountState
import com.sovia.music.module.api.DiagnosticStep
import com.sovia.music.module.api.HttpRequest
import com.sovia.music.module.api.HttpResponse
import com.sovia.music.module.api.LicenseServer
import com.sovia.music.module.api.MatchedTrack
import com.sovia.music.module.api.ModuleChoice
import com.sovia.music.module.api.ModuleHost
import com.sovia.music.module.api.ModuleInfo
import com.sovia.music.module.api.ResolveResult
import com.sovia.music.module.api.SignInSpec
import com.sovia.music.module.api.SourceModule
import com.sovia.music.module.api.SourceStream
import com.sovia.music.module.api.StreamDrm
import com.sovia.music.module.api.StreamFormat
import com.sovia.music.module.api.StreamOption
import com.sovia.music.module.api.TrackQuery
import com.sovia.music.audio.matching.CatalogTrack
import com.sovia.music.collections.BoundedCache
import com.sovia.music.audio.matching.SoviaTrackMatcher as TrackMatcher
import com.sovia.music.audio.hls.AppleHls
import com.sovia.music.audio.hls.indexOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.util.Base64

/**
 * Plays the user's own Apple Music subscription inside Mochy.
 *
 * Signing in happens on music.apple.com itself; the module keeps the web player's developer token
 * and the account's music-user token. A song is found in the catalog by title, artist and length,
 * its web-playback stream is opened, and the device's Widevine CDM decrypts it inside the
 * platform, licensed by Apple's web license server exactly as the web player in Chrome is.
 * Mochy's own player does the playing, so every effect applies.
 *
 * What it can't do: lossless, Atmos and Apple's Spatial mix (only in streams encoded for FairPlay,
 * Apple's own DRM) and downloads (no offline licenses; the audio is never decrypted outside the
 * CDM).
 */
class AppleMusicModule : SourceModule {

    override val info = ModuleInfo(
        id = Id,
        name = "Apple Music",
        version = "1.0",
        description = "Plays your Apple Music subscription in Mochy, in AAC 256, with every Audio Lab effect",
    )

    private lateinit var host: ModuleHost
    private val json = Json { ignoreUnknownKeys = true }
    private val matches = BoundedCache<String, CatalogTrack>(MaxMatchEntries)
    private val misses = BoundedCache<String, Long>(MaxMissEntries)

    override fun attach(host: ModuleHost) {
        this.host = host
    }

    override val signIn = SignInSpec(
        startUrl = "https://music.apple.com/us/library/playlists",
        origins = listOf("https://music.apple.com", "https://amp-api.music.apple.com", "https://idmsa.apple.com", "https://authorize.music.apple.com", "https://www.apple.com"),
        sessionOrigins = setOf("https://music.apple.com"),
        desktopSite = false,
        title = "Sign in to Apple Music",
        subtitle = "Your subscription plays in Mochy",
    )

    override val choices = listOf(
        ModuleChoice(
            id = ChoiceQuality,
            label = "Stream",
            options = listOf(
                StreamOption(OptionAac256, "AAC 256", "Apple Music's standard stereo stream"),
                StreamOption(OptionHe64, "HE-AAC 64", "A quarter of the data, for slow or metered networks"),
            ),
        ),
        ModuleChoice(
            id = ChoiceRegion,
            label = "Region",
            options = listOf(StreamOption(RegionAuto, "Your account's", "Searches the catalog of your Apple account's country")) +
                Regions.map { (code, name) -> StreamOption(code, name, "Searches the $name catalog. Songs your account's country doesn't license may still be refused") },
        ),
    )

    // ---- account ------------------------------------------------------------------------------

    private var userToken: String?
        get() = host.storage.get("user_token")?.takeIf { it.length in MinUserTokenLength..MaxTokenLength }
        set(value) = host.storage.set("user_token", value?.takeIf { it.length in MinUserTokenLength..MaxTokenLength })

    private var capturedDeveloperToken: String?
        get() = host.storage.get("developer_token")?.takeIf { it.length <= MaxTokenLength && DeveloperTokenPattern.matches(it) && jwtExpiryMs(it) > System.currentTimeMillis() }
        set(value) = host.storage.set("developer_token", value?.takeIf { it.length <= MaxTokenLength })

    private var storefront: String?
        get() = host.storage.get("storefront")?.takeIf(StorefrontPattern::matches)
        set(value) = host.storage.set("storefront", value?.takeIf(StorefrontPattern::matches))

    override fun accountState(): AccountState = when {
        userToken == null -> AccountState.SignedOut
        host.storage.get("expired") != null -> AccountState.Expired(host.storage.get("expired")!!)
        else -> AccountState.SignedIn(host.storage.get("account_label") ?: "Signed in")
    }

    override fun onSignInHeader(name: String, value: String, url: String): Boolean {
        if (!isAllowedTokenOrigin(url) || value.length > MaxTokenLength) return false
        val trimmed = value.trim()
        when (name.trim().lowercase()) {
            "authorization" -> {
                val token = trimmed.removePrefixIgnoreCase("Bearer ").trim()
                if (DeveloperTokenPattern.matches(token) && jwtExpiryMs(token) > System.currentTimeMillis()) {
                    capturedDeveloperToken = token
                }
            }
            "media-user-token" -> if (trimmed.length in MinUserTokenLength..MaxTokenLength && trimmed.none { it.isWhitespace() }) {
                userToken = trimmed
                host.storage.set("expired", null)
            }
        }
        return userToken != null && capturedDeveloperToken != null
    }

    override suspend fun verifyAccount(): AccountState = verifyAccount(retried = false)

    private fun verifyAccount(retried: Boolean): AccountState {
        if (userToken == null) return AccountState.SignedOut
        val response = runCatching { api("/v1/me/storefront") }.getOrElse {
            return AccountState.Expired("Apple Music couldn't be reached")
        }
        if (response.code == 401 || response.code == 403) {
            // the developer token may just have rotated; try the current one, once, before giving up
            if (!retried && refreshDeveloperToken()) return verifyAccount(retried = true)
            host.storage.set("expired", "Apple signed this session out")
            return AccountState.Expired("Apple signed this session out")
        }
        if (!response.ok) return AccountState.Expired("Apple Music didn't answer (${response.code})")
        val front = parse(response).array("data")?.firstOrNull()?.jsonObject
        val id = front?.string("id")?.takeIf(StorefrontPattern::matches)
        val country = front?.get("attributes")?.jsonObject?.string("name")?.take(MaxTextFieldLength)
        if (id != null) storefront = id
        val label = "Signed in${country?.let { " · $it" }.orEmpty()}"
        host.storage.set("account_label", label)
        host.storage.set("expired", null)
        return AccountState.SignedIn(label)
    }

    override fun signOut() {
        listOf("user_token", "developer_token", "storefront", "account_label", "expired").forEach { host.storage.set(it, null) }
        matches.clear()
        misses.clear()
    }

    // ---- finding and streaming a song ---------------------------------------------------------

    override suspend fun resolve(track: TrackQuery, picks: Map<String, String>): ResolveResult =
        diagnose(track, picks) {}

    override suspend fun diagnose(track: TrackQuery, picks: Map<String, String>, report: (DiagnosticStep) -> Unit): ResolveResult {
        val token = userToken ?: return ResolveResult.Unavailable("Sign in to Apple Music first").also {
            report(DiagnosticStep("Account", false, "Not signed in"))
        }
        if (storefront == null) {
            report(DiagnosticStep("Account", null, "Checking your account…"))
            val state = verifyAccount()
            if (state !is AccountState.SignedIn) {
                report(DiagnosticStep("Account", false, (state as? AccountState.Expired)?.reason ?: "Signed out"))
                return ResolveResult.Unavailable("Apple Music account isn't signed in")
            }
        }
        report(DiagnosticStep("Account", true, host.storage.get("account_label") ?: "Signed in"))

        val requestedRegion = picks[ChoiceRegion]
        val region = when {
            requestedRegion == null || requestedRegion == RegionAuto -> storefront ?: "us"
            Regions.any { it.first == requestedRegion } -> requestedRegion
            else -> storefront ?: "us"
        }
        val quality = picks[ChoiceQuality]?.takeIf { it == OptionAac256 || it == OptionHe64 } ?: OptionAac256
        val key = listOf(
            region,
            TrackMatcher.core(track.title),
            track.artists.joinToString("|") { it.trim().lowercase() },
            track.album.orEmpty().trim().lowercase(),
            track.durationMs?.toString().orEmpty(),
            track.isrc.orEmpty().trim().uppercase(),
        ).joinToString("|")
        val now = System.currentTimeMillis()
        val missedAt = misses[key]
        if (missedAt != null && now - missedAt < MissMemoryMs) {
            report(DiagnosticStep("Find the song", false, "Not on Apple Music"))
            return ResolveResult.NotFound("Not on Apple Music")
        }
        if (missedAt != null) misses.remove(key)
        report(DiagnosticStep("Find the song", null, "Searching Apple Music ($region)…"))
        val ranked = matches[key]?.let { listOf(TrackMatcher.Scored(it, TrackMatcher.score(track, it))) }
            ?: runCatching { match(track, region) }.getOrElse {
                report(DiagnosticStep("Find the song", false, "Apple Music search could not be completed"))
                return ResolveResult.Unavailable("Apple Music search could not be completed")
            }
        if (ranked.isEmpty()) {
            misses[key] = now
            report(DiagnosticStep("Find the song", false, "No matching recording of “${track.title}” in $region"))
            return ResolveResult.NotFound("No matching recording on Apple Music")
        }
        val best = ranked.first()
        report(DiagnosticStep("Find the song", true, "${best.track.title} · ${best.track.artist}" +
            if (ranked.size > 1) " (${ranked.size} copies)" else ""))

        // Apple's web-playback stream, the one its web player uses in Chrome. (The enhanced HLS
        // streams list Widevine keys too and even license, but their audio is labelled with an
        // all-zero key id that only FairPlay ignores, so Widevine can't decrypt a sample of it.)
        // The same recording's copies are tried in turn, best match first.
        report(DiagnosticStep("Stream", null, "Opening the stream…"))
        val nearEqual = ranked.filter { it.score >= best.score - 0.06f }.take(4)
        var lastProblem = "No stream for this song in $region"
        for (candidate in nearEqual) {
            when (val result = webPlaybackStream(candidate.track, quality, token, track)) {
                is StreamAttempt.Ok -> {
                    matches[key] = candidate.track
                    report(DiagnosticStep("Stream", true, result.detail))
                    return ResolveResult.Found(result.stream)
                }
                is StreamAttempt.Problem -> lastProblem = result.reason
            }
        }
        report(DiagnosticStep("Stream", false, lastProblem))
        return ResolveResult.Unavailable(lastProblem)
    }

    private sealed interface StreamAttempt {
        class Ok(val stream: SourceStream, val detail: String) : StreamAttempt
        class Problem(val reason: String) : StreamAttempt
    }

    /**
     * Apple's web-playback stream: AAC 256 (or HE-AAC 64) for every song, behind one Widevine
     * key whose real id the playlist names.
     */
    private fun webPlaybackStream(song: CatalogTrack, quality: String, token: String, track: TrackQuery): StreamAttempt {
        val body = buildJsonObject {
            put("salableAdamId", song.id)
            put("language", "en-US")
        }.toString().toByteArray()
        val response = runCatching {
            host.http(
                HttpRequest(
                    WebPlaybackUrl,
                method = "POST",
                headers = webHeaders + mapOf("Authorization" to "Bearer ${developerToken()}", "Media-User-Token" to token),
                body = body,
                    contentType = "application/json",
                )
            )
        }.getOrElse {
            return StreamAttempt.Problem("Apple web playback could not be reached")
        }
        if (!response.ok) return StreamAttempt.Problem("Web playback answered ${response.code}")
        val answer = parse(response)
        val entry = answer.array("songList")?.firstOrNull()?.jsonObject
            ?: return StreamAttempt.Problem(answer.string("customerMessage") ?: "Web playback has no stream for this song")
        val assets = entry.array("assets").orEmpty().take(MaxAssets).map { it.jsonObject }
        val wantedFlavor = if (quality == OptionHe64) "ctrp64" else "ctrp256"
        val asset = assets.firstOrNull { it.string("flavor")?.endsWith(wantedFlavor) == true }
            ?: assets.firstOrNull { it.string("flavor")?.contains("ctrp") == true }
            ?: return StreamAttempt.Problem("Web playback offers only ${assets.mapNotNull { it.string("flavor") }.joinToString()}")
        val url = asset.string("URL") ?: return StreamAttempt.Problem("Web playback stream has no address")
        val streamUri = runCatching { URI(url) }.getOrNull()
        if (streamUri?.scheme != "https" || streamUri.host.isNullOrBlank() || streamUri.rawUserInfo != null) {
            return StreamAttempt.Problem("Web playback returned an invalid stream address")
        }
        val media = runCatching { host.http(HttpRequest(url, headers = webHeaders)) }.getOrElse {
            return StreamAttempt.Problem("Web playback playlist could not be opened")
        }
        if (!media.ok) return StreamAttempt.Problem("Web playback playlist answered ${media.code}")
        if (media.body.size > MaxPlaylistBytes) return StreamAttempt.Problem("Web playback playlist is too large")
        val (keyUri, keyId) = AppleHls.legacyKey(media.text)
            ?: return StreamAttempt.Problem("Web playback stream has no Widevine key")
        val pssh = AppleHls.psshFor(keyId)
        val playlist = AppleHls.rewriteLegacy(media.text, url, keyUri, pssh)
        val key = AppleHls.WidevineKey(keyUri, pssh, keyId)
        val songId = song.id
        val flavor = asset.string("flavor").orEmpty()
        val label = when {
            flavor.endsWith("ctrp256") -> "AAC 256"
            flavor.endsWith("ctrp64") -> "HE-AAC 64"
            else -> "AAC"
        }
        return StreamAttempt.Ok(
            stream = SourceStream(
                url = "data:application/vnd.apple.mpegurl;base64," + Base64.getEncoder().encodeToString(playlist.toByteArray()),
                format = StreamFormat.Hls,
                drm = StreamDrm.Widevine(LicenseServer { acquireLicense(it, listOf(key), songId, token) }, listOf(pssh)),
                sourceLabel = "Apple Music",
                qualityLabel = label,
                matched = matched(song, track),
                // "32:ctrp64" is HE-AAC, which its container reads as plain AAC
                codec = if (flavor.endsWith("ctrp64")) "HE-AAC" else "AAC",
            ),
            detail = "$label · ${AppleHls.segmentCount(playlist)} segments",
        )
    }

    private fun matched(song: CatalogTrack, track: TrackQuery) = MatchedTrack(
        id = song.id,
        title = song.title,
        artist = song.artist,
        album = song.album,
        durationMs = song.durationMs,
        confidence = TrackMatcher.score(track, song),
    )

    private fun match(track: TrackQuery, region: String): List<TrackMatcher.Scored> {
        val isrc = track.isrc
        if (isrc != null) {
            val byIsrc = api("/v1/catalog/$region/songs?filter[isrc]=${enc(isrc)}")
            if (byIsrc.ok) {
                val songs = songsIn(parse(byIsrc).array("data"))
                if (songs.isNotEmpty()) return songs.map { TrackMatcher.Scored(it, 1f) }
            }
        }
        val term = "${TrackMatcher.core(track.title)} ${track.artists.firstOrNull().orEmpty()}".trim()
        val search = api("/v1/catalog/$region/search?term=${enc(term)}&types=songs&limit=15")
        if (!search.ok) throw IOException("Apple Music search answered ${search.code}")
        val songs = songsIn(parse(search).jsonObject["results"]?.jsonObject?.get("songs")?.jsonObject?.get("data") as? JsonArray)
        return TrackMatcher.ranked(track, songs)
    }

    private fun songsIn(data: JsonArray?): List<CatalogTrack> =
        data.orEmpty().asSequence().take(MaxCatalogSongs).mapNotNull { element ->
            val obj = element.jsonObject
            val a = obj["attributes"]?.jsonObject ?: return@mapNotNull null
            CatalogTrack(
                id = obj.string("id") ?: return@mapNotNull null,
                title = a.string("name") ?: return@mapNotNull null,
                artist = a.string("artistName").orEmpty(),
                album = a.string("albumName"),
                durationMs = (a["durationInMillis"] as? JsonPrimitive)?.longOrNull,
                isrc = a.string("isrc"),
            )
        }.toList()

    /** trades the CDM's challenge for a license, for whichever of the song's keys it's asking about */
    private fun acquireLicense(challenge: ByteArray, keys: List<AppleHls.WidevineKey>, songId: String, token: String): ByteArray {
        if (challenge.isEmpty() || challenge.size > MaxLicenseBytes) throw IOException("Apple's license challenge is too large")
        if (keys.isEmpty()) throw IOException("Apple's stream did not provide a DRM key")
        val key = keys.firstOrNull { challenge.indexOf(it.keyId) >= 0 } ?: keys.last()
        val body = buildJsonObject {
            put("challenge", Base64.getEncoder().encodeToString(challenge))
            put("key-system", "com.widevine.alpha")
            put("uri", key.uri)
            put("adamId", songId)
            put("isLibrary", false)
            put("user-initiated", true)
        }.toString().toByteArray()
        val response = host.http(
            HttpRequest(
                LicenseUrl,
                method = "POST",
                headers = webHeaders + mapOf(
                    "Authorization" to "Bearer ${developerToken()}",
                    "Media-User-Token" to token,
                ),
                body = body,
                contentType = "application/json",
            )
        )
        if (!response.ok) throw IOException("Apple's license server answered ${response.code}")
        if (response.body.size > MaxLicenseResponseBytes) throw IOException("Apple's license response is too large")
        val answer = parse(response)
        val status = (answer["status"] as? JsonPrimitive)?.intOrNull
        val license = answer.string("license", MaxLicenseBase64Characters)
        if (status != 0 || license == null) {
            val message = answer.string("customerMessage") ?: "status $status"
            if (status == -1002) host.storage.set("expired", message)
            throw IOException("Apple refused the license: $message")
        }
        if (license.length > MaxLicenseBase64Characters) throw IOException("Apple's license response is too large")
        return Base64.getDecoder().decode(license).also {
            if (it.isEmpty() || it.size > MaxLicenseResponseBytes) throw IOException("Apple's license response is invalid")
        }
    }

    // ---- HTTP ----------------------------------------------------------------------------------

    private fun api(path: String): HttpResponse = host.http(
        HttpRequest(
            "https://amp-api.music.apple.com$path",
            headers = webHeaders + buildMap {
                put("Authorization", "Bearer ${developerToken()}")
                userToken?.let { put("Media-User-Token", it) }
            },
        )
    )

    /** the web player's developer token: the one seen at sign-in while it lasts, then the page's current one */
    private fun developerToken(): String {
        capturedDeveloperToken?.takeIf { jwtExpiryMs(it) > System.currentTimeMillis() + 60_000 }?.let { return it }
        refreshDeveloperToken()
        return capturedDeveloperToken ?: ""
    }

    /** reads the token the web player ships in its main script */
    private fun refreshDeveloperToken(): Boolean {
        val page = runCatching { host.http(HttpRequest("https://music.apple.com/us/browse", headers = webHeaders)) }.getOrNull()
            ?.takeIf { it.ok && it.body.size <= MaxPageBytes } ?: return false
        if (page.text.length > MaxPageChars) return false
        val scripts = AssetScriptPattern.findAll(page.text).map { it.value }.distinct().take(MaxScripts).toList()
        for (path in scripts) {
            val script = runCatching { host.http(HttpRequest("https://music.apple.com$path", headers = webHeaders)) }.getOrNull()
                ?.takeIf { it.ok && it.body.size <= MaxScriptBytes && it.text.length <= MaxScriptChars } ?: continue
            val token = DeveloperTokenPattern.findAll(script.text).take(MaxDeveloperTokenCandidates)
                .map { it.value }
                .filter { it.length <= MaxTokenLength && jwtExpiryMs(it) > System.currentTimeMillis() }
                .sortedByDescending { jwtPayload(it)?.contains("AMPWebPlay") == true }
                .firstOrNull()
            if (token != null) {
                capturedDeveloperToken = token
                return true
            }
        }
        return false
    }

    private fun parse(response: HttpResponse): JsonObject {
        if (response.body.size > MaxJsonBytes) return JsonObject(emptyMap())
        return runCatching { json.parseToJsonElement(response.text).jsonObject }
            .getOrElse { JsonObject(emptyMap()) }
    }

    private fun JsonObject.string(
        name: String,
        maxLength: Int = MaxTextFieldLength,
    ): String? = (this[name] as? JsonPrimitive)?.contentOrNull?.takeIf { it.length <= maxLength }
    private fun JsonObject.array(name: String): JsonArray? = this[name] as? JsonArray
    /** the object, or an empty one: Apple leaves fields out freely */
    private val JsonElement.jsonObject: JsonObject get() = this as? JsonObject ?: JsonObject(emptyMap())

    private fun enc(text: String) = URLEncoder.encode(text.take(MaxTextFieldLength), "UTF-8").replace("+", "%20")

    private fun isAllowedTokenOrigin(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
            host in AllowedTokenHosts &&
            uri.rawUserInfo == null
    }

    private fun String.removePrefixIgnoreCase(prefix: String): String =
        if (startsWith(prefix, ignoreCase = true)) substring(prefix.length) else this

    companion object {
        const val Id = "applemusic"
        const val ChoiceQuality = "quality"
        const val ChoiceRegion = "region"
        const val RegionAuto = "auto"
        const val OptionAac256 = "aac256"
        const val OptionHe64 = "he64"

        private const val LicenseUrl = "https://play.itunes.apple.com/WebObjects/MZPlay.woa/wa/acquireWebPlaybackLicense"
        private const val WebPlaybackUrl = "https://play.itunes.apple.com/WebObjects/MZPlay.woa/wa/webPlayback"

        private val Regions = listOf(
            "us" to "United States", "gb" to "United Kingdom", "jp" to "Japan", "kr" to "South Korea",
            "id" to "Indonesia", "sg" to "Singapore", "my" to "Malaysia", "ph" to "Philippines", "th" to "Thailand",
            "in" to "India", "au" to "Australia", "ca" to "Canada", "de" to "Germany", "fr" to "France",
            "br" to "Brazil", "mx" to "Mexico",
        )
        private const val MissMemoryMs = 30L * 60 * 1000
        private const val MaxMatchEntries = 512
        private const val MaxMissEntries = 1_024
        private const val MaxCatalogSongs = 64
        private const val MaxAssets = 32
        private const val MaxScripts = 8
        private const val MaxDeveloperTokenCandidates = 16
        private const val MinUserTokenLength = 20
        private const val MaxTokenLength = 16_384
        private const val MaxTextFieldLength = 16_384
        private const val MaxPageChars = 1_048_576
        private const val MaxPageBytes = 1_048_576
        private const val MaxScriptChars = 2_097_152
        private const val MaxScriptBytes = 2_097_152
        private const val MaxJsonBytes = 1_048_576
        private const val MaxPlaylistBytes = 1_048_576
        private const val MaxLicenseBytes = 512 * 1_024
        private const val MaxLicenseResponseBytes = 512 * 1_024
        private const val MaxLicenseBase64Characters = ((MaxLicenseResponseBytes + 2) / 3) * 4 + 4
        private val StorefrontPattern = Regex("^[a-z]{2}$")
        private val AllowedTokenHosts = setOf(
            "music.apple.com",
            "amp-api.music.apple.com",
            "idmsa.apple.com",
            "authorize.music.apple.com",
            "www.apple.com",
        )
        private val AssetScriptPattern = Regex("""/assets/index(?:-legacy)?[~-][a-zA-Z0-9_-]+\.js""")
        private val DeveloperTokenPattern = Regex("""eyJ[a-zA-Z0-9_-]+\.eyJ[a-zA-Z0-9_-]+\.[a-zA-Z0-9_-]+""")
        private val JwtExpiryPattern = Regex(""""exp"\s*:\s*(\d+)""")

        /** Apple turns non-browser clients away; the web player's own headers */
        private val webHeaders = mapOf(
            "Origin" to "https://music.apple.com",
            "Referer" to "https://music.apple.com/",
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36",
        )

        internal fun jwtPayload(token: String): String? {
        if (token.length > MaxTokenLength) return null
        val parts = token.split(".")
        if (parts.size != 3) return null
        val payload = parts[1]
        return runCatching {
            String(Base64.getUrlDecoder().decode(payload), Charsets.UTF_8)
        }.getOrNull()
    }

        internal fun jwtExpiryMs(token: String): Long =
            jwtPayload(token)?.let { JwtExpiryPattern.find(it)?.groupValues?.get(1)?.toLongOrNull() }?.times(1000) ?: 0L
    }
}
