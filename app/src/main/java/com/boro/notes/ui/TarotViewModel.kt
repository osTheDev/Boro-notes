package com.boro.notes.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.boro.notes.tarot.TarotJson
import com.boro.notes.tarot.TarotMat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the mat is kept between launches. */
interface TarotStore {
    fun load(): String?
    fun save(json: String)
}

/** The mat lives in SharedPreferences (one small JSON string), so tarot needs no database change. */
class PrefsTarotStore(context: Context) : TarotStore {
    private val prefs = context.getSharedPreferences("tarot", Context.MODE_PRIVATE)
    override fun load(): String? = prefs.getString("mat", null)
    override fun save(json: String) { prefs.edit().putString("mat", json).apply() }
}

/** Keeps the mat in memory only (tests, previews). */
class InMemoryTarotStore(var saved: String? = null) : TarotStore {
    override fun load(): String? = saved
    override fun save(json: String) { saved = json }
}

/** The tarot mat: every change is saved straight away, so a spread survives closing the app. */
class TarotViewModel(private val store: TarotStore) : ViewModel() {
    private val _mat = MutableStateFlow(TarotJson.decode(store.load()))
    val mat: StateFlow<TarotMat> = _mat.asStateFlow()

    /** Card whose facts are showing over the mat (long press, Info), or null. */
    private val _info = MutableStateFlow<Int?>(null)
    val info: StateFlow<Int?> = _info.asStateFlow()

    fun showInfo(card: Int?) { _info.value = card }

    fun change(f: (TarotMat) -> TarotMat) {
        val next = f(_mat.value)
        if (next == _mat.value) return
        _mat.value = next
        store.save(TarotJson.encode(next))
    }

    fun draw(x: Float, y: Float) = change { it.draw(x, y) }
    fun move(card: Int, x: Float, y: Float) = change { it.move(card, x, y) }
    fun raise(card: Int) = change { it.raise(card) }
    fun flip(card: Int) = change { it.flip(card) }
    fun reverse(card: Int) = change { it.reverse(card) }
    fun turn(card: Int) = change { it.turn(card) }
    fun returnToDeck(card: Int) = change { it.returnToDeck(card) }
    fun layOut(card: Int, x: Float = 0.5f, y: Float = 0.5f) = change { it.layOut(card, x, y) }
    fun shuffle() = change { it.shuffled() }
    fun gather() = change { it.gather() }
    fun flipAll(faceUp: Boolean) = change { it.flipAll(faceUp) }

    companion object {
        fun factory(store: TarotStore): ViewModelProvider.Factory = viewModelFactory {
            initializer { TarotViewModel(store) }
        }
    }
}
