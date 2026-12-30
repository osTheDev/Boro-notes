package com.boro.notes.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush as GBrush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boro.notes.data.IdeaKind
import com.boro.notes.studio.StudioJson
import com.boro.notes.tv.CAPTION_MAX
import com.boro.notes.tv.Crop4x3
import com.boro.notes.tv.PhotoSize
import com.boro.notes.tv.PhotoUpload
import com.boro.notes.tv.TV_PIC_H
import com.boro.notes.tv.TV_PIC_W
import com.boro.notes.tv.TV_THUMB_H
import com.boro.notes.tv.TV_THUMB_W
import com.boro.notes.tv.TvCrop
import com.boro.notes.tv.RemoteKey
import com.boro.notes.tv.TV_ASPECT
import com.boro.notes.tv.TvAlbum
import com.boro.notes.tv.TvPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

const val TAG_TV = "fishTv"
const val TAG_TV_TAB_REMOTE = "tvtab-remote"
const val TAG_TV_TAB_SLIDES = "tvtab-slides"
const val TAG_TV_TAB_PROGRAMS = "tvtab-programs"
const val TAG_TV_TAB_PAINT = "tvtab-paint"
const val TAG_TV_LINK = "tv-link"
const val TAG_TV_SLIDES = "tv-slides"
const val TAG_TV_ADD_PHOTOS = "tv-add-photos"
const val TAG_TV_NEW_PAINTING = "tv-new-painting"

/** The TV's own colours: a 90s cable guide's navy and listings yellow. */
private val GuideNavy = Color(0xFF142257)
private val GuideNavyDeep = Color(0xFF0B1230)
private val GuideYellow = Color(0xFFFFE14D)
private val GuideTeal = Color(0xFF29D3C2)

/** Fish Network canvas size: the TV is 4:3. */
const val TV_PAINT_W = 640
const val TV_PAINT_H = 480

/** "Send to TV" for paintings: the TV connection, provided where the Fish Network tile lives. */
val LocalSendToTv = staticCompositionLocalOf<FishTvViewModel?> { null }

private enum class TvTab(val label: String, val icon: ImageVector, val tag: String) {
    REMOTE("Remote", Icons.Filled.SettingsRemote, TAG_TV_TAB_REMOTE),
    SLIDES("Slides", Icons.Filled.PhotoLibrary, TAG_TV_TAB_SLIDES),
    PROGRAMS("Programs", Icons.Filled.CalendarViewWeek, TAG_TV_TAB_PROGRAMS),
    PAINT("Paint", Icons.Filled.Brush, TAG_TV_TAB_PAINT),
}

/** The Fish Network tile: a remote, the slideshow editor, programs (coming) and paintings for the TV. */
@Composable
fun FishTvScreen(vm: FishTvViewModel, ideasVm: IdeasViewModel, wide: Boolean) {
    var tab by rememberSaveable { mutableStateOf(TvTab.REMOTE) }
    var painting by rememberSaveable { mutableStateOf(false) }
    val open by ideasVm.open.collectAsStateWithLifecycle()
    val collections by ideasVm.collections.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.checkLink() }

    val draft = open
    // Set once the painting is up, so the pane comes back when it closes (not while it's loading).
    var paintShown by remember { mutableStateOf(false) }
    LaunchedEffect(draft == null) {
        if (draft == null && paintShown) { painting = false; paintShown = false }
    }
    if (painting && draft != null && draft.pad.paint != null) {
        androidx.compose.runtime.SideEffect { paintShown = true }
        BackHandler { ideasVm.close() }
        PaintScreen(draft, ideasVm, collections)
        return
    }

    val snackbar = remember { SnackbarHostState() }
    val message by vm.message.collectAsStateWithLifecycle()
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.consumeMessage() }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag(TAG_TV)) {
        Column(Modifier.fillMaxSize()) {
            HubTabs(
                tabs = TvTab.entries.map { HubTab(it.label, it.icon, it.tag) },
                selected = tab.ordinal,
                onPick = { tab = TvTab.entries[it] },
                trailing = { LinkDot(vm) },
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    TvTab.REMOTE -> RemotePane(vm, wide)
                    TvTab.SLIDES -> SlidesPane(vm)
                    TvTab.PROGRAMS -> ProgramsPane()
                    TvTab.PAINT -> PaintPane(ideasVm) { painting = true }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

/** Green when the TV answers; tap to check again. */
@Composable
private fun LinkDot(vm: FishTvViewModel) {
    val link by vm.link.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val (colour, label) = when (link) {
        TvLink.ONLINE -> Color(0xFF4CC764) to "TV on Wi-Fi"
        TvLink.OFFLINE -> cs.error to "Can't reach the TV"
        TvLink.CHECKING -> cs.outline to "Checking"
    }
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(cs.surfaceContainer).clickable { vm.checkLink() }.testTag(TAG_TV_LINK),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Tv, label, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(9.dp).clip(CircleShape).background(colour))
    }
}

@Composable
private fun PendingNote(text: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cs.tertiaryContainer).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Info, null, tint = cs.onTertiaryContainer)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = cs.onTertiaryContainer)
    }
}

// ---------------------------------------------------------------- Remote

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RemotePane(vm: FishTvViewModel, wide: Boolean) {
    val digits by vm.digits.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.watchStatus() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (wide) {
            Row(Modifier.widthIn(max = 900.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                RemoteCard(Modifier.weight(1f)) { LivePicture(vm); Spacer(Modifier.height(16.dp)); NavKeys(vm) }
                RemoteCard(Modifier.weight(1f)) { ChannelKeys(vm, digits); Spacer(Modifier.height(16.dp)); PlaybackKeys(vm) }
            }
        } else {
            RemoteCard(Modifier.widthIn(max = 420.dp)) {
                LivePicture(vm)
                Spacer(Modifier.height(16.dp))
                NavKeys(vm)
                Spacer(Modifier.height(16.dp))
                ChannelKeys(vm, digits)
                Spacer(Modifier.height(16.dp))
                PlaybackKeys(vm)
            }
        }
    }
}

@Composable
private fun RemoteCard(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(GBrush.verticalGradient(listOf(Color(0xFF1C2C6B), GuideNavyDeep)))
            .border(2.dp, Color(0xFF2C47A3), RoundedCornerShape(28.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

/** One remote button: chunky, clicks under the finger. */
@Composable
private fun Key(
    key: RemoteKey,
    vm: FishTvViewModel,
    modifier: Modifier = Modifier,
    colour: Color = Color(0xFF2B3F8F),
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    onPress: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    Box(
        modifier
            .clip(shape)
            .background(colour)
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                if (onPress != null) onPress() else vm.press(key)
            }
            .testTag("tv-key-${key.name.lowercase()}"),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Color.White) { content() }
    }
}

@Composable
private fun KeyLabel(text: String, sub: String? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        if (sub != null) Text(sub, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
    }
}

@Composable
private fun NavKeys(vm: FishTvViewModel) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Key(RemoteKey.POWER, vm, Modifier.size(64.dp), colour = Color(0xFFB0283A), shape = CircleShape) {
            Icon(Icons.Filled.PowerSettingsNew, "Power", modifier = Modifier.size(30.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Key(RemoteKey.GUIDE, vm, Modifier.height(56.dp).width(96.dp), colour = Color(0xFFD9B526)) {
                Text("GUIDE", fontWeight = FontWeight.ExtraBold, color = Color(0xFF1A1A1A))
            }
            Key(RemoteKey.INFO, vm, Modifier.size(56.dp)) { Icon(Icons.Filled.Info, "Info") }
        }
    }
    // The D-pad with OK in the middle.
    Box(Modifier.padding(vertical = 18.dp).size(236.dp)) {
        val arm = Modifier.size(76.dp)
        Key(RemoteKey.UP, vm, arm.align(Alignment.TopCenter)) { Icon(Icons.Filled.KeyboardArrowUp, "Up", Modifier.size(40.dp)) }
        Key(RemoteKey.DOWN, vm, arm.align(Alignment.BottomCenter)) { Icon(Icons.Filled.KeyboardArrowDown, "Down", Modifier.size(40.dp)) }
        Key(RemoteKey.LEFT, vm, arm.align(Alignment.CenterStart)) { Icon(Icons.Filled.KeyboardArrowLeft, "Left", Modifier.size(40.dp)) }
        Key(RemoteKey.RIGHT, vm, arm.align(Alignment.CenterEnd)) { Icon(Icons.Filled.KeyboardArrowRight, "Right", Modifier.size(40.dp)) }
        Key(RemoteKey.OK, vm, Modifier.size(84.dp).align(Alignment.Center), colour = Color(0xFF1A9488), shape = CircleShape) {
            Text("OK", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Key(RemoteKey.BACK, vm, Modifier.weight(1f).height(52.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null); Spacer(Modifier.width(6.dp)); Text("Back", fontWeight = FontWeight.Bold) }
        }
        Key(RemoteKey.LAST, vm, Modifier.weight(1f).height(52.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.History, null); Spacer(Modifier.width(6.dp)); Text("Last", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun ChannelKeys(vm: FishTvViewModel, digits: String) {
    val status by vm.status.collectAsStateWithLifecycle()
    val link by vm.link.collectAsStateWithLifecycle()
    // The channel readout, like the LED on a cable box.
    Box(
        Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF050A1C)),
        contentAlignment = Alignment.Center,
    ) {
        val idle = when {
            link == TvLink.OFFLINE -> "NO SIGNAL"
            !status.running && link == TvLink.ONLINE -> "TV OFF"
            status.channel != null -> "${status.channel} ${status.name.uppercase()}".trim()
            else -> "- - -"
        }
        Text(
            digits.ifEmpty { idle },
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
            fontSize = if (digits.isEmpty() && idle.length > 6) 20.sp else 32.sp,
            letterSpacing = if (digits.isEmpty() && idle.length > 6) 2.sp else 6.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = GuideYellow.copy(alpha = if (digits.isEmpty() && status.channel == null) 0.35f else 1f),
            modifier = Modifier.padding(horizontal = 10.dp).testTag("tv-digits"),
        )
    }
    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Rocker("VOL", RemoteKey.VOL_UP, RemoteKey.VOL_DOWN, vm)
        Key(RemoteKey.MUTE, vm, Modifier.size(60.dp), shape = CircleShape) { Icon(Icons.AutoMirrored.Filled.VolumeOff, "Mute") }
        Rocker("CH", RemoteKey.CH_UP, RemoteKey.CH_DOWN, vm)
    }
    Spacer(Modifier.height(14.dp))
    val rows = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { n -> DigitKey(n, vm, Modifier.weight(1f)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.weight(1f))
            DigitKey(0, vm, Modifier.weight(1f))
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun DigitKey(n: Int, vm: FishTvViewModel, modifier: Modifier) {
    Key(RemoteKey.digit(n), vm, modifier.height(60.dp), onPress = { vm.typeDigit(n) }) {
        Text("$n", fontWeight = FontWeight.Bold, fontSize = 24.sp)
    }
}

/** Rewind, play/pause and fast forward (the << >> on Info and debrief pages), and recordings. */
@Composable
private fun PlaybackKeys(vm: FishTvViewModel) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Key(RemoteKey.REWIND, vm, Modifier.weight(1f).height(48.dp)) { Icon(Icons.Filled.FastRewind, "Rewind") }
        Key(RemoteKey.PLAY_PAUSE, vm, Modifier.weight(1f).height(48.dp)) { Icon(Icons.Filled.PlayArrow, "Play or pause") }
        Key(RemoteKey.FAST_FORWARD, vm, Modifier.weight(1f).height(48.dp)) { Icon(Icons.Filled.FastForward, "Fast forward") }
        Key(RemoteKey.RECORDINGS, vm, Modifier.weight(1f).height(48.dp)) { Icon(Icons.Filled.VideoLibrary, "Recordings") }
    }
}

/** What's on the TV right now, refreshed about once a second while the remote is showing. Tap to pause it. */
@Composable
private fun LivePicture(vm: FishTvViewModel) {
    var live by rememberSaveable { mutableStateOf(true) }
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(live) {
        while (live) {
            try {
                val bytes = vm.api.frame()
                frame = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() } ?: frame
                note = null
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: com.boro.notes.tv.TvRefused) {
                note = e.message
            } catch (e: Exception) {
                note = "Can't reach the TV"
            }
            kotlinx.coroutines.delay(LIVE_EVERY_MS)
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(TV_ASPECT)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF050A1C))
            .border(3.dp, Color(0xFF3A3F55), RoundedCornerShape(18.dp))
            .clickable { live = !live }
            .testTag("tv-live"),
        contentAlignment = Alignment.Center,
    ) {
        frame?.let { Image(it, "What's on the TV", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
        val label = note ?: if (!live) "Paused · tap to watch" else if (frame == null) "Tuning in…" else null
        if (label != null) {
            Text(
                label, color = Color.White, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

private const val LIVE_EVERY_MS = 1000L

@Composable
private fun Rocker(label: String, up: RemoteKey, down: RemoteKey, vm: FishTvViewModel) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Key(up, vm, Modifier.size(width = 76.dp, height = 56.dp), shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)) {
            Icon(Icons.Filled.Add, "$label up")
        }
        Text(label, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        Key(down, vm, Modifier.size(width = 76.dp, height = 56.dp), shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)) {
            Text("–", fontWeight = FontWeight.Bold, fontSize = 26.sp)
        }
    }
}

// ---------------------------------------------------------------- Slides

private const val NO_ALBUM = ""

@Composable
private fun SlidesPane(vm: FishTvViewModel) {
    val data by vm.photos.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    var picked by remember { mutableStateOf<TvPhoto?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Photos waiting for their 4:3 crop, as files in filesDir/images.
    val queue = remember { mutableStateListOf<String>() }
    LaunchedEffect(Unit) { vm.refreshPhotos() }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isNotEmpty()) scope.launch { queue.addAll(uris.mapNotNull { importImage(context, it) }) }
    }

    val uploading by vm.uploading.collectAsStateWithLifecycle()
    val albums = data.albums
    val editable = albums.filterNot { it.prep }.map { it.name }
    val groups = buildList {
        albums.forEach { a -> add(a to data.photos.filter { it.album == a.id }) }
        val loose = data.photos.filter { p -> albums.none { it.id == p.album } }
        if (loose.isNotEmpty()) add(TvAlbum(NO_ALBUM, "No album") to loose)
    }

    Box(Modifier.fillMaxSize().testTag(TAG_TV_SLIDES)) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Channel 404 slideshow",
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = vm::refreshPhotos, enabled = !loading, modifier = Modifier.testTag("tv-refresh")) {
                            Icon(Icons.Filled.Refresh, "Reload from the TV")
                        }
                    }
                    Text(
                        "Albums that are on play one photo every ${data.seconds} seconds, newest first." +
                            if (uploading > 0) " Sending $uploading to the TV…" else "",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (data.photos.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        if (loading) "Asking the TV for its photos…" else "No photos yet, or the TV can't be reached. Tap + to add some.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 32.dp, horizontal = 8.dp),
                    )
                }
            }
            groups.forEach { (album, photos) ->
                item(span = { GridItemSpan(maxLineSpan) }, key = "album-${album.id}") {
                    AlbumHeader(album, photos.size) { on -> vm.setAlbum(album.id, on) }
                }
                items(photos, key = { "p-${it.id}" }) { p ->
                    PhotoTile(vm, p, dim = !album.on) { picked = p }
                }
            }
        }
        FloatingActionButton(
            onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            containerColor = GuideYellow,
            contentColor = Color(0xFF1A1A1A),
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp).testTag(TAG_TV_ADD_PHOTOS),
        ) { Icon(Icons.Filled.Add, "Add photos") }
    }

    picked?.let { p ->
        PhotoSheet(vm, p, albums, onDismiss = { picked = null })
    }
    queue.firstOrNull()?.let { file ->
        CropDialog(
            file = file,
            left = queue.size,
            albums = editable,
            onAdd = { upload, caption, album, show -> vm.addPhoto(upload, caption, album, show) },
            onDone = { deleteStoredImage(context, file); queue.remove(file) },
        )
    }
}

@Composable
private fun AlbumHeader(album: TvAlbum, count: Int, onToggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(album.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                (if (count == 1) "1 photo" else "$count photos") + (if (album.prep) " · from CRT Prep" else "") + if (album.id.isNotEmpty() && !album.on) " · off" else "",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (album.id.isNotEmpty()) {
            Switch(album.on, onToggle, modifier = Modifier.testTag("tv-album-${album.id}"))
        }
    }
}

@Composable
private fun PhotoTile(vm: FishTvViewModel, p: TvPhoto, dim: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .aspectRatio(TV_ASPECT)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black)
            .clickable(onClick = onClick)
            .testTag("tv-photo-${p.id}"),
    ) {
        TvImage(vm.api.imageUrl(p, PhotoSize.THUMB), Modifier.fillMaxSize(), alpha = if (dim) 0.4f else 1f)
        if (p.caption.isNotBlank()) {
            Text(
                p.caption,
                color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(GBrush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                    .padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PhotoSheet(vm: FishTvViewModel, photo: TvPhoto, allAlbums: List<TvAlbum>, onDismiss: () -> Unit) {
    val albumName = allAlbums.firstOrNull { it.id == photo.album }?.name ?: photo.album
    val albums = allAlbums.filterNot { it.prep }.map { it.name }
    var caption by rememberSaveable(photo.id) { mutableStateOf(photo.caption) }
    var album by rememberSaveable(photo.id) { mutableStateOf(albumName) }
    var confirmDelete by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(TV_ASPECT).clip(RoundedCornerShape(12.dp)).background(Color.Black)) {
                TvImage(vm.api.imageUrl(photo, PhotoSize.BIG), Modifier.fillMaxSize(), fit = true)
            }
            if (photo.prep) {
                Text(
                    "A CRT Prep picture: you can show it, but it's edited on the TV's library sticks.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                OutlinedTextField(
                    caption, { caption = it.take(CAPTION_MAX) }, label = { Text("Caption") }, singleLine = true,
                    supportingText = { Text("${caption.length}/$CAPTION_MAX") },
                    modifier = Modifier.fillMaxWidth().testTag("tv-caption"),
                )
                AlbumField(album, albums) { album = it }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.showNow(photo) }, modifier = Modifier.testTag("tv-show-now")) {
                    Icon(Icons.Filled.Tv, null); Spacer(Modifier.width(6.dp)); Text("Show now")
                }
                if (!photo.prep) {
                    FilledTonalButton(
                        onClick = { vm.editPhoto(photo, caption, album); onDismiss() },
                        enabled = caption != photo.caption || album != albumName,
                        modifier = Modifier.testTag("tv-save-photo"),
                    ) { Text("Save") }
                    TextButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag("tv-delete-photo")) {
                        Icon(Icons.Filled.DeleteOutline, null, tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDeleteDialog("this photo from the TV", toTrash = false, onConfirm = { vm.deletePhoto(photo); onDismiss() }, onDismiss = { confirmDelete = false })
    }
}

/** Type an album name, or tap one of the TV's albums. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumField(value: String, albums: List<String>, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(value, onChange, label = { Text("Album") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("tv-album-field"))
        if (albums.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                albums.forEach { a ->
                    val on = a == value
                    Text(
                        a,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (on) Color(0xFF062B28) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) GuideTeal else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { onChange(if (on) "" else a) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Programs

@Composable
private fun ProgramsPane() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PendingNote("The program editor arrives once the Pi has its lineup endpoints (they're planned, not built yet). You'll pick which shows play on each channel and when, on a guide grid like this.")
        // A preview of the guide grid it will use.
        val rows = listOf(
            listOf("CH", "8:00", "8:30", "9:00"),
            listOf("2", "Cartoons", "Cartoons", "Movie"),
            listOf("5", "Plant cam", "Plant cam", "Plant cam"),
            listOf("7", "Info", "Weather", "Info"),
            listOf("404", "Photos", "Photos", "Photos"),
        )
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(2.dp, Color(0xFF2C47A3), RoundedCornerShape(12.dp))) {
            rows.forEachIndexed { r, row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEachIndexed { c, cell ->
                        Text(
                            cell,
                            color = if (r == 0) Color(0xFF9FB0E8) else if (c == 0) Color.White else GuideYellow,
                            fontWeight = if (c == 0) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp,
                            modifier = Modifier
                                .weight(if (c == 0) 0.7f else 1f)
                                .background(if (r == 0) GuideNavyDeep else if (c == 0) Color(0xFF1C2F73) else GuideNavy)
                                .border(0.5.dp, Color(0xFF2C47A3))
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Paint

/** Paintings for the TV: the same Paint tool as the Sketch board, on a 4:3 canvas. */
@Composable
private fun PaintPane(ideasVm: IdeasViewModel, onOpen: () -> Unit) {
    val ideas by ideasVm.ideas.collectAsStateWithLifecycle()
    val paintings = remember(ideas) {
        ideas.filter { it.kind == IdeaKind.SKETCH }.mapNotNull { i -> StudioJson.pad(i.content).paint?.let { i to it } }
    }
    val context = LocalContext.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onOpen(); ideasVm.createPaint(TV_PAINT_W, TV_PAINT_H) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(TAG_TV_NEW_PAINTING),
                ) {
                    Icon(Icons.Filled.Brush, null); Spacer(Modifier.width(8.dp)); Text("New TV painting (4:3)")
                }
                Text(
                    "Paint, then tap the TV button at the top to send it to the slideshow. Your paintings from the Sketch board show here too.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(paintings, key = { it.first.id }) { (idea, ref) ->
            Column(
                Modifier.clip(RoundedCornerShape(10.dp)).clickable { onOpen(); ideasVm.openIdea(idea.id) }.testTag("tv-painting-${idea.id}"),
            ) {
                val image by produceState<ImageBitmap?>(null, ref.file, ref.rev) {
                    value = withContext(Dispatchers.IO) { loadImage(context, ref.file) }
                }
                Box(Modifier.fillMaxWidth().aspectRatio(TV_ASPECT).clip(RoundedCornerShape(10.dp)).background(Color(ref.bg.toInt()))) {
                    image?.let { Image(it, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
                }
                Text(
                    idea.title.ifBlank { "Painting" },
                    style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(4.dp),
                )
            }
        }
    }
}

/** The caption step of Send to TV, opened from the Paint title bar. */
@Composable
internal fun SendToTvDialog(title: String, albums: List<String>, onSend: (caption: String, album: String, showNow: Boolean) -> Unit, onDismiss: () -> Unit) {
    var caption by rememberSaveable { mutableStateOf(title.take(CAPTION_MAX)) }
    var album by rememberSaveable { mutableStateOf(albums.firstOrNull() ?: FishTvViewModel.DEFAULT_ALBUM) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Tv, null) },
        title = { Text("Send to the TV") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Adds this painting to the Channel 404 slideshow.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(caption, { caption = it.take(CAPTION_MAX) }, label = { Text("Caption") }, singleLine = true, modifier = Modifier.testTag("tv-send-caption"))
                AlbumField(album, albums) { album = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onSend(caption, album, true) }, modifier = Modifier.testTag("tv-send-show")) { Text("Send & show now") }
        },
        dismissButton = {
            TextButton(onClick = { onDismiss(); onSend(caption, album, false) }, modifier = Modifier.testTag("tv-send")) { Text("Just add") }
        },
    )
}

/** A painting as the TV wants it: letterboxed to 4:3 on its background, at the Pi's picture and thumb sizes. */
internal fun paintingForTv(px: IntArray, w: Int, h: Int, bg: Int): PhotoUpload {
    val src = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    val outW: Int
    val outH: Int
    if (w.toFloat() / h > TV_ASPECT) { outW = w; outH = (w / TV_ASPECT).toInt() } else { outH = h; outW = (h * TV_ASPECT).toInt() }
    val boxed = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(boxed).apply {
        drawColor(bg or 0xFF000000.toInt())
        drawBitmap(src, ((outW - w) / 2).toFloat(), ((outH - h) / 2).toFloat(), null)
    }
    // Paintings are pixel art: scale without smoothing so edges stay crisp.
    val pic = Bitmap.createScaledBitmap(boxed, TV_PIC_W, TV_PIC_H, false)
    val thumb = Bitmap.createScaledBitmap(boxed, TV_THUMB_W, TV_THUMB_H, true)
    val (ow, oh) = Crop4x3.origSize(outW, outH)
    val orig = if (ow == outW) boxed else Bitmap.createScaledBitmap(boxed, ow, oh, true)
    return PhotoUpload(jpeg(pic), jpeg(thumb), jpeg(orig), TvCrop())
}

/** A JPEG at the quality the Pi asks for. */
internal fun jpeg(b: Bitmap, quality: Int = 88): ByteArray =
    ByteArrayOutputStream().use { b.compress(Bitmap.CompressFormat.JPEG, quality, it); it.toByteArray() }

// ---------------------------------------------------------------- Images from the TV

private object TvImages {
    val cache = LruCache<String, ImageBitmap>(60)
}

/** A photo from the Pi, loaded over Wi-Fi and kept in memory while the app runs. */
@Composable
private fun TvImage(url: String, modifier: Modifier, fit: Boolean = false, alpha: Float = 1f) {
    val image by produceState<ImageBitmap?>(TvImages.cache.get(url), url) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = URL(url).openConnection() as HttpURLConnection
                    conn.connectTimeout = 5000
                    conn.readTimeout = 10000
                    try { conn.inputStream.use { BitmapFactory.decodeStream(it) }?.asImageBitmap() } finally { conn.disconnect() }
                }.getOrNull()
            }?.also { TvImages.cache.put(url, it) }
        }
    }
    val img = image
    if (img != null) {
        Image(img, null, contentScale = if (fit) ContentScale.Fit else ContentScale.Crop, alpha = alpha, modifier = modifier)
    } else {
        Box(modifier.background(GuideNavy), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Tv, null, tint = Color.White.copy(alpha = 0.3f))
        }
    }
}
