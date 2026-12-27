package com.sovia.music.module.bridge

import com.sovia.music.module.api.HttpRequest
import com.sovia.music.module.api.HttpResponse
import com.sovia.music.module.api.ItemListModule
import com.sovia.music.module.api.LicenseServer
import com.sovia.music.module.api.LookModule
import com.sovia.music.module.api.LyricsModule
import com.sovia.music.module.api.MetadataModule
import com.sovia.music.module.api.ModuleFields
import com.sovia.music.module.api.ModuleHost
import com.sovia.music.module.api.ModuleStorage
import com.sovia.music.module.api.ServerListModule
import com.sovia.music.module.api.SourceModule
import com.sovia.music.module.api.SoviaModule
import com.sovia.music.module.api.SurfaceModule
import com.mochyy.mochymusic.module.bridge.shared.BridgeReply
import com.mochyy.mochymusic.module.bridge.shared.HostBridge
import com.mochyy.mochymusic.module.bridge.shared.ModuleBridge
import com.mochyy.mochymusic.module.bridge.shared.SurfaceBridge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import com.sovia.music.module.bridge.Wire.obj
import com.sovia.music.module.bridge.Wire.text
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.io.encoding.Base64

/** Runtime endpoint embedded in each code-module package. */
class ModuleSide : ModuleBridge, SurfaceBridge {
    private val work = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val calls = ConcurrentHashMap<Long, Job>()
    private val licenses = object : LinkedHashMap<String, LicenseServer>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LicenseServer>): Boolean =
            size > MaxLicenses
    }
    private val licenseIds = AtomicLong()
    private val lifecycleLock = Any()

    @Volatile
    private var module: SoviaModule? = null

    @Volatile
    private var closed = false

    override fun open(entry: String): String = synchronized(lifecycleLock) {
        check(!closed) { "The module bridge is closed" }
        check(module == null) { "The module bridge has already been opened" }

        val instance = Class.forName(entry, true, javaClass.classLoader)
            .getDeclaredConstructor()
            .newInstance() as? SoviaModule
            ?: throw IllegalArgumentException("The entry class does not implement the SOVIA module API")
        if (instance !is SourceModule) {
            closeModule(instance)
            throw IllegalArgumentException("A source module must implement SourceModule")
        }

        try {
            Wire.aboutToJson(instance).toString().also { module = instance }
        } catch (error: Throwable) {
            closeModule(instance)
            throw error
        }
    }

    override fun attach(host: HostBridge) {
        requireModule().attach(HostOverBridge(host))
    }

    override fun ask(method: String, args: String): String {
        val active = requireModule()
        return try {
            answer(active, method, Wire.objectOf(args)).toString()
        } catch (error: Throwable) {
            throw IllegalStateException(error.message ?: error.javaClass.simpleName, error)
        }
    }

    private fun answer(active: SoviaModule, method: String, args: JsonObject): JsonElement =
        when (method) {
            "accountState" -> Wire.accountToJson(active.accountState())
            "onSignInHeader" -> JsonPrimitive(
                active.onSignInHeader(
                    args.text("name").orEmpty(),
                    args.text("value").orEmpty(),
                    args.text("url").orEmpty(),
                ),
            )
            "signOut" -> JsonNull.also { active.signOut() }
            "choices" -> Wire.choicesToJson(active.choices)
            "look" -> Wire.mapToJson((active as? LookModule)?.look.orEmpty())
            "fields" -> Wire.fieldsToJson((active as? ModuleFields)?.fields.orEmpty())
            "onFields" -> JsonNull.also {
                (active as? ModuleFields)?.onFields(Wire.mapFrom(args["values"]))
            }
            "servers" -> Wire.serversToJson((active as? ServerListModule)?.servers.orEmpty())
            "removeServer" -> JsonNull.also {
                (active as? ServerListModule)?.removeServer(args.text("url").orEmpty())
            }
            "items" -> Wire.itemsToJson((active as? ItemListModule)?.items.orEmpty())
            "removeItem" -> JsonNull.also {
                (active as? ItemListModule)?.removeItem(args.text("id").orEmpty())
            }
            "license" -> {
                val server = licenseFor(args.text("id"))
                val challenge = decodeLicensePayload((args["challenge"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                JsonPrimitive(encodeLicensePayload(server.acquire(challenge)))
            }
            else -> throw IllegalArgumentException("Unsupported module request: $method")
        }

    override fun start(id: Long, method: String, args: String, data: ByteArray?, reply: BridgeReply) {
        if (closed) {
            reply.failed("The module bridge is closed")
            return
        }
        val active = runCatching(::requireModule).getOrElse {
            reply.failed(it.message ?: "The module is not open")
            return
        }

        val job = work.launch(start = CoroutineStart.LAZY) {
            try {
                val result = execute(active, method, Wire.objectOf(args), data, reply)
                reply.done(result.toString())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                reply.failed(error.message ?: error.javaClass.simpleName)
            }
        }

        calls.put(id, job)?.cancel()
        job.invokeOnCompletion { calls.remove(id, job) }
        job.start()
    }

    private suspend fun execute(
        active: SoviaModule,
        method: String,
        args: JsonObject,
        data: ByteArray?,
        reply: BridgeReply,
    ): JsonElement = when (method) {
        "verifyAccount" -> Wire.accountToJson(active.verifyAccount())
        "resolve" -> Wire.resultToJson(
            (active as SourceModule).resolve(
                Wire.trackFrom(args.obj("track")),
                Wire.mapFrom(args["picks"]),
            ),
            ::rememberLicense,
        )
        "diagnose" -> {
            val result = (active as SourceModule).diagnose(
                Wire.trackFrom(args.obj("track")),
                Wire.mapFrom(args["picks"]),
            ) { step ->
                reply.step(Wire.stepToJson(step).toString())
            }
            Wire.resultToJson(result, ::rememberLicense)
        }
        "lyrics" -> (active as? LyricsModule)
            ?.lyrics(Wire.trackFrom(args.obj("track")))
            ?.let(::JsonPrimitive) ?: JsonNull
        "metadata" -> Wire.metadataToJson(
            (active as? MetadataModule)?.metadata(Wire.trackFrom(args.obj("track"))),
        )
        "addServer" -> {
            val serverModule = active as? ServerListModule
                ?: throw IllegalStateException("This module does not manage servers")
            JsonPrimitive(serverModule.addServer(args.text("link").orEmpty())?.name)
        }
        "addZip" -> {
            val itemModule = active as? ItemListModule
                ?: throw IllegalStateException("This module does not manage items")
            Wire.addedToJson(itemModule.addZip(args.text("fileName").orEmpty(), data ?: ByteArray(0)))
        }
        "addLink" -> {
            val itemModule = active as? ItemListModule
                ?: throw IllegalStateException("This module does not manage items")
            Wire.addedToJson(itemModule.addLink(args.text("link").orEmpty()))
        }
        else -> throw IllegalArgumentException("Unsupported asynchronous module request: $method")
    }

    override fun cancel(id: Long) {
        calls.remove(id)?.cancel()
    }

    override fun close() {
        val previous = synchronized(lifecycleLock) {
            if (closed) return
            closed = true
            module.also { module = null }
        }
        calls.values.forEach { it.cancel() }
        calls.clear()
        work.cancel()
        synchronized(licenses) { licenses.clear() }
        if (previous != null) closeModule(previous)
    }

    override fun hasSurface(): Boolean = module is SurfaceModule

    override fun surfaceStart(assetPath: String, dataDir: String, extraPaths: Array<String>?): Int =
        (module as? SurfaceModule)?.surfaceStart(assetPath, dataDir, extraPaths?.toList().orEmpty()) ?: -1

    override fun surfaceSize(): IntArray =
        (module as? SurfaceModule)?.surfaceSize() ?: intArrayOf(DefaultSurfaceWidth, DefaultSurfaceHeight)

    override fun surfaceTick(): Boolean = (module as? SurfaceModule)?.surfaceTick() ?: false

    override fun surfaceCopyFrame(pixels: IntArray, lastSeq: Long): Long =
        (module as? SurfaceModule)?.surfaceCopyFrame(pixels, lastSeq) ?: lastSeq

    override fun surfaceSetPaused(paused: Boolean) {
        (module as? SurfaceModule)?.surfaceSetPaused(paused)
    }

    override fun surfaceKey(keyCode: Int, pressed: Boolean) {
        (module as? SurfaceModule)?.surfaceKey(keyCode, pressed)
    }

    override fun surfaceTurn(delta: Int) {
        (module as? SurfaceModule)?.surfaceTurn(delta)
    }

    override fun surfaceLastError(): String =
        (module as? SurfaceModule)?.surfaceLastError().orEmpty()

    private fun requireModule(): SoviaModule =
        checkNotNull(module) { "The module bridge has not been opened" }

    private fun rememberLicense(server: LicenseServer): String {
        val id = licenseIds.incrementAndGet().toString()
        synchronized(licenses) { licenses[id] = server }
        return id
    }

    private fun decodeLicensePayload(encoded: String): ByteArray {
        require(encoded.length <= MaxLicenseBase64Characters) { "The license challenge is too large" }
        return Base64.decode(encoded).also {
            require(it.size <= MaxLicenseBytes) { "The license challenge is too large" }
        }
    }

    private fun encodeLicensePayload(payload: ByteArray): String {
        require(payload.size <= MaxLicenseBytes) { "The license response is too large" }
        return Base64.encode(payload)
    }

    private fun licenseFor(id: String?): LicenseServer {
        if (id.isNullOrBlank()) {
            throw IllegalStateException("The stream did not provide a license reference")
        }
        return synchronized(licenses) { licenses[id] }
            ?: throw IllegalStateException("That stream's license is no longer available; start it again")
    }

    private fun closeModule(instance: SoviaModule) {
        if (instance is AutoCloseable) runCatching { instance.close() }
    }

    /** Host operations are exposed to the module without sharing host-side implementation classes. */
    private class HostOverBridge(private val bridge: HostBridge) : ModuleHost {
        override val storage: ModuleStorage = object : ModuleStorage {
            override fun get(key: String): String? = bridge.get(key)
            override fun set(key: String, value: String?) = bridge.set(key, value)
        }

        override fun http(request: HttpRequest): HttpResponse {
            val response = bridge.http(Wire.requestToJson(request).toString(), request.body)
            return HttpResponse(
                code = response.code,
                body = response.body,
                headers = Wire.mapFrom(Wire.parse(response.headers)),
            )
        }

        override fun log(message: String) = bridge.log(message)

        override val folder: File
            get() = File(bridge.folder())
    }

    private companion object {
        const val MaxLicenses = 32
        const val DefaultSurfaceWidth = 320
        const val DefaultSurfaceHeight = 200
        const val MaxLicenseBytes = 512 * 1_024
        const val MaxLicenseBase64Characters = ((MaxLicenseBytes + 2) / 3) * 4 + 4
    }
}
