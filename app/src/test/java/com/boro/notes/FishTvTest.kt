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
import com.boro.notes.tv.HttpFishApi
import com.boro.notes.tv.PART_PROGRAMS
import com.boro.notes.tv.PhotoSize
import com.boro.notes.tv.PhotoUpload
import com.boro.notes.tv.RemoteKey
import com.boro.notes.tv.TvAlbum
import com.boro.notes.tv.TvCrop
import com.boro.notes.tv.TvPhoto
import com.boro.notes.tv.TvPhotos
import com.boro.notes.tv.TvRefused
import com.boro.notes.tv.TvStatus
import com.boro.notes.tv.parsePhotos
import com.boro.notes.tv.parseStatus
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

/** A TV that answers from memory, the way the endpoint sheet says the Pi does. */
class FakeFishApi(
    var data: TvPhotos = TvPhotos(),
    override val pending: Set<String> = setOf(PART_PROGRAMS),
    var online: Boolean = true,
    var status: TvStatus = TvStatus(404, "Slideshow", true),
) : FishApi {
    val pressed = mutableListOf<RemoteKey>()
    val added = mutableListOf<Triple<PhotoUpload, String, String>>()
    val shown = mutableListOf<String>()

    private fun check() { if (!online) throw java.io.IOException("offline") }
    private fun editable(id: String) {
        if (data.photos.firstOrNull { it.id == id }?.prep == true) throw TvRefused(409, "That's a CRT Prep picture")
    }

    override suspend fun status(): TvStatus { check(); return status }
    override suspend fun photos(): TvPhotos { check(); return data }
    override fun imageUrl(photo: TvPhoto, size: PhotoSize) = ""
    override suspend fun frame(): ByteArray { check(); throw TvRefused(503, "No picture yet") }
    override suspend fun addPhoto(upload: PhotoUpload, caption: String, album: String): Pair<String?, TvPhotos> {
        check()
        added += Triple(upload, caption, album)
        val p = TvPhoto("new${added.size}", caption, album)
        data = data.copy(photos = listOf(p) + data.photos)
        return p.id to data
    }
    override suspend fun editPhoto(id: String, caption: String, album: String): TvPhotos {
        check(); editable(id)
        data = data.copy(photos = data.photos.map { if (it.id == id) it.copy(caption = caption, album = album) else it })
        return data
    }
    override suspend fun deletePhoto(id: String): TvPhotos { check(); editable(id); data = data.copy(photos = data.photos.filterNot { it.id == id }); return data }
    override suspend fun setAlbumOn(id: String, on: Boolean): TvPhotos {
        check()
        data = data.copy(albums = data.albums.map { if (it.id == id) it.copy(on = on) else it })
        return data
    }
    override suspend fun newAlbum(name: String): Pair<String?, TvPhotos> {
        check()
        val id = name.lowercase().replace(' ', '-')
        data = data.copy(albums = data.albums + TvAlbum(id, name))
        return id to data
    }
    override suspend fun showNow(id: String): TvPhotos { check(); shown += id; return data }
    override suspend fun press(key: RemoteKey) { check(); pressed += key }
}

private val SAMPLE = TvPhotos(
    photos = listOf(TvPhoto("a1", "Beach", "trips"), TvPhoto("b2", "Cat", "pets"), TvPhoto("prep:beach/p0.jpg", "", "prep")),
    albums = listOf(TvAlbum("trips", "Trips"), TvAlbum("pets", "Pets", on = false), TvAlbum("prep", "From CRT Prep", prep = true)),
)

private fun upload() = PhotoUpload(byteArrayOf(1), byteArrayOf(2), byteArrayOf(3), TvCrop())

class FishTvLogicTest {
    @Test fun readsTheLibraryAsTheSheetShowsIt() {
        val body = """{"albums": [
           {"id": "my-photos", "name": "My Photos", "on": true, "count": 3},
           {"id": "prep", "name": "From CRT Prep", "on": false, "count": 2, "prep": true}],
         "photos": [
           {"id": "1a290c7290b509f02", "album": "my-photos", "caption": "Sunset at the lake",
            "added": 1797725301.0, "v": 1797725302.1,
            "crop": {"rot": 0, "z": 1.0, "cx": 0.5, "cy": 0.67}},
           {"id": "prep:beach/p0.jpg", "album": "prep", "caption": "", "added": 1797725269.6,
            "v": 1797725269.6, "name": "beach/p0.jpg"}],
         "seconds": 8, "id": "1a290c7290b509f02"}"""
        val lib = parsePhotos(body)
        assertEquals(listOf(TvAlbum("my-photos", "My Photos", true, 3), TvAlbum("prep", "From CRT Prep", false, 2, prep = true)), lib.albums)
        val sunset = lib.photos.first()
        assertEquals("my-photos", sunset.album)
        assertEquals(TvCrop(0, 1f, 0.5f, 0.67f), sunset.crop)
        assertEquals(1797725302.1, sunset.v, 0.0001)
        assertFalse(sunset.prep)
        assertTrue(lib.photos[1].prep)
        assertEquals(8, lib.seconds)
        assertEquals(TvPhotos(), parsePhotos("not json"))
    }

    @Test fun networkConfigListsEachHostOnce() {
        // Android lowercases these and crashes the app on a duplicate (build 181 did).
        val xml = java.io.File("src/main/res/xml/network_security_config.xml").readText()
        val domains = Regex("<domain[^>]*>([^<]+)</domain>").findAll(xml).map { it.groupValues[1].trim().lowercase() }.toList()
        assertEquals(domains.distinct(), domains)
        assertTrue("fish-network.local" in domains)
        assertTrue(java.net.URL(com.boro.notes.tv.FISH_BASE).host.lowercase() in domains)
    }

    @Test fun readsStatus() {
        assertEquals(TvStatus(404, "Slideshow", true), parseStatus("""{"channel": 404, "name": "Slideshow", "running": true}"""))
        assertEquals(TvStatus(), parseStatus("oops"))
    }

    @Test fun keysUseThePiNames() {
        assertEquals("KEY_EPG", RemoteKey.GUIDE.wire)
        assertEquals("KEY_CHANNELUP", RemoteKey.CH_UP.wire)
        assertEquals("KEY_VOLUMEDOWN", RemoteKey.VOL_DOWN.wire)
        assertEquals("KEY_7", RemoteKey.digit(7).wire)
        assertEquals(7, RemoteKey.D7.digit)
        assertEquals(null, RemoteKey.OK.digit)
        // Everything matches what the Pi accepts.
        RemoteKey.entries.forEach { assertTrue(it.wire, Regex("KEY_[A-Z0-9_]{1,24}").matches(it.wire)) }
    }

    @Test fun imageUrlsCarryTheVersionAndEncodeIds() {
        val url = HttpFishApi("http://tv").imageUrl(TvPhoto("prep:beach/p0.jpg", v = 12.5), PhotoSize.THUMB)
        assertEquals("http://tv/photos/img?id=prep%3Abeach%2Fp0.jpg&s=thumb&v=12.5", url)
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

        // Stored the way the Pi's own page does, and read back.
        val tv = Crop4x3(0.4f, 0.6f, 2f).toTv()
        assertEquals(TvCrop(0, 2f, 0.4f, 0.6f), tv)
        assertEquals(Crop4x3(0.4f, 0.6f, 2f), Crop4x3.from(tv))

        // Originals shrink to 1600 on the long side; small ones aren't blown up.
        assertEquals(1200 to 1600, Crop4x3.origSize(3000, 4000))
        assertEquals(800 to 600, Crop4x3.origSize(800, 600))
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
        vm.checkLink()
        assertEquals(TvStatus(404, "Slideshow", true), vm.status.value)
        assertEquals(TvLink.ONLINE, vm.link.value)
    }

    @Test fun photosGoToAlbumsByIdAndNewNamesMakeAlbums() = runTest {
        val api = FakeFishApi(SAMPLE)
        val vm = FishTvViewModel(api)
        vm.refreshPhotos()
        assertEquals(3, vm.photos.value.photos.size)

        // A picked album name is sent as its id.
        vm.addPhoto(upload(), "  Sunset ", "Trips", showAfter = true)
        assertEquals("Sunset" to "trips", api.added.last().let { it.second to it.third })
        assertEquals(listOf("new1"), api.shown)
        assertEquals(4, vm.photos.value.photos.size)

        // A new name makes the album first.
        vm.addPhoto(upload(), "Tree", "Christmas 2026")
        assertEquals("christmas-2026", api.added.last().third)
        assertTrue(vm.photos.value.albums.any { it.name == "Christmas 2026" })

        // Blank goes to the first album you can add to (never CRT Prep's).
        vm.addPhoto(upload(), "", "")
        assertEquals("trips", api.added.last().third)

        vm.editPhoto(vm.photos.value.photos.first { it.id == "a1" }, "Beach day", "Pets")
        assertEquals(TvPhoto("a1", "Beach day", "pets"), api.data.photos.first { it.id == "a1" })

        vm.setAlbum("pets", true)
        assertTrue(vm.photos.value.albums.first { it.id == "pets" }.on)

        vm.deletePhoto(vm.photos.value.photos.first { it.id == "b2" })
        assertFalse(api.data.photos.any { it.id == "b2" })
    }

    @Test fun theTvsOwnErrorTextIsShown() = runTest {
        val api = FakeFishApi(SAMPLE)
        val vm = FishTvViewModel(api)
        vm.refreshPhotos()
        vm.deletePhoto(SAMPLE.photos.first { it.prep })
        assertEquals("That's a CRT Prep picture", vm.message.value)
        assertEquals(TvLink.ONLINE, vm.link.value)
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
        rule.onNodeWithTag("tv-photo-a1").assertIsDisplayed()
        rule.onNodeWithTag("tv-photo-a1").performClick()
        rule.waitForIdle()
        // The sheet sits in its own window, where Robolectric touch offsets can miss: tap through semantics.
        rule.onNodeWithTag("tv-show-now").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(listOf("a1"), api.shown)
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
