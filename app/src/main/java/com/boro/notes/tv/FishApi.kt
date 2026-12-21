package com.boro.notes.tv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Fish Network: the owner's Raspberry Pi cable TV, reached over home Wi-Fi.
 * Only plain http to this one address is allowed (res/xml/network_security_config.xml).
 */
const val FISH_BASE = "http://Fish-Network.local:8080"

/** A photo in the TV's photo-frame channel (404). */
data class TvPhoto(val id: String, val caption: String = "", val album: String = "")

/** An album of photos; switched-off albums are skipped by the slideshow. */
data class TvAlbum(val name: String, val on: Boolean = true)

data class TvPhotos(val photos: List<TvPhoto> = emptyList(), val albums: List<TvAlbum> = emptyList())

enum class PhotoSize(val param: String) { THUMB("thumb"), BIG("big"), ORIG("orig") }

/** The remote's buttons. */
enum class RemoteKey {
    POWER, CH_UP, CH_DOWN, VOL_UP, VOL_DOWN, MUTE, GUIDE, INFO, OK, BACK, UP, DOWN, LEFT, RIGHT, LAST,
    D0, D1, D2, D3, D4, D5, D6, D7, D8, D9;

    val digit: Int? get() = if (name.length == 2 && name[0] == 'D') name[1].digitToInt() else null

    companion object { fun digit(n: Int): RemoteKey = valueOf("D$n") }
}

/** Thrown for a part of the app whose Pi endpoint isn't on the endpoint sheet yet. */
class PendingEndpoint(val part: String) : Exception("Waiting on the Pi for $part")

/** Everything the app asks the TV. Fake in tests. */
interface FishApi {
    suspend fun ping(): Boolean
    suspend fun photos(): TvPhotos
    fun imageUrl(id: String, size: PhotoSize): String
    suspend fun addPhoto(jpeg: ByteArray, caption: String, album: String): TvPhoto?
    suspend fun editPhoto(id: String, caption: String, album: String)
    suspend fun deletePhoto(id: String)
    suspend fun setAlbum(name: String, on: Boolean)
    suspend fun showNow(id: String)
    suspend fun press(key: RemoteKey)
    /** Which parts are still waiting on endpoints, so the UI can say so instead of failing. */
    val pending: Set<String>
}

const val PART_REMOTE = "the remote"
const val PART_PHOTO_EDITS = "photo changes"
const val PART_PROGRAMS = "programs"

/**
 * The real connection. Endpoints come only from the TV project's endpoint sheet; anything not on
 * it yet throws [PendingEndpoint] rather than guessing.
 */
class HttpFishApi(private val base: String = FISH_BASE) : FishApi {
    override val pending: Set<String> = setOf(PART_REMOTE, PART_PHOTO_EDITS, PART_PROGRAMS)

    override suspend fun ping(): Boolean = runCatching { request("GET", "/photos", timeoutMs = 2500); true }.getOrDefault(false)

    override suspend fun photos(): TvPhotos = parsePhotos(request("GET", "/photos"))

    override fun imageUrl(id: String, size: PhotoSize) =
        "$base/photos/img?id=${URLEncoder.encode(id, "UTF-8")}&s=${size.param}"

    override suspend fun addPhoto(jpeg: ByteArray, caption: String, album: String): TvPhoto? = throw PendingEndpoint(PART_PHOTO_EDITS)
    override suspend fun editPhoto(id: String, caption: String, album: String) = throw PendingEndpoint(PART_PHOTO_EDITS)
    override suspend fun deletePhoto(id: String) = throw PendingEndpoint(PART_PHOTO_EDITS)
    override suspend fun setAlbum(name: String, on: Boolean) = throw PendingEndpoint(PART_PHOTO_EDITS)
    override suspend fun showNow(id: String) = throw PendingEndpoint(PART_PHOTO_EDITS)
    override suspend fun press(key: RemoteKey) = throw PendingEndpoint(PART_REMOTE)

    internal suspend fun request(method: String, path: String, json: String? = null, timeoutMs: Int = 8000): String =
        withContext(Dispatchers.IO) {
            val conn = (URL(base + path).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = timeoutMs
                readTimeout = timeoutMs * 2
                if (json != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }
            try {
                if (json != null) conn.outputStream.use { it.write(json.toByteArray()) }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.use { it.readBytes().decodeToString() }.orEmpty()
                if (code !in 200..299) throw IOException("The TV said $code ${body.take(120)}")
                body
            } finally {
                conn.disconnect()
            }
        }
}

private val lenient = Json { ignoreUnknownKeys = true; isLenient = true }

/**
 * Reads GET /photos. Accepts a bare list or an object holding `photos` (and optionally `albums`);
 * exact field names are confirmed against the endpoint sheet.
 */
fun parsePhotos(body: String): TvPhotos {
    val root = runCatching { lenient.parseToJsonElement(body) }.getOrNull() ?: return TvPhotos()
    val list: JsonArray = when (root) {
        is JsonArray -> root
        is JsonObject -> root["photos"] as? JsonArray ?: JsonArray(emptyList())
        else -> JsonArray(emptyList())
    }
    val photos = list.mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull (el as? JsonPrimitive)?.contentOrNull?.let { TvPhoto(it) }
        val id = o.str("id") ?: o.str("name") ?: o.str("file") ?: return@mapNotNull null
        TvPhoto(id, o.str("caption") ?: "", o.str("album") ?: "")
    }
    val albumsEl = (root as? JsonObject)?.get("albums")
    val albums: List<TvAlbum> = when (albumsEl) {
        is JsonArray -> albumsEl.mapNotNull { a ->
            when (a) {
                is JsonPrimitive -> a.contentOrNull?.let { TvAlbum(it) }
                is JsonObject -> a.str("name")?.let { TvAlbum(it, (a["on"] as? JsonPrimitive)?.booleanOrNull ?: (a["enabled"] as? JsonPrimitive)?.booleanOrNull ?: true) }
                else -> null
            }
        }
        is JsonObject -> albumsEl.map { (k, v) -> TvAlbum(k, (v as? JsonPrimitive)?.booleanOrNull ?: true) }
        else -> emptyList()
    }
    // Albums named only on photos still show up, switched on.
    val named = albums.map { it.name }.toSet()
    val extra = photos.map { it.album }.filter { it.isNotEmpty() && it !in named }.distinct().map { TvAlbum(it) }
    return TvPhotos(photos, albums + extra)
}

private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

