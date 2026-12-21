package com.boro.notes.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.boro.notes.tv.FishApi
import com.boro.notes.tv.PendingEndpoint
import com.boro.notes.tv.RemoteKey
import com.boro.notes.tv.TvPhoto
import com.boro.notes.tv.TvPhotos
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Is the TV reachable? */
enum class TvLink { CHECKING, ONLINE, OFFLINE }

/** The Fish Network tile: remote, slideshow editor and Send to TV. */
class FishTvViewModel(val api: FishApi) : ViewModel() {
    private val _link = MutableStateFlow(TvLink.CHECKING)
    val link: StateFlow<TvLink> = _link.asStateFlow()

    private val _photos = MutableStateFlow(TvPhotos())
    val photos: StateFlow<TvPhotos> = _photos.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** A short message for the snackbar (sent, failed, waiting on the Pi...). */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Digits typed on the number pad, sent together after a short pause like a real cable box. */
    private val _digits = MutableStateFlow("")
    val digits: StateFlow<String> = _digits.asStateFlow()
    private var digitJob: Job? = null

    fun isPending(part: String) = part in api.pending

    fun consumeMessage() { _message.value = null }

    fun checkLink() {
        viewModelScope.launch {
            _link.value = if (api.ping()) TvLink.ONLINE else TvLink.OFFLINE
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
        viewModelScope.launch { run("send that") { api.press(key) } }
    }

    fun typeDigit(n: Int) {
        if (_digits.value.length >= 3) _digits.value = ""
        _digits.value += n
        press(RemoteKey.digit(n))
        digitJob?.cancel()
        digitJob = viewModelScope.launch { delay(DIGIT_PAUSE_MS); _digits.value = "" }
    }

    fun addPhoto(jpeg: ByteArray, caption: String, album: String, showAfter: Boolean = false, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val ok = run("add the photo") {
                val added = api.addPhoto(jpeg, caption.trim(), album.trim())
                if (showAfter && added != null) api.showNow(added.id)
            }
            if (ok) {
                _message.value = if (showAfter) "On the TV now" else "Added to the slideshow"
                refreshPhotos()
                onDone()
            }
        }
    }

    fun editPhoto(photo: TvPhoto, caption: String, album: String) {
        viewModelScope.launch {
            if (run("save the photo") { api.editPhoto(photo.id, caption.trim(), album.trim()) }) {
                _photos.value = _photos.value.copy(photos = _photos.value.photos.map {
                    if (it.id == photo.id) it.copy(caption = caption.trim(), album = album.trim()) else it
                })
                refreshPhotos()
            }
        }
    }

    fun deletePhoto(photo: TvPhoto) {
        viewModelScope.launch {
            if (run("delete the photo") { api.deletePhoto(photo.id) }) {
                _photos.value = _photos.value.copy(photos = _photos.value.photos.filterNot { it.id == photo.id })
                _message.value = "Deleted from the TV"
            }
        }
    }

    fun setAlbum(name: String, on: Boolean) {
        viewModelScope.launch {
            if (run("switch the album") { api.setAlbum(name, on) }) {
                _photos.value = _photos.value.copy(albums = _photos.value.albums.map { if (it.name == name) it.copy(on = on) else it })
            }
        }
    }

    fun showNow(photo: TvPhoto) {
        viewModelScope.launch { if (run("show the photo") { api.showNow(photo.id) }) _message.value = "On the TV now" }
    }

    /** Runs a call to the TV; on failure says what went wrong instead of crashing. */
    private suspend fun run(what: String, block: suspend () -> Unit): Boolean = try {
        block()
        _link.value = TvLink.ONLINE
        true
    } catch (e: PendingEndpoint) {
        _message.value = "${e.part.replaceFirstChar(Char::uppercase)} isn't hooked up to the Pi yet"
        false
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        _link.value = TvLink.OFFLINE
        _message.value = "Couldn't $what. Is the phone on home Wi-Fi?"
        false
    }

    companion object {
        const val DIGIT_PAUSE_MS = 1500L
        fun factory(api: FishApi): ViewModelProvider.Factory = viewModelFactory { initializer { FishTvViewModel(api) } }
    }
}
