// the module api as json both ways, for the bridge; anything missing reads as its default, so an older or newer side still gets along

package com.sovia.music.module.bridge

import com.sovia.music.module.api.AccountState
import com.sovia.music.module.api.DiagnosticStep
import com.sovia.music.module.api.FieldKind
import com.sovia.music.module.api.HttpRequest
import com.sovia.music.module.api.ItemListModule
import com.sovia.music.module.api.ItemProblem
import com.sovia.music.module.api.ItemsAdded
import com.sovia.music.module.api.LicenseServer
import com.sovia.music.module.api.MatchedTrack
import com.sovia.music.module.api.SoviaModule
import com.sovia.music.module.api.ModuleArt
import com.sovia.music.module.api.ModuleChoice
import com.sovia.music.module.api.ModuleField
import com.sovia.music.module.api.ModuleFeature
import com.sovia.music.module.api.ModuleInfo
import com.sovia.music.module.api.ModuleItem
import com.sovia.music.module.api.ModuleServer
import com.sovia.music.module.api.ResolveResult
import com.sovia.music.module.api.ServerListModule
import com.sovia.music.module.api.ServerProblem
import com.sovia.music.module.api.SignInSpec
import com.sovia.music.module.api.SourceStream
import com.sovia.music.module.api.StreamDrm
import com.sovia.music.module.api.StreamFormat
import com.sovia.music.module.api.StreamOption
import com.sovia.music.module.api.TrackMetadata
import com.sovia.music.module.api.TrackQuery
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64

internal object Wire {

    /** what a module says about itself once it's made */
    class About(
        val info: ModuleInfo,
        val adds: Set<ModuleFeature>,
        val signIn: SignInSpec?,
        val servers: Boolean,
        val items: Boolean,
        val itemsLabel: String,
        val itemsAbout: String,
        val icon: String? = null,
        val banner: String? = null,
    )

    val Empty = JsonObject(emptyMap())

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(text: String): JsonElement {
        if (text.length > MaxJsonCharacters) return JsonNull
        return runCatching { json.parseToJsonElement(text) }.getOrDefault(JsonNull)
    }

    fun objectOf(text: String): JsonObject = parse(text) as? JsonObject ?: Empty

    // ---- the module itself ----

    fun aboutToJson(module: SoviaModule): JsonObject = buildJsonObject {
        put("info", infoToJson(module.info))
        put("adds", strings(module.adds.map { it.name }))
        module.signIn?.let { put("signIn", signInToJson(it)) }
        put("servers", module is ServerListModule)
        if (module is ItemListModule) {
            put("items", true)
            put("itemsLabel", module.itemsLabel)
            put("itemsAbout", module.itemsAbout)
        }
        if (module is ModuleArt) {
            put("icon", module.icon)
            put("banner", module.banner)
        }
    }

    fun aboutFrom(o: JsonObject) = About(
        info = infoFrom(o.obj("info")),
        adds = o.strings("adds").mapNotNull { enumOrNull<ModuleFeature>(it) }.toSet(),
        signIn = (o["signIn"] as? JsonObject)?.let(::signInFrom),
        servers = o.bool("servers"),
        items = o.bool("items"),
        itemsLabel = o.text("itemsLabel").orEmpty(),
        itemsAbout = o.text("itemsAbout").orEmpty(),
        icon = o.text("icon"),
        banner = o.text("banner"),
    )

    private fun infoToJson(info: ModuleInfo) = buildJsonObject {
        put("id", info.id)
        put("name", info.name)
        put("version", info.version)
        put("description", info.description)
        put("apiVersion", info.apiVersion)
        put("sourceUrl", info.sourceUrl)
        put("author", info.author)
    }

    // a module too old to say its api version reads as version 0, and SOVIA rejects that API version
    private fun infoFrom(o: JsonObject) = ModuleInfo(
        id = o.text("id").orEmpty(),
        name = o.text("name").orEmpty(),
        version = o.text("version").orEmpty(),
        description = o.text("description").orEmpty(),
        apiVersion = o.long("apiVersion")?.toInt() ?: 0,
        sourceUrl = o.text("sourceUrl"),
        author = o.text("author"),
    )

    private fun signInToJson(spec: SignInSpec) = buildJsonObject {
        put("startUrl", spec.startUrl)
        put("origins", strings(spec.origins))
        put("sessionOrigins", strings(spec.sessionOrigins))
        put("desktopSite", spec.desktopSite)
        put("title", spec.title)
        put("subtitle", spec.subtitle)
    }

    private fun signInFrom(o: JsonObject) = SignInSpec(
        startUrl = o.text("startUrl").orEmpty(),
        origins = o.strings("origins"),
        sessionOrigins = o.strings("sessionOrigins").toSet(),
        desktopSite = o.bool("desktopSite"),
        title = o.text("title").orEmpty(),
        subtitle = o.text("subtitle").orEmpty(),
    )

    fun accountToJson(state: AccountState) = buildJsonObject {
        when (state) {
            AccountState.SignedOut -> put("state", "signedOut")
            is AccountState.SignedIn -> {
                put("state", "signedIn")
                put("text", state.label)
            }
            is AccountState.Expired -> {
                put("state", "expired")
                put("text", state.reason)
            }
        }
    }

    fun accountFrom(element: JsonElement): AccountState {
        val o = element as? JsonObject ?: return AccountState.SignedOut
        val text = o.text("text").orEmpty()
        return when (o.text("state")) {
            "signedIn" -> AccountState.SignedIn(text)
            "expired" -> AccountState.Expired(text)
            else -> AccountState.SignedOut
        }
    }

    fun choicesToJson(choices: List<ModuleChoice>) = JsonArray(
        choices.map { choice ->
            buildJsonObject {
                put("id", choice.id)
                put("label", choice.label)
                put("options", JsonArray(choice.options.map { option ->
                    buildJsonObject {
                        put("id", option.id)
                        put("label", option.label)
                        put("description", option.description)
                    }
                }))
            }
        },
    )

    fun choicesFrom(element: JsonElement): List<ModuleChoice> = element.objects().map { o ->
        ModuleChoice(
            id = o.text("id").orEmpty(),
            label = o.text("label").orEmpty(),
            options = o["options"].objects().map { StreamOption(it.text("id").orEmpty(), it.text("label").orEmpty(), it.text("description").orEmpty()) },
        )
    }

    fun fieldsToJson(fields: List<ModuleField>) = JsonArray(
        fields.map { field ->
            buildJsonObject {
                put("id", field.id)
                put("label", field.label)
                put("kind", field.kind.name)
                put("default", field.default)
                put("hint", field.hint)
                put("description", field.description)
                put("options", JsonArray(field.options.map { option ->
                    buildJsonObject {
                        put("id", option.id)
                        put("label", option.label)
                        put("description", option.description)
                    }
                }))
            }
        },
    )

    // a kind SOVIA doesn't know yet reads as a line to type in, the one every value fits
    fun fieldsFrom(element: JsonElement): List<ModuleField> = element.objects().mapNotNull { o ->
        val id = o.text("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        ModuleField(
            id = id,
            label = o.text("label").orEmpty().ifBlank { id },
            kind = enumOrNull<FieldKind>(o.text("kind").orEmpty()) ?: FieldKind.Text,
            options = o["options"].objects().map { StreamOption(it.text("id").orEmpty(), it.text("label").orEmpty(), it.text("description").orEmpty()) },
            default = o.text("default").orEmpty(),
            hint = o.text("hint").orEmpty(),
            description = o.text("description").orEmpty(),
        )
    }

    fun metadataToJson(metadata: TrackMetadata?): JsonElement = if (metadata == null) JsonNull else buildJsonObject {
        put("album", metadata.album)
        put("releaseDate", metadata.releaseDate)
        put("genres", strings(metadata.genres))
        put("writers", strings(metadata.writers))
        put("producers", strings(metadata.producers))
        put("label", metadata.label)
        put("about", metadata.about)
        put("coverUrl", metadata.coverUrl)
        put("isrc", metadata.isrc)
    }

    fun metadataFrom(element: JsonElement): TrackMetadata? {
        val o = element as? JsonObject ?: return null
        return TrackMetadata(
            album = o.text("album"),
            releaseDate = o.text("releaseDate"),
            genres = o.strings("genres"),
            writers = o.strings("writers"),
            producers = o.strings("producers"),
            label = o.text("label"),
            about = o.text("about"),
            coverUrl = o.text("coverUrl"),
            isrc = o.text("isrc"),
        )
    }

    // ---- songs ----

    fun trackToJson(track: TrackQuery) = buildJsonObject {
        put("title", track.title)
        put("artists", strings(track.artists))
        put("album", track.album)
        put("durationMs", track.durationMs)
        put("isrc", track.isrc)
        put("videoId", track.videoId)
    }

    fun trackFrom(o: JsonObject) = TrackQuery(
        title = o.text("title").orEmpty(),
        artists = o.strings("artists"),
        album = o.text("album"),
        durationMs = o.long("durationMs"),
        isrc = o.text("isrc"),
        videoId = o.text("videoId"),
    )

    /** a stream's license server can't cross as json, so it goes as an id the module hands out and SOVIA requests again with */
    fun resultToJson(result: ResolveResult, licenseId: (LicenseServer) -> String) = buildJsonObject {
        when (result) {
            is ResolveResult.Found -> put("found", streamToJson(result.stream, licenseId))
            is ResolveResult.NotFound -> put("notFound", result.reason)
            is ResolveResult.Unavailable -> put("unavailable", result.reason)
        }
    }

    fun resultFrom(element: JsonElement, license: (String) -> LicenseServer): ResolveResult {
        val o = element as? JsonObject ?: return ResolveResult.Unavailable(NoAnswer)
        (o["found"] as? JsonObject)?.let { return ResolveResult.Found(streamFrom(it, license)) }
        o.text("notFound")?.let { return ResolveResult.NotFound(it) }
        return ResolveResult.Unavailable(o.text("unavailable") ?: NoAnswer)
    }

    private fun streamToJson(stream: SourceStream, licenseId: (LicenseServer) -> String) = buildJsonObject {
        put("url", stream.url)
        put("format", stream.format.name)
        put("headers", mapToJson(stream.headers))
        (stream.drm as? StreamDrm.Widevine)?.let { drm ->
            require(drm.initData.size <= MaxInitDataItems) { "The module supplied too many DRM initialization blocks" }
            require(drm.initData.all { it.size <= MaxInitDataBytes }) { "The module supplied oversized DRM initialization data" }
            put("widevine", buildJsonObject {
                put("license", licenseId(drm.license))
                put("initData", JsonArray(drm.initData.map { JsonPrimitive(Base64.encode(it)) }))
            })
        }
        put("sourceLabel", stream.sourceLabel)
        put("qualityLabel", stream.qualityLabel)
        put("matched", buildJsonObject {
            put("id", stream.matched.id)
            put("title", stream.matched.title)
            put("artist", stream.matched.artist)
            put("album", stream.matched.album)
            put("durationMs", stream.matched.durationMs)
            put("confidence", stream.matched.confidence)
        })
        put("codec", stream.codec)
        put("sampleRateHz", stream.sampleRateHz)
    }

    private fun streamFrom(o: JsonObject, license: (String) -> LicenseServer): SourceStream {
        val matched = o.obj("matched")
        val widevine = o["widevine"] as? JsonObject
        return SourceStream(
            url = o.text("url").orEmpty(),
            format = o.text("format")?.let { enumOrNull<StreamFormat>(it) } ?: StreamFormat.Progressive,
            headers = mapFrom(o["headers"]),
            drm = widevine?.let { drmObject ->
                val encodedInitData = drmObject.strings("initData", MaxInitDataBase64Characters).take(MaxInitDataItems)
                StreamDrm.Widevine(
                    license(drmObject.text("license").orEmpty()),
                    encodedInitData.map(::decodeInitData),
                )
            },
            sourceLabel = o.text("sourceLabel").orEmpty(),
            qualityLabel = o.text("qualityLabel").orEmpty(),
            matched = MatchedTrack(
                id = matched.text("id").orEmpty(),
                title = matched.text("title").orEmpty(),
                artist = matched.text("artist").orEmpty(),
                album = matched.text("album"),
                durationMs = matched.long("durationMs"),
                confidence = matched.text("confidence")?.toFloatOrNull() ?: 0f,
            ),
            codec = o.text("codec"),
            sampleRateHz = o.long("sampleRateHz")?.toInt(),
        )
    }

    fun stepToJson(step: DiagnosticStep) = buildJsonObject {
        put("name", step.name)
        put("ok", step.ok)
        put("detail", step.detail)
    }

    fun stepFrom(o: JsonObject) = DiagnosticStep(o.text("name").orEmpty(), (o["ok"] as? JsonPrimitive)?.booleanOrNull, o.text("detail").orEmpty())

    // ---- servers and items ----

    fun serversToJson(servers: List<ModuleServer>) = JsonArray(
        servers.map {
            buildJsonObject {
                put("url", it.url)
                put("name", it.name)
                put("builtIn", it.builtIn)
            }
        },
    )

    fun serversFrom(element: JsonElement) = element.objects().map { ModuleServer(it.text("url").orEmpty(), it.text("name").orEmpty(), it.bool("builtIn")) }

    // a problem a newer module knows and SOVIA doesn't still reads as one
    fun serverProblemFrom(element: JsonElement): ServerProblem? =
        (element as? JsonPrimitive)?.contentOrNull?.let { enumOrNull<ServerProblem>(it) ?: ServerProblem.NotAServer }

    fun itemsToJson(items: List<ModuleItem>) = JsonArray(
        items.map {
            buildJsonObject {
                put("id", it.id)
                put("name", it.name)
                put("detail", it.detail)
                put("icon", it.icon)
                it.working?.let { working -> put("working", working) }
            }
        },
    )

    fun itemsFrom(element: JsonElement) = element.objects().map {
        ModuleItem(
            it.text("id").orEmpty(),
            it.text("name").orEmpty(),
            it.text("detail").orEmpty(),
            icon = it.text("icon"),
            working = (it["working"] as? JsonPrimitive)?.booleanOrNull,
        )
    }

    fun addedToJson(added: ItemsAdded) = buildJsonObject {
        when (added) {
            is ItemsAdded.Added -> put("added", strings(added.names))
            is ItemsAdded.Problem -> put("problem", added.problem.name)
        }
    }

    fun addedFrom(element: JsonElement): ItemsAdded {
        val o = element as? JsonObject ?: return ItemsAdded.Problem(ItemProblem.Broken)
        if (o["added"] is JsonArray) return ItemsAdded.Added(o.strings("added"))
        return ItemsAdded.Problem(o.text("problem")?.let { enumOrNull<ItemProblem>(it) } ?: ItemProblem.Broken)
    }

    // ---- what the module reaches through SOVIA ----

    fun requestToJson(request: HttpRequest) = buildJsonObject {
        put("url", request.url)
        put("method", request.method)
        put("headers", mapToJson(request.headers))
        put("contentType", request.contentType)
    }

    fun requestFrom(o: JsonObject, body: ByteArray?) = HttpRequest(
        url = o.text("url").orEmpty(),
        method = o.text("method") ?: "GET",
        headers = mapFrom(o["headers"]),
        body = body,
        contentType = o.text("contentType"),
    )

    fun mapToJson(map: Map<String, String>) = JsonObject(
        map.entries.asSequence()
            .take(MaxMapEntries)
            .filter { (key, value) -> key.length <= MaxMapKeyLength && value.length <= MaxMapValueLength }
            .associate { (key, value) -> key to JsonPrimitive(value) },
    )

    fun mapFrom(element: JsonElement?): Map<String, String> =
        (element as? JsonObject)
            ?.entries
            ?.asSequence()
            ?.take(MaxMapEntries)
            ?.mapNotNull { (key, value) ->
                val text = (value as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                if (key.length > MaxMapKeyLength || text.length > MaxMapValueLength) null else key to text
            }
            ?.toMap()
            .orEmpty()

    fun JsonObject.text(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.length <= MaxTextLength }

    fun JsonObject.obj(key: String): JsonObject = this[key] as? JsonObject ?: Empty

    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.bool(key: String): Boolean = (this[key] as? JsonPrimitive)?.booleanOrNull == true

    private fun JsonObject.strings(
        key: String,
        maxLength: Int = MaxTextLength,
    ): List<String> =
        (this[key] as? JsonArray)
            ?.asSequence()
            ?.take(MaxCollectionEntries)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { value -> value.length <= maxLength } }
            ?.toList()
            .orEmpty()

    private fun JsonElement?.objects(): List<JsonObject> =
        (this as? JsonArray)?.asSequence()
            ?.take(MaxCollectionEntries)
            ?.filterIsInstance<JsonObject>()
            ?.toList()
            .orEmpty()

    private fun strings(values: Iterable<String>) =
        JsonArray(values.asSequence().take(MaxCollectionEntries).map { it.take(MaxTextLength) }.map(::JsonPrimitive).toList())

    private fun decodeInitData(encoded: String): ByteArray {
        require(encoded.length <= MaxInitDataBase64Characters) { "The module sent oversized DRM initialization data" }
        return Base64.decode(encoded).also {
            require(it.size <= MaxInitDataBytes) { "The module sent oversized DRM initialization data" }
        }
    }

    private inline fun <reified T : Enum<T>> enumOrNull(name: String): T? =
        enumValues<T>().firstOrNull { it.name == name }

    private const val MaxJsonCharacters = 1_048_576
    private const val MaxTextLength = 16_384
    private const val MaxCollectionEntries = 512
    private const val MaxMapEntries = 128
    private const val MaxMapKeyLength = 256
    private const val MaxMapValueLength = 8_192
    private const val MaxInitDataItems = 4
    private const val MaxInitDataBytes = 128 * 1_024
    private const val MaxInitDataBase64Characters = ((MaxInitDataBytes + 2) / 3) * 4 + 4
    private const val NoAnswer = "The module gave no answer"
}
