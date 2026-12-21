package com.boro.notes.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.boro.notes.tv.ALBUM_NAME_MAX
import com.boro.notes.tv.CAPTION_MAX
import com.boro.notes.tv.FishApi
import com.boro.notes.tv.PendingEndpoint
import com.boro.notes.tv.PhotoUpload
import com.boro.notes.tv.RemoteKey
import com.boro.notes.tv.TvPhoto
import com.boro.notes.tv.TvPhotos
import com.boro.notes.tv.TvRefused
import com.boro.notes.tv.TvStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Is the TV reachable? */
enum class TvLink { CHECKING, ONLINE, OFFLINE }

/** The Fish Network tile: remote, slideshow editor and Send to TV. */
class FishTvViewModel(val api: FishApi) : ViewModel() {
    private val _link = MutableStateFlow(TvLink.CHECKING)
    val link: StateFlow<TvLink> = _link.asStateFlow()

    private val _status = MutableStateFlow(TvStatus())
    val status: StateFlow<TvStatus> = _status.asStateFlow()

    private val _photos = MutableStateFlow(TvPhotos())
    val photos: StateFlow<TvPhotos> = _photos.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** Photos still going up (the Pi takes one at a time). */
    private val _uploading = MutableStateFlow(0)
    val uploading: StateFlow<Int> = _uploading.asStateFlow()
    private val uploads = Mutex()

    /** A short message for the snackbar (sent, failed, the TV's own error text...). */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Digits typed on the number pad. The TV tunes [DIGIT_PAUSE_MS] after the last one. */
    private val _digits = MutableStateFlow("")
    val digits: StateFlow<String> = _digits.asStateFlow()
    private var digitJob: Job? = null

    fun isPending(part: String) = part in api.pending

    fun consumeMessage() { _message.value = null }

    fun checkLink() {
        viewModelScope.launch { refreshStatus() }
    }

    /** Asks what's on; quietly marks the TV offline if it doesn't answer. */
    suspend fun refreshStatus() {
        try {
            _status.value = api.status()
            _link.value = TvLink.ONLINE
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _link.value = TvLink.OFFLINE
        }
    }

    /** Keeps the channel readout current while the remote is showing. */
    suspend fun watchStatus() {
        while (true) {
            refreshStatus()
            delay(STATUS_EVERY_MS)
        }
    }

    fun refreshPhotos() {
        viewModelScope.launch {
            _loading.value = true
            run("load the photos") { _photos.value = api.photos() }
            _loading.value = false
        }
    }

    fun press(key: RemoteKey) {
        viewModelScope.launch {
            if (run("send that") { api.press(key) } && key in CHANNEL_KEYS) {
                delay(700); refreshStatus()
            }
        }
    }

    fun typeDigit(n: Int) {
        if (_digits.value.length >= 3) _digits.value = ""
        _digits.value += n
        press(RemoteKey.digit(n))
        digitJob?.cancel()
        digitJob = viewModelScope.launch {
            delay(DIGIT_PAUSE_MS)
            _digits.value = ""
            delay(600); refreshStatus()
        }
    }

    /** Albums photos can go into (CRT Prep's can't be added to). */
    fun editableAlbums() = _photos.value.albums.filterNot { it.prep }

    /**
     * Adds a photo to [album], an album name or id; a name the TV doesn't have yet becomes a new
     * album. Uploads queue up and go one at a time, as the Pi asks.
     */
    fun addPhoto(upload: PhotoUpload, caption: String, album: String, showAfter: Boolean = false, onDone: () -> Unit = {}) {
        _uploading.value++
        viewModelScope.launch {
            val ok = uploads.withLock {
                run("add the photo") {
                    val albumId = albumIdFor(album)
                    val (id, library) = api.addPhoto(upload, caption.trim().take(CAPTION_MAX), albumId)
                    _photos.value = library
                    if (showAfter && id != null) _photos.value = api.showNow(id)
                }
            }
            _uploading.value--
            if (ok) {
                _message.value = if (showAfter) "On the TV now" else "Added to the slideshow"
                onDone()
            }
        }
    }

    fun editPhoto(photo: TvPhoto, caption: String, album: String) {
        viewModelScope.launch {
            run("save the photo") {
                _photos.value = api.editPhoto(photo.id, caption.trim().take(CAPTION_MAX), albumIdFor(album))
            }
        }
    }

    fun deletePhoto(photo: TvPhoto) {
        viewModelScope.launch {
            if (run("delete the photo") { _photos.value = api.deletePhoto(photo.id) }) _message.value = "Deleted from the TV"
        }
    }

    fun setAlbum(id: String, on: Boolean) {
        // Flip it straight away; the TV's answer puts it right if it refuses.
        val before = _photos.value
        _photos.value = before.copy(albums = before.albums.map { if (it.id == id) it.copy(on = on) else it })
        viewModelScope.launch {
            if (!run("switch the album") { _photos.value = api.setAlbumOn(id, on) }) _photos.value = before
        }
    }

    fun showNow(photo: TvPhoto) {
        viewModelScope.launch {
            if (run("show the photo") { _photos.value = api.showNow(photo.id) }) _message.value = "On the TV now"
        }
    }

    /** An album id for what was typed or picked: an existing id or name, else a new album. Blank = the first album. */
    private suspend fun albumIdFor(nameOrId: String): String {
        val want = nameOrId.trim()
        val albums = editableAlbums()
        if (want.isEmpty()) {
            albums.firstOrNull()?.let { return it.id }
            return newAlbum(DEFAULT_ALBUM)
        }
        albums.firstOrNull { it.id == want }?.let { return it.id }
        albums.firstOrNull { it.name.equals(want, ignoreCase = true) }?.let { return it.id }
        return newAlbum(want.take(ALBUM_NAME_MAX))
    }

    private suspend fun newAlbum(name: String): String {
        val (id, library) = api.newAlbum(name)
        _photos.value = library
        return id ?: library.albums.firstOrNull { it.name == name }?.id ?: throw TvRefused(500, "The TV didn't make the album")
    }

    /** Runs a call to the TV; on failure says what went wrong instead of crashing. */
    private suspend fun run(what: String, block: suspend () -> Unit): Boolean = try {
        block()
        _link.value = TvLink.ONLINE
        true
    } catch (e: PendingEndpoint) {
        _message.value = "${e.part.replaceFirstChar(Char::uppercase)} isn't on the Pi yet"
        false
    } catch (e: CancellationException) {
        throw e
    } catch (e: TvRefused) {
        // The TV answered: its text is written to be shown as it is.
        _link.value = TvLink.ONLINE
        _message.value = e.message
        false
    } catch (e: Exception) {
        _link.value = TvLink.OFFLINE
        _message.value = "Couldn't $what. Is the phone on home Wi-Fi?"
        false
    }

    companion object {
        const val DIGIT_PAUSE_MS = 1800L
        const val STATUS_EVERY_MS = 5000L
        const val DEFAULT_ALBUM = "My Photos"
        private val CHANNEL_KEYS = setOf(RemoteKey.CH_UP, RemoteKey.CH_DOWN, RemoteKey.LAST, RemoteKey.POWER)
        fun factory(api: FishApi): ViewModelProvider.Factory = viewModelFactory { initializer { FishTvViewModel(api) } }
    }
}
