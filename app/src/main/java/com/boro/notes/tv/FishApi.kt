package com.boro.notes.tv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Base64

/**
 * Fish Network: the owner's Raspberry Pi cable TV, reached over home Wi-Fi. Calls follow the TV
 * project's endpoint sheet ("Fish Network TV connection spec"); only plain http to this one
 * address is allowed (res/xml/network_security_config.xml).
 */
const val FISH_BASE = "http://Fish-Network.local:8080"

/** Captions are trimmed to this by the Pi; album names to [ALBUM_NAME_MAX]. */
const val CAPTION_MAX = 80
const val ALBUM_NAME_MAX = 40

/** The CRT Prep album: can be switched on/off and shown, never edited, moved or deleted. */
const val PREP_ALBUM = "prep"

/** Where the 4:3 frame sat when a photo was cropped, stored on the Pi so a recrop can start there. */
data class TvCrop(val rot: Int = 0, val z: Float = 1f, val cx: Float = 0.5f, val cy: Float = 0.5f)

/** A photo in the TV's photo-frame channel (404). [album] is an album id; [v] changes on a recrop. */
data class TvPhoto(
    val id: String,
    val caption: String = "",
    val album: String = "",
    val v: Double = 0.0,
    val crop: TvCrop? = null,
) {
    val prep: Boolean get() = album == PREP_ALBUM || id.startsWith("prep:")
}

/** An album; switched-off albums are skipped by the slideshow. */
data class TvAlbum(val id: String, val name: String = id, val on: Boolean = true, val count: Int = 0, val prep: Boolean = id == PREP_ALBUM)

data class TvPhotos(val photos: List<TvPhoto> = emptyList(), val albums: List<TvAlbum> = emptyList(), val seconds: Int = 8)

/** What's on the TV right now (GET /status). */
data class TvStatus(val channel: Int? = null, val name: String = "", val running: Boolean = false)

enum class PhotoSize(val param: String) { THUMB("thumb"), BIG("big"), ORIG("orig") }

/** The remote's buttons and the names the Pi knows them by (POST /key). */
enum class RemoteKey(val wire: String) {
    POWER("KEY_POWER"), MUTE("KEY_MUTE"), VOL_UP("KEY_VOLUMEUP"), VOL_DOWN("KEY_VOLUMEDOWN"),
    CH_UP("KEY_CHANNELUP"), CH_DOWN("KEY_CHANNELDOWN"), LAST("KEY_LAST"),
    UP("KEY_UP"), DOWN("KEY_DOWN"), LEFT("KEY_LEFT"), RIGHT("KEY_RIGHT"), OK("KEY_OK"), BACK("KEY_BACK"),
    GUIDE("KEY_EPG"), INFO("KEY_INFO"), RECORDINGS("KEY_PVR"),
    PLAY_PAUSE("KEY_PLAYPAUSE"), REWIND("KEY_REWIND"), FAST_FORWARD("KEY_FASTFORWARD"),
    D0("KEY_0"), D1("KEY_1"), D2("KEY_2"), D3("KEY_3"), D4("KEY_4"), D5("KEY_5"), D6("KEY_6"), D7("KEY_7"), D8("KEY_8"), D9("KEY_9");

    val digit: Int? get() = if (name.length == 2 && name[0] == 'D') name[1].digitToInt() else null

    companion object { fun digit(n: Int): RemoteKey = valueOf("D$n") }
}

/** The JPEGs a new photo goes up as: the TV picture (1280×960), its thumb (320×240) and the uncropped original. */
class PhotoUpload(val pic: ByteArray, val thumb: ByteArray, val orig: ByteArray, val crop: TvCrop)

/** Thrown for a part of the app whose Pi endpoint isn't built yet. */
class PendingEndpoint(val part: String) : Exception("Waiting on the Pi for $part")

/** The Pi answered with an error. Its text is written to be shown to the person as it is. */
class TvRefused(val code: Int, text: String) : IOException(text.ifBlank { "The TV said no ($code)" })

/** Everything the app asks the TV. Fake in tests. */
interface FishApi {
    suspend fun status(): TvStatus
    suspend fun photos(): TvPhotos
    fun imageUrl(photo: TvPhoto, size: PhotoSize): String
    /** The live TV picture, as a JPEG. */
    suspend fun frame(): ByteArray
    /** Adds a photo to album [album] (an id); returns its id and the new library. */
    suspend fun addPhoto(upload: PhotoUpload, caption: String, album: String): Pair<String?, TvPhotos>
    suspend fun editPhoto(id: String, caption: String, album: String): TvPhotos
    suspend fun deletePhoto(id: String): TvPhotos
    suspend fun setAlbumOn(id: String, on: Boolean): TvPhotos
    /** Makes an album; returns its id and the new library. */
    suspend fun newAlbum(name: String): Pair<String?, TvPhotos>
    suspend fun showNow(id: String): TvPhotos
    suspend fun press(key: RemoteKey)
    /** Which parts are still waiting on the Pi, so the UI can say so instead of failing. */
    val pending: Set<String>
}

const val PART_PROGRAMS = "the program editor"

/** The real connection, one call per row of the endpoint sheet. */
class HttpFishApi(private val base: String = FISH_BASE) : FishApi {
    override val pending: Set<String> = setOf(PART_PROGRAMS)

    override suspend fun status(): TvStatus = parseStatus(request("GET", "/status", timeoutMs = 3000).decodeToString())

    override suspend fun photos(): TvPhotos = parsePhotos(request("GET", "/photos").decodeToString())

    override fun imageUrl(photo: TvPhoto, size: PhotoSize) =
        "$base/photos/img?id=${URLEncoder.encode(photo.id, "UTF-8")}&s=${size.param}&v=${photo.v}"

    override suspend fun frame(): ByteArray = request("GET", "/frame.jpg", timeoutMs = 3000)

    override suspend fun addPhoto(upload: PhotoUpload, caption: String, album: String): Pair<String?, TvPhotos> {
        val b64 = Base64.getEncoder()
        val body = buildJsonObject {
            put("album", album)
            put("caption", caption.take(CAPTION_MAX))
            putJsonObject("crop") {
                put("rot", upload.crop.rot); put("z", upload.crop.z); put("cx", upload.crop.cx); put("cy", upload.crop.cy)
            }
            put("pic", b64.encodeToString(upload.pic))
            put("thumb", b64.encodeToString(upload.thumb))
            put("orig", b64.encodeToString(upload.orig))
        }
        return withId(postJson("/photos/add", body))
    }

    override suspend fun editPhoto(id: String, caption: String, album: String): TvPhotos =
        parsePhotos(postJson("/photos/edit", buildJsonObject { put("id", id); put("caption", caption.take(CAPTION_MAX)); put("album", album) }))

    override suspend fun deletePhoto(id: String): TvPhotos = parsePhotos(postJson("/photos/delete", buildJsonObject { put("id", id) }))

    override suspend fun setAlbumOn(id: String, on: Boolean): TvPhotos =
        parsePhotos(postJson("/photos/album", buildJsonObject { put("op", "on"); put("id", id); put("on", on) }))

    override suspend fun newAlbum(name: String): Pair<String?, TvPhotos> =
        withId(postJson("/photos/album", buildJsonObject { put("op", "new"); put("name", name.take(ALBUM_NAME_MAX)) }))

    override suspend fun showNow(id: String): TvPhotos = parsePhotos(postJson("/photos/show", buildJsonObject { put("id", id) }))

    override suspend fun press(key: RemoteKey) {
        request("POST", "/key", key.wire.toByteArray(), "text/plain; charset=utf-8", timeoutMs = 3000)
    }

    private suspend fun postJson(path: String, body: JsonObject): String =
        request("POST", path, body.toString().toByteArray(), "application/json", timeoutMs = 20000).decodeToString()

    private fun withId(body: String): Pair<String?, TvPhotos> {
        val id = (runCatching { lenient.parseToJsonElement(body) }.getOrNull() as? JsonObject)?.str("id")
        return id to parsePhotos(body)
    }

    private suspend fun request(method: String, path: String, body: ByteArray? = null, type: String? = null, timeoutMs: Int = 8000): ByteArray =
        withContext(Dispatchers.IO) {
            val conn = (URL(base + path).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = timeoutMs.coerceAtMost(5000)
                readTimeout = timeoutMs
                useCaches = false
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", type ?: "application/octet-stream")
                    setFixedLengthStreamingMode(body.size)
                }
            }
            try {
                if (body != null) conn.outputStream.use { it.write(body) }
                val code = conn.responseCode
                val bytes = (if (code in 200..299) conn.inputStream else conn.errorStream)?.use { it.readBytes() } ?: ByteArray(0)
                if (code !in 200..299) throw TvRefused(code, bytes.decodeToString().trim().take(200))
                bytes
            } finally {
                conn.disconnect()
            }
        }
}

private val lenient = Json { ignoreUnknownKeys = true; isLenient = true }

/** Reads GET /status. */
fun parseStatus(body: String): TvStatus {
    val o = runCatching { lenient.parseToJsonElement(body) }.getOrNull() as? JsonObject ?: return TvStatus()
    return TvStatus(
        channel = (o["channel"] as? JsonPrimitive)?.intOrNull,
        name = o.str("name").orEmpty(),
        running = (o["running"] as? JsonPrimitive)?.booleanOrNull ?: false,
    )
}

/** Reads the library, as GET /photos and every photo POST return it. */
fun parsePhotos(body: String): TvPhotos {
    val root = runCatching { lenient.parseToJsonElement(body) }.getOrNull() as? JsonObject ?: return TvPhotos()
    val albums = root.list("albums").mapNotNull { a ->
        val o = a as? JsonObject ?: return@mapNotNull null
        val id = o.str("id") ?: return@mapNotNull null
        TvAlbum(
            id = id,
            name = o.str("name") ?: id,
            on = (o["on"] as? JsonPrimitive)?.booleanOrNull ?: true,
            count = (o["count"] as? JsonPrimitive)?.intOrNull ?: 0,
            prep = (o["prep"] as? JsonPrimitive)?.booleanOrNull ?: (id == PREP_ALBUM),
        )
    }
    val photos = root.list("photos").mapNotNull { p ->
        val o = p as? JsonObject ?: return@mapNotNull null
        val id = o.str("id") ?: return@mapNotNull null
        val crop = (o["crop"] as? JsonObject)?.let { c ->
            TvCrop(
                rot = (c["rot"] as? JsonPrimitive)?.intOrNull ?: 0,
                z = (c["z"] as? JsonPrimitive)?.floatOrNull ?: 1f,
                cx = (c["cx"] as? JsonPrimitive)?.floatOrNull ?: 0.5f,
                cy = (c["cy"] as? JsonPrimitive)?.floatOrNull ?: 0.5f,
            )
        }
        TvPhoto(id, o.str("caption").orEmpty(), o.str("album").orEmpty(), (o["v"] as? JsonPrimitive)?.doubleOrNull ?: 0.0, crop)
    }
    return TvPhotos(photos, albums, (root["seconds"] as? JsonPrimitive)?.intOrNull ?: 8)
}

private fun JsonObject.list(key: String): List<JsonElement> = (this[key] as? JsonArray) ?: emptyList()

private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
