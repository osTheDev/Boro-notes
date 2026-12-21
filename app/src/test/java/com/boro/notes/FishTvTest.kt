package com.boro.notes

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boro.notes.tv.Crop4x3
import com.boro.notes.tv.CropRect
import com.boro.notes.tv.FishApi
import com.boro.notes.tv.PART_PHOTO_EDITS
import com.boro.notes.tv.PART_PROGRAMS
import com.boro.notes.tv.PART_REMOTE
import com.boro.notes.tv.PendingEndpoint
import com.boro.notes.tv.PhotoSize
import com.boro.notes.tv.RemoteKey
import com.boro.notes.tv.TvAlbum
import com.boro.notes.tv.TvPhoto
import com.boro.notes.tv.TvPhotos
import com.boro.notes.tv.parsePhotos
import com.boro.notes.ui.FishTvScreen
import com.boro.notes.ui.FishTvViewModel
import com.boro.notes.ui.IdeasViewModel
import com.boro.notes.ui.TAG_TV_SLIDES
import com.boro.notes.ui.TAG_TV_TAB_PROGRAMS
import com.boro.notes.ui.TAG_TV_TAB_SLIDES
import com.boro.notes.ui.TvLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A TV that answers from memory. [pending] parts refuse like the real one does. */
class FakeFishApi(
    var data: TvPhotos = TvPhotos(),
    override val pending: Set<String> = emptySet(),
    var online: Boolean = true,
) : FishApi {
    val pressed = mutableListOf<RemoteKey>()
    val added = mutableListOf<Pair<ByteArray, String>>()
    val shown = mutableListOf<String>()

    private fun check(part: String) {
        if (part in pending) throw PendingEndpoint(part)
        if (!online) throw java.io.IOException("offline")
    }

    override suspend fun ping() = online
    override suspend fun photos(): TvPhotos { check("photos"); return data }
    override fun imageUrl(id: String, size: PhotoSize) = ""
    override suspend fun addPhoto(jpeg: ByteArray, caption: String, album: String): TvPhoto {
        check(PART_PHOTO_EDITS)
        added += jpeg to caption
        val p = TvPhoto("new${added.size}", caption, album)
        data = data.copy(photos = data.photos + p)
        return p
    }
    override suspend fun editPhoto(id: String, caption: String, album: String) {
        check(PART_PHOTO_EDITS)
        data = data.copy(photos = data.photos.map { if (it.id == id) it.copy(caption = caption, album = album) else it })
    }
    override suspend fun deletePhoto(id: String) { check(PART_PHOTO_EDITS); data = data.copy(photos = data.photos.filterNot { it.id == id }) }
    override suspend fun setAlbum(name: String, on: Boolean) {
        check(PART_PHOTO_EDITS)
        data = data.copy(albums = data.albums.map { if (it.name == name) it.copy(on = on) else it })
    }
    override suspend fun showNow(id: String) { check(PART_PHOTO_EDITS); shown += id }
    override suspend fun press(key: RemoteKey) { check(PART_REMOTE); pressed += key }
}

private val SAMPLE = TvPhotos(
    photos = listOf(TvPhoto("a", "Beach", "Trips"), TvPhoto("b", "Cat", "Pets"), TvPhoto("c")),
    albums = listOf(TvAlbum("Trips"), TvAlbum("Pets", on = false)),
)

class FishTvLogicTest {
    @Test fun readsPhotoListsInTheShapesThePiMightSend() {
        val bare = parsePhotos("""[{"id":"1","caption":"Hi","album":"Trips"},{"id":"2"}]""")
        assertEquals(listOf(TvPhoto("1", "Hi", "Trips"), TvPhoto("2")), bare.photos)
        assertEquals(listOf(TvAlbum("Trips")), bare.albums) // named on a photo, so it's listed (on)

        val wrapped = parsePhotos("""{"photos":[{"id":"x"}],"albums":[{"name":"Pets","on":false},"Trips"]}""")
        assertEquals(listOf(TvPhoto("x")), wrapped.photos)
        assertEquals(listOf(TvAlbum("Pets", false), TvAlbum("Trips")), wrapped.albums)

        val map = parsePhotos("""{"photos":[],"albums":{"Pets":true,"Old":false}}""")
        assertEquals(listOf(TvAlbum("Pets"), TvAlbum("Old", false)), map.albums)

        assertEquals(TvPhotos(), parsePhotos("not json"))
    }

    @Test fun cropIsAlwaysFourByThreeAndStaysOnThePhoto() {
        // A tall phone photo: the frame takes its full width.
        val r = Crop4x3().rect(3000, 4000)
        assertEquals(CropRect(0, 875, 3000, 2250), r)
        // A wide panorama: its full height.
        assertEquals(CropRect(1100, 0, 1600, 1200), Crop4x3().rect(3800, 1200))

        // Dragging far right can't pull the frame off the left edge.
        val dragged = Crop4x3().moved(3000, 4000, viewW = 300f, dx = 5000f, dy = 0f)
        assertEquals(0, dragged.rect(3000, 4000).left)
        // Pinching in halves the frame, still 4:3, and zoom never goes below 1.
        val zoomed = Crop4x3().moved(3000, 4000, 300f, 0f, 0f, scale = 2f)
        assertEquals(1500, zoomed.rect(3000, 4000).width)
        assertEquals(1125, zoomed.rect(3000, 4000).height)
        assertEquals(1f, Crop4x3().moved(3000, 4000, 300f, 0f, 0f, scale = 0.2f).zoom)

        // Big crops shrink to the TV's max; small ones aren't blown up.
        assertEquals(1600 to 1200, Crop4x3.outputSize(CropRect(0, 0, 3000, 2250)))
        assertEquals(800 to 600, Crop4x3.outputSize(CropRect(0, 0, 800, 600)))
    }

    @Test fun digitKeysMapBothWays() {
        assertEquals(RemoteKey.D7, RemoteKey.digit(7))
        assertEquals(7, RemoteKey.D7.digit)
        assertEquals(null, RemoteKey.OK.digit)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FishTvViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun remoteSendsKeysAndShowsTypedChannel() = runTest {
        val api = FakeFishApi()
        val vm = FishTvViewModel(api)
        vm.press(RemoteKey.CH_UP)
        vm.typeDigit(4); vm.typeDigit(0); vm.typeDigit(4)
        assertEquals(listOf(RemoteKey.CH_UP, RemoteKey.D4, RemoteKey.D0, RemoteKey.D4), api.pressed)
        assertEquals("404", vm.digits.value)
    }

    @Test fun partsWaitingOnThePiSaySoInsteadOfFailing() = runTest {
        val api = FakeFishApi(pending = setOf(PART_REMOTE, PART_PHOTO_EDITS, PART_PROGRAMS))
        val vm = FishTvViewModel(api)
        vm.press(RemoteKey.POWER)
        assertTrue(vm.message.value!!.contains("isn't hooked up"))
        assertTrue(vm.isPending(PART_REMOTE))
        // Not a Wi-Fi problem, so the link isn't marked down.
        assertFalse(vm.link.value == TvLink.OFFLINE)
    }

    @Test fun slideshowEditsReachTheTv() = runTest {
        val api = FakeFishApi(SAMPLE)
        val vm = FishTvViewModel(api)
        vm.refreshPhotos()
        assertEquals(3, vm.photos.value.photos.size)

        vm.addPhoto(byteArrayOf(1, 2, 3), "  Sunset ", "Trips", showAfter = true)
        assertEquals("Sunset", api.added.single().second)
        assertEquals(listOf("new1"), api.shown)
        assertEquals(4, vm.photos.value.photos.size)

        vm.editPhoto(vm.photos.value.photos.first(), "Beach day", "Trips")
        assertEquals("Beach day", api.data.photos.first().caption)

        vm.setAlbum("Pets", true)
        assertTrue(vm.photos.value.albums.first { it.name == "Pets" }.on)

        vm.deletePhoto(vm.photos.value.photos.first { it.id == "b" })
        assertFalse(api.data.photos.any { it.id == "b" })
    }

    @Test fun offlineTvIsReported() = runTest {
        val vm = FishTvViewModel(FakeFishApi(online = false))
        vm.checkLink()
        assertEquals(TvLink.OFFLINE, vm.link.value)
        vm.refreshPhotos()
        assertTrue(vm.message.value!!.contains("Wi-Fi"))
    }
}

/** Fish Network on the cover screen: the remote first, then the slideshow. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class CoverFishTvLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test fun remoteThenSlides() {
        val api = FakeFishApi(SAMPLE)
        val vm = FishTvViewModel(api)
        rule.setContent { FishTvScreen(vm, IdeasViewModel(FakeIdeaRepository()), wide = false) }

        rule.onNodeWithTag("tv-key-power").assertIsDisplayed()
        rule.onNodeWithTag("tv-key-ok").performClick()
        rule.waitForIdle()
        assertEquals(listOf(RemoteKey.OK), api.pressed)

        rule.onNodeWithTag(TAG_TV_TAB_SLIDES).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(TAG_TV_SLIDES).assertIsDisplayed()
        rule.onNodeWithTag("tv-photo-a").assertIsDisplayed()
        rule.onNodeWithTag("tv-photo-a").performClick()
        rule.waitForIdle()
        // The sheet sits in its own window, where Robolectric touch offsets can miss: tap through semantics.
        rule.onNodeWithTag("tv-show-now").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(listOf("a"), api.shown)
    }
}

/** On the inner screen the remote's two halves sit side by side. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w840dp-h900dp")
class InnerFishTvLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test fun remoteHalvesSideBySide() {
        val vm = FishTvViewModel(FakeFishApi())
        rule.setContent { FishTvScreen(vm, IdeasViewModel(FakeIdeaRepository()), wide = true) }
        rule.onNodeWithTag("tv-key-ok").assertIsDisplayed()
        rule.onNodeWithTag("tv-key-d5").assertIsDisplayed()
        rule.onNodeWithTag("tv-key-d5").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tv-digits").assertTextContains("5")
        rule.onNodeWithTag(TAG_TV_TAB_PROGRAMS).performClick()
        rule.waitForIdle()
    }
}
