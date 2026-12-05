package com.boro.notes.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boro.notes.studio.Fabric
import com.boro.notes.tarot.Arcana
import com.boro.notes.tarot.BACK_INKS
import com.boro.notes.tarot.CARD_RATIO
import com.boro.notes.tarot.MAT_CARD_SIZES
import com.boro.notes.tarot.MatCard
import com.boro.notes.tarot.Suit
import com.boro.notes.tarot.TAROT_DECK
import com.boro.notes.tarot.TarotCard
import com.boro.notes.tarot.TarotMat
import com.boro.notes.tarot.YesNo
import com.boro.notes.tarot.nextSlot
import com.boro.notes.tarot.snapTo
import com.boro.notes.tarot.tarotCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

const val TAG_TAROT_MODE_CARDS = "tarotModeCards"
const val TAG_TAROT_MODE_MAT = "tarotModeMat"
const val TAG_TAROT_GRID = "tarotGrid"
const val TAG_TAROT_DETAIL = "tarotDetail"
const val TAG_TAROT_MAT = "tarotMat"
const val TAG_TAROT_DECK = "tarotDeck"
const val TAG_TAROT_INFO = "tarotInfo"
const val TAG_TAROT_LAY = "tarotLayOnMat"

private enum class TarotMode { CARDS, MAT }

/** Deck browser filters: all, the trumps, then each suit. */
private val FILTERS = listOf("All", "Major") + Suit.entries.map { it.label }

private fun filterCards(filter: Int): List<TarotCard> = when (filter) {
    0 -> TAROT_DECK
    1 -> TAROT_DECK.filter { it.arcana == Arcana.MAJOR }
    else -> TAROT_DECK.filter { it.suit == Suit.entries[filter - 2] }
}

/**
 * Tarot: the Rider-Waite-Smith deck as a reference (facts only) and a mat to lay cards on. The cover
 * screen opens on the deck, the inner screen on the mat; the bar switches between them on either.
 */
@Composable
fun TarotScreen(vm: TarotViewModel, wide: Boolean) {
    var mode by rememberSaveable(wide) { mutableStateOf(if (wide) TarotMode.MAT else TarotMode.CARDS) }
    var filter by rememberSaveable { mutableStateOf(0) }
    var detail by rememberSaveable { mutableStateOf<Int?>(null) }
    val mat by vm.mat.collectAsStateWithLifecycle()
    val info by vm.info.collectAsStateWithLifecycle()

    BackHandler(enabled = detail != null && mode == TarotMode.CARDS) { detail = null }
    BackHandler(enabled = info != null && mode == TarotMode.MAT) { vm.showInfo(null) }

    val cards = filterCards(filter)
    val open = detail.takeIf { mode == TarotMode.CARDS }
    // The pager lives here so the bar can show where you are and lay the current card down.
    val pager = key(open == null, filter) {
        rememberPagerState(initialPage = cards.indexOfFirst { it.id == open }.coerceAtLeast(0)) { cards.size }
    }
    val layOut = { id: Int ->
        val slot = nextSlot(mat.placed, 0.16f, 0.3f, startX = 0.14f)
        vm.layOut(id, slot.first, slot.second)
        detail = null
        mode = TarotMode.MAT
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TarotBar(mode, onMode = { mode = it }, mat = mat, vm = vm, wide = wide, onBack = if (open != null) ({ detail = null }) else null) {
            if (open != null) {
                Text(
                    "${pager.currentPage + 1} of ${cards.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                FilledTonalButton(onClick = { cards.getOrNull(pager.currentPage)?.let { layOut(it.id) } }, modifier = Modifier.testTag(TAG_TAROT_LAY)) {
                    Icon(Icons.Filled.Dashboard, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Lay on mat")
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (mode) {
                TarotMode.CARDS -> {
                    if (open == null) {
                        DeckBrowser(cards, filter, onFilter = { filter = it }, onOpen = { detail = it })
                    } else {
                        Column(Modifier.fillMaxSize().testTag(TAG_TAROT_DETAIL)) {
                            HorizontalPager(pager, modifier = Modifier.weight(1f), beyondViewportPageCount = 1) { page ->
                                CardDetail(cards[page], wide = wide, reversed = false)
                            }
                        }
                    }
                }
                TarotMode.MAT -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    // The mat sits inset like a cloth on a table, clear of the gesture bar.
                    CardMat(mat, vm, Modifier.fillMaxSize().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 12.dp))
                    val shown = info
                    if (wide && shown != null) {
                        // The facts float over the mat as a card, so the mat (and the cards on it) never squeeze.
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            tonalElevation = 3.dp,
                            shadowElevation = 12.dp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .navigationBarsPadding()
                                .padding(top = 8.dp, end = 24.dp, bottom = 24.dp)
                                // Wide enough to read (facts are two columns); never more than half the mat.
                                .width(minOf(400.dp, maxOf(340.dp, maxWidth * 0.42f), maxWidth * 0.6f))
                                .fillMaxHeight()
                                .testTag(TAG_TAROT_INFO),
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp)) {
                                    Text("Card facts", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { vm.showInfo(null) }) { Icon(Icons.Filled.Close, "Close") }
                                }
                                CardDetail(tarotCard(shown), wide = false, reversed = mat.find(shown)?.reversed == true, compactArt = true)
                            }
                        }
                    }
                }
            }
            val shown = info
            if (mode == TarotMode.MAT && !wide && shown != null) {
                // On the cover screen the facts cover the mat; Back or X returns to it.
                Surface(Modifier.fillMaxSize().testTag(TAG_TAROT_INFO)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                            IconButton(onClick = { vm.showInfo(null) }) { Icon(Icons.Filled.ArrowBack, "Back to the mat") }
                            Text("Card facts", style = MaterialTheme.typography.titleSmall)
                        }
                        CardDetail(tarotCard(shown), wide = false, reversed = mat.find(shown)?.reversed == true)
                    }
                }
            }
        }
    }
}

/** The bar: a title, the Cards / Mat switch and, on the mat, its tools (one popup each). */
@Composable
private fun TarotBar(
    mode: TarotMode,
    onMode: (TarotMode) -> Unit,
    mat: TarotMat,
    vm: TarotViewModel,
    wide: Boolean = true,
    onBack: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 12.dp, top = 2.dp, bottom = 6.dp).height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back to the deck") }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(
            "Tarot", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 12.dp),
        )
        Row(Modifier.clip(RoundedCornerShape(50)).background(cs.surfaceContainerHigh)) {
            ToolButton(Icons.Filled.GridView, "Cards", TAG_TAROT_MODE_CARDS, selected = mode == TarotMode.CARDS) { onMode(TarotMode.CARDS) }
            ToolButton(Icons.Filled.Dashboard, "Mat", TAG_TAROT_MODE_MAT, selected = mode == TarotMode.MAT) { onMode(TarotMode.MAT) }
        }
        if (mode == TarotMode.MAT) MatQuickActions(mat, vm, labelled = wide)
        Spacer(Modifier.weight(1f))
        trailing()
        if (mode == TarotMode.MAT) MatTools(mat, vm)
    }
}

private val DYE_LONGS: List<Long> get() = PUNCH_COLORS.map { it.toArgb().toLong() and 0xFFFFFFFFL }

/** The most used deck actions sit in the bar itself, one tap each (app-wide rule: no menu for everyday actions). */
@Composable
private fun MatQuickActions(mat: TarotMat, vm: TarotViewModel, labelled: Boolean) {
    val cs = MaterialTheme.colorScheme
    @Composable
    fun Action(icon: ImageVector, label: String, tag: String, enabled: Boolean, onClick: () -> Unit) {
        if (labelled) {
            FilledTonalButton(onClick = onClick, enabled = enabled, contentPadding = PaddingValues(horizontal = 14.dp), modifier = Modifier.padding(start = 8.dp).height(40.dp).testTag(tag)) {
                Icon(icon, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, maxLines = 1)
            }
        } else {
            IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.testTag(tag)) { Icon(icon, label, tint = if (enabled) cs.onSurface else cs.onSurface.copy(alpha = 0.38f)) }
        }
    }
    Spacer(Modifier.width(4.dp))
    Action(Icons.Filled.Shuffle, "Shuffle", "tarotShuffle", enabled = mat.deck.size > 1) { vm.shuffle() }
    Action(Icons.Filled.Refresh, "Gather & shuffle", "tarotGather", enabled = mat.placed.isNotEmpty()) { vm.gather() }
}

@Composable
private fun MatTools(mat: TarotMat, vm: TarotViewModel) {
    ToolPopup(Icons.Filled.Settings, "Settings", "tarotSettingsTool", accent = Color(0xFF2D7C7A)) { close ->
        Text(
            "${mat.deck.size} in the deck · ${mat.placed.size} on the mat",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        )
        PopupSection("Card size") {
            SizeDots(MAT_CARD_SIZES.map { it.first to it.second / 6f }, mat.cardWidth / 6f, MaterialTheme.colorScheme.primary, "tarotSize") { w ->
                vm.change { it.copy(cardWidth = w * 6f) }
            }
        }
        ToggleRow("Reversals", "Shuffling turns some cards upside down", mat.reversals, "tarotReversals") { on -> vm.change { it.copy(reversals = on) } }
        ToggleRow("Deal face up", "Otherwise cards land face down; tap one to turn it", mat.dealFaceUp, "tarotFaceUp") { on -> vm.change { it.copy(dealFaceUp = on) } }
        ToggleRow("Snap to grid", "Cards line up on a quarter-card grid when dropped", mat.snap, "tarotSnap") { on -> vm.change { it.copy(snap = on) } }
        ActionRow(Icons.Filled.Visibility, "Turn all face up", "tarotAllUp", enabled = mat.placed.isNotEmpty()) { vm.flipAll(true); close() }
        ActionRow(Icons.Filled.VisibilityOff, "Turn all face down", "tarotAllDown", enabled = mat.placed.isNotEmpty()) { vm.flipAll(false); close() }
    }
    ToolPopup(Icons.Filled.Palette, "Mat", "tarotMatTool", accent = Color(0xFFC08A1E)) {
        PopupSection("Cloth") {
            ColourDots(DYE_LONGS, DYE_LONGS.getOrNull(mat.cloth), "tarotCloth") { c -> vm.change { it.copy(cloth = DYE_LONGS.indexOf(c).coerceAtLeast(0)) } }
        }
        PopupSection("Pattern") {
            ChoiceChips(listOf("Felt", "Sashiko", "Plain"), mat.pattern, "tarotPattern") { p -> vm.change { it.copy(pattern = p) } }
        }
        PopupSection("Card backs") {
            ChoiceChips(BACK_INKS + "Dyed sashiko", if (mat.backArt in BACK_INKS.indices) mat.backArt else BACK_INKS.size, "tarotBackStyle") { i ->
                vm.change { it.copy(backArt = if (i < BACK_INKS.size) i else -1) }
            }
            if (mat.backArt !in BACK_INKS.indices) {
                ColourDots(DYE_LONGS, DYE_LONGS.getOrNull(mat.back), "tarotBack") { c -> vm.change { it.copy(back = DYE_LONGS.indexOf(c).coerceAtLeast(0)) } }
            }
        }
    }
}

// ---- Deck browser (cover screen) ----

@Composable
private fun DeckBrowser(cards: List<TarotCard>, filter: Int, onFilter: (Int) -> Unit, onOpen: (Int) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FILTERS.forEachIndexed { i, f ->
                FilterChip(selected = i == filter, onClick = { onFilter(i) }, label = { Text(f) }, modifier = Modifier.testTag("tarotFilter-$i"))
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize().navigationBarsPadding().testTag(TAG_TAROT_GRID),
        ) {
            itemsIndexed(cards, key = { _, c -> c.id }) { _, c ->
                Column(
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable { onOpen(c.id) }.testTag("tarotCard-${c.id}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TarotFace(c, Modifier.fillMaxWidth().padding(2.dp).shadow(5.dp, CARD_SHAPE))
                    Text(
                        c.name, style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

/**
 * A card and its facts. Tapping the art turns it upside down to look at it reversed, which also
 * puts the reversed keywords first.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardDetail(card: TarotCard, wide: Boolean, reversed: Boolean, compactArt: Boolean = false) {
    var upsideDown by remember(card.id, reversed) { mutableStateOf(reversed) }
    // Tapping turns the card over end to end, like picking it up.
    val turn by animateFloatAsState(if (upsideDown) 180f else 0f, tween(420, easing = FastOutSlowInEasing), label = "turn")
    val art = @Composable { modifier: Modifier ->
        TarotFace(
            card,
            modifier
                .graphicsLayer { rotationZ = turn }
                .shadow(14.dp, CARD_SHAPE)
                .clickable(onClickLabel = "View reversed") { upsideDown = !upsideDown },
        )
    }
    val facts = @Composable { modifier: Modifier -> CardFacts(card, upsideDown, modifier) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Side by side only when the facts still get a comfortable column; the art never takes more
        // than about two fifths of the width. Otherwise the art sits above the facts.
        val artW = minOf((maxHeight - 32.dp) / CARD_RATIO, maxWidth * 0.42f, 460.dp)
        if (wide && maxWidth - artW >= 380.dp && maxWidth > maxHeight * 0.9f) {
            Row(
                Modifier.fillMaxSize().navigationBarsPadding().padding(start = 32.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(40.dp),
            ) {
                Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) { art(Modifier.width(artW - 24.dp)) }
                facts(Modifier.weight(1f).widthIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(top = 8.dp))
            }
        } else {
            val artH = when {
                compactArt -> 220.dp
                wide -> minOf(maxHeight * 0.5f, 520.dp)
                else -> 340.dp
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()
                    .padding(horizontal = if (wide) 40.dp else 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) { art(Modifier.height(artH)) }
                Spacer(Modifier.height(20.dp))
                facts(Modifier.fillMaxWidth().widthIn(max = 680.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardFacts(card: TarotCard, reversed: Boolean, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(card.name, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
        Text(
            when {
                card.arcana == Arcana.MAJOR -> "Major Arcana · Trump ${card.numeral}"
                card.isCourt -> "Minor Arcana · ${card.suit!!.label} · Court card"
                else -> "Minor Arcana · ${card.suit!!.label} · ${card.numeral}"
            },
            style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, letterSpacing = 1.2.sp,
        )
        if (reversed) Text("Shown reversed", style = MaterialTheme.typography.labelMedium, color = cs.tertiary)
        Spacer(Modifier.height(16.dp))
        // The facts sit on one soft panel, each row ruled off like a reference card.
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainerLow)
                .border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = 8.dp),
        ) {
        YesNoBadge(card.yesNo)
        card.suit?.let { FactRow("Suit", "${it.label} (also ${it.also})") }
        FactRow("Element", card.element)
        card.astrology?.let {
            FactRow(
                when {
                    card.arcana == Arcana.MAJOR -> "Planet / sign"
                    card.number == 1 -> "Astrology"
                    card.isCourt -> "Zodiac span"
                    else -> "Decan"
                },
                it,
            )
        }
        card.hebrew?.let { FactRow("Hebrew letter", it) }
        FactRow("Tree of Life", card.tree)
        card.numerology?.let { FactRow("Numerology", it) }
        }
        Spacer(Modifier.height(16.dp))
        val upright = @Composable { KeywordBlock("Upright", card.upright, active = !reversed) }
        val rev = @Composable { KeywordBlock("Reversed", card.reversed, active = reversed) }
        if (reversed) { rev(); upright() } else { upright(); rev() }
        Spacer(Modifier.height(12.dp))
        Text(
            "Attributions follow the Golden Dawn system the deck was drawn under; keywords follow A. E. Waite's Pictorial Key (1910). Yes / no is a common reading convention, not part of the deck.",
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun YesNoBadge(yn: YesNo) {
    val colour = when (yn) {
        YesNo.YES -> Color(0xFF5E8259)
        YesNo.NO -> Color(0xFF9C3D35)
        YesNo.MAYBE -> Color(0xFFC08A1E)
    }
    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Yes / No", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(132.dp))
        Text(
            yn.label, color = Color.White, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(colour).padding(horizontal = 14.dp, vertical = 4.dp).testTag("tarotYesNo"),
        )
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(132.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeywordBlock(title: String, words: List<String>, active: Boolean) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = if (active) cs.primary else cs.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            words.forEach { w ->
                Text(
                    w, style = MaterialTheme.typography.bodyMedium,
                    color = if (active) cs.onPrimaryContainer else cs.onSurfaceVariant,
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(if (active) cs.primaryContainer else cs.surfaceContainerHigh)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

// ---- Card art ----

/** Loads the 1909 scans from the app's assets, keeping recently used ones in memory. */
private object TarotArt {
    private val cache = object : LruCache<Int, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: ImageBitmap) = value.width * value.height * 2
    }
    private val missing = mutableSetOf<Int>()

    fun cached(id: Int): ImageBitmap? = cache.get(id)

    suspend fun load(context: Context, card: TarotCard): ImageBitmap? = load(context, card.id, card.art)

    suspend fun load(context: Context, key: Int, path: String): ImageBitmap? {
        cache.get(key)?.let { return it }
        if (key in missing) return null
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(path).use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inPreferredConfig = android.graphics.Bitmap.Config.RGB_565 })
                }
            }.getOrNull()
        }
        return if (bitmap == null) { missing += key; null } else bitmap.asImageBitmap().also { cache.put(key, it) }
    }
}


@Composable
private fun rememberTarotArt(card: TarotCard): ImageBitmap? {
    val context = LocalContext.current
    var art by remember(card.id) { mutableStateOf(TarotArt.cached(card.id)) }
    LaunchedEffect(card.id) { if (art == null) art = TarotArt.load(context, card) }
    return art
}

private val CARD_SHAPE = RoundedCornerShape(6.dp)
private val MAT_SHAPE = RoundedCornerShape(22.dp)
private val CARD_PAPER = Color(0xFFF4ECD8)
private val CARD_INK = Color(0xFF2B2622)

/** A card's face: the 1909 scan, or a drawn stand-in (numeral, suit sign, name) while art is missing. */
@Composable
fun TarotFace(card: TarotCard, modifier: Modifier = Modifier, reversed: Boolean = false) {
    val art = rememberTarotArt(card)
    Box(
        modifier
            .aspectRatio(1f / CARD_RATIO)
            .graphicsLayer { rotationZ = if (reversed) 180f else 0f }
            .clip(CARD_SHAPE)
            .background(CARD_PAPER)
            .border(1.dp, CARD_INK.copy(alpha = 0.35f), CARD_SHAPE),
    ) {
        if (art != null) {
            Image(art, card.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp)) {
                val small = maxWidth < 90.dp
                Column(Modifier.fillMaxSize().border(1.dp, CARD_INK.copy(alpha = 0.5f)), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        card.numeral.ifEmpty { card.name.substringBefore(" ") },
                        color = CARD_INK, fontFamily = FontFamily.Serif, fontSize = if (small) 10.sp else 15.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            card.suit?.symbol ?: "✦",
                            color = CARD_INK.copy(alpha = 0.75f), fontSize = if (small) 22.sp else 44.sp,
                        )
                    }
                    Text(
                        card.name.uppercase(), color = CARD_INK, fontFamily = FontFamily.Serif,
                        fontSize = if (small) 7.sp else 11.sp, textAlign = TextAlign.Center, maxLines = 2, lineHeight = if (small) 8.sp else 13.sp,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

/** A card back: the 1909 rose-and-lily scan in ink [art] ([BACK_INKS]), or (art -1) a dyed cloth with white sashiko crosses and a centre diamond. */
@Composable
fun TarotBack(colour: Color, modifier: Modifier = Modifier, art: Int = -1) {
    if (art in BACK_INKS.indices) {
        val context = LocalContext.current
        val key = -1 - art
        var scan by remember(art) { mutableStateOf(TarotArt.cached(key)) }
        LaunchedEffect(art) { if (scan == null) scan = TarotArt.load(context, key, "tarot/back$art.jpg") }
        val a = scan
        if (a != null) {
            Image(a, null, modifier.aspectRatio(1f / CARD_RATIO).clip(CARD_SHAPE), contentScale = ContentScale.FillBounds)
            return
        }
    }
    Canvas(modifier.aspectRatio(1f / CARD_RATIO).clip(CARD_SHAPE)) { drawBack(colour) }
}

private fun DrawScope.drawBack(colour: Color) {
    val thread = Color(0xFFF4ECD8)
    val u = size.width / 12f
    drawRect(colour)
    val inset = u * 0.7f
    drawRect(thread.copy(alpha = 0.8f), topLeft = Offset(inset, inset), size = Size(size.width - 2 * inset, size.height - 2 * inset), style = Stroke(u * 0.18f))
    // Jujizashi: small crosses on a grid, the stitches broken like hand sewing.
    val step = u * 1.6f
    var y = inset + step
    var row = 0
    while (y < size.height - inset - step / 2) {
        var x = inset + step * (if (row % 2 == 0) 1f else 1.5f)
        while (x < size.width - inset - step / 2) {
            val a = step * 0.28f
            drawLine(thread.copy(alpha = 0.45f), Offset(x - a, y), Offset(x + a, y), strokeWidth = u * 0.14f)
            drawLine(thread.copy(alpha = 0.45f), Offset(x, y - a), Offset(x, y + a), strokeWidth = u * 0.14f)
            x += step
        }
        y += step
        row++
    }
    val cx = size.width / 2
    val cy = size.height / 2
    val d = Path().apply {
        moveTo(cx, cy - u * 2.6f); lineTo(cx + u * 2f, cy); lineTo(cx, cy + u * 2.6f); lineTo(cx - u * 2f, cy); close()
    }
    drawPath(d, colour)
    drawPath(d, thread.copy(alpha = 0.9f), style = Stroke(u * 0.2f))
    drawCircle(thread.copy(alpha = 0.9f), u * 0.45f, Offset(cx, cy))
}

// ---- The mat ----

private fun DrawScope.drawCloth(colour: Color, pattern: Int, density: Float) {
    when (pattern) {
        0 -> fillFabric(Path().apply { addRect(androidx.compose.ui.geometry.Rect(Offset.Zero, size)) }, Fabric("Mat", colour.toArgb().toLong() and 0xFFFFFFFFL), density * 1.4f)
        1 -> {
            drawRect(colour)
            val thread = Color.White.copy(alpha = 0.16f)
            val step = 34f * density
            val a = 5f * density
            var y = step / 2
            var row = 0
            while (y < size.height) {
                var x = if (row % 2 == 0) step / 2 else step
                while (x < size.width) {
                    drawLine(thread, Offset(x - a, y), Offset(x + a, y), strokeWidth = 1.6f * density)
                    drawLine(thread, Offset(x, y - a), Offset(x, y + a), strokeWidth = 1.6f * density)
                    x += step
                }
                y += step
                row++
            }
        }
        else -> drawRect(colour)
    }
}

/**
 * The mat: the deck sits at the left; tap it to deal the next card into the next free spot, or drag
 * a card off it and drop it anywhere. Cards on the mat: drag to move, tap to turn over, double-tap
 * to reverse, long-press for the card menu. Dropping a card on the deck puts it back.
 */
@Composable
private fun CardMat(mat: TarotMat, vm: TarotViewModel, modifier: Modifier) {
    val density = LocalDensity.current
    val cloth = PUNCH_COLORS[mat.cloth.mod(PUNCH_COLORS.size)]
    val back = PUNCH_COLORS[mat.back.mod(PUNCH_COLORS.size)]
    val backArt = mat.backArt
    BoxWithConstraints(
        // No clip here: only the cloth is rounded, so touches on the cards never go through a clip path.
        modifier.testTag(TAG_TAROT_MAT),
    ) {
        val d = density.density
        val matW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val matH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        // Card size follows the mat: the size setting is a share of the mat's short side, so cards
        // look the same in both orientations and about three rows always fit; a few always fit across.
        val share = when {
            mat.cardWidth <= 80f -> 0.22f
            mat.cardWidth <= 110f -> 0.28f
            else -> 0.35f
        }
        val cardW: Dp = minOf(minOf(maxWidth, maxHeight) * share / CARD_RATIO, maxWidth / 4.4f, (maxHeight - 24.dp) / CARD_RATIO)
        val cardH: Dp = cardW * CARD_RATIO
        val cw = with(density) { cardW.toPx() }
        val ch = with(density) { cardH.toPx() }
        val gap = with(density) { 18.dp.toPx() }
        val deckCx = gap + cw / 2
        val deckCy = gap + ch / 2
        val startX = (cw + gap * 2) / matW
        // Rows sit level with the deck: the top row's cards share its top edge.
        val startY = gap / 2 / matH
        val current by rememberUpdatedState(mat)

        Canvas(Modifier.fillMaxSize().shadow(6.dp, MAT_SHAPE).clip(MAT_SHAPE)) {
            drawCloth(cloth, mat.pattern, d)
            // Light falls on the middle of the cloth; the edges sink a little.
            drawRect(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.06f), Color.Transparent, Color.Black.copy(alpha = 0.28f)),
                    center = Offset(size.width / 2, size.height * 0.45f),
                    radius = maxOf(size.width, size.height) * 0.75f,
                ),
            )
            // A running stitch around the edge, like a hemmed cloth.
            val inset = 9f * d
            drawRoundRect(
                Color.White.copy(alpha = 0.22f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - 2 * inset, size.height - 2 * inset),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f * d),
                style = Stroke(1.4f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f * d, 6f * d))),
            )
        }

        /** Where a card dropped with its centre at [cx], [cy] px ends up: snapped, and kept whole on the mat. */
        fun place(cx: Float, cy: Float, turned: Boolean = false): Pair<Float, Float> {
            var x = cx / matW
            var y = cy / matH
            val halfW = (if (turned) ch else cw) / 2 / matW
            val halfH = (if (turned) cw else ch) / 2 / matH
            if (current.snap) {
                // A quarter-card grid lined up with the dealing slots; it reaches every edge
                // (the left edge too, beside the deck), it just doesn't let a card hang off.
                val step = (cw + gap) / 4f / matW
                x = snapTo(x - startX, step, lo = -startX, hi = 1f - startX) + startX
                y = snapTo(y - startY, (ch + gap) / 4f / matH, lo = -startY, hi = 1f - startY) + startY
            }
            return x.coerceIn(halfW, 1f - halfW) to y.coerceIn(halfH, 1f - halfH)
        }
        /** Where a saved card shows on this mat: kept whole on the cloth and off the deck, even after a
         *  turn or a size change has moved the edges since it was put down. */
        fun fit(fx: Float, fy: Float, turned: Boolean): Offset {
            val hw = (if (turned) ch else cw) / 2
            val hh = (if (turned) cw else ch) / 2
            var x = (fx * matW).coerceIn(hw, maxOf(hw, matW - hw))
            val y = (fy * matH).coerceIn(hh, maxOf(hh, matH - hh))
            // Overlapping the deck's corner: slide right, beside it.
            if (x - hw < gap + cw + gap / 2 && y - hh < gap + ch) x = maxOf(x, gap * 2 + cw + hw).coerceAtMost(maxOf(hw, matW - hw))
            return Offset(x, y)
        }
        fun overDeck(cx: Float, cy: Float) = kotlin.math.abs(cx - deckCx) < cw * 0.6f && kotlin.math.abs(cy - deckCy) < ch * 0.6f

        // The deck: a short stack of backs with the count.
        var pileDrag by remember { mutableStateOf(Offset.Zero) }
        // A card tapped off the deck glides from the deck to its spot.
        var dealt by remember { mutableStateOf<Int?>(null) }
        var pulling by remember { mutableStateOf(false) }
        Box(
            Modifier
                .offset { IntOffset(gap.roundToInt(), gap.roundToInt()) }
                .size(cardW, cardH)
                .testTag(TAG_TAROT_DECK)
                .pointerInput(Unit) {
                    dragAfterSlop(
                        onStart = { pileDrag = Offset.Zero; pulling = current.deck.isNotEmpty() },
                        onEnd = {
                            val o = pileDrag
                            val was = pulling
                            pulling = false
                            pileDrag = Offset.Zero
                            if (was && !overDeck(deckCx + o.x, deckCy + o.y)) {
                                val (x, y) = place(deckCx + o.x, deckCy + o.y)
                                vm.draw(x, y)
                            }
                        },
                        onDrag = { amount -> pileDrag += amount },
                    )
                }
                .clickable(enabled = mat.deck.isNotEmpty(), onClickLabel = "Deal a card") {
                    val m = current
                    val slot = nextSlot(m.placed, (cw + gap) / matW, (ch + gap) / matH, startX, startY)
                    dealt = m.deck.lastOrNull()
                    vm.draw(slot.first, slot.second)
                },
        ) {
            if (mat.deck.isEmpty()) {
                Box(
                    Modifier.fillMaxSize().border(1.5.dp, Color.White.copy(alpha = 0.5f), CARD_SHAPE),
                    contentAlignment = Alignment.Center,
                ) { Text("Empty", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall) }
            } else {
                val layers = minOf(3, mat.deck.size)
                for (i in layers - 1 downTo 0) {
                    TarotBack(back, art = backArt, modifier = Modifier.fillMaxSize().offset(x = (i * 2).dp, y = (i * 2).dp).shadow(if (i == 0) 3.dp else 0.dp, CARD_SHAPE))
                }
                Text(
                    "${mat.deck.size}", color = Color.White, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }

        mat.placed.forEachIndexed { z, c ->
            key(c.card) {
                MatCardView(
                    c, back, backArt, cardW, cardH,
                    centre = fit(c.x, c.y, c.turned),
                    from = if (c.card == dealt) Offset(deckCx, deckCy) else null,
                    z = z,
                    onDrop = drop@{ delta ->
                        val latest = current.find(c.card) ?: return@drop false
                        val shown = fit(latest.x, latest.y, latest.turned)
                        val cx = shown.x + delta.x
                        val cy = shown.y + delta.y
                        if (overDeck(cx, cy)) { vm.returnToDeck(c.card); true } else {
                            val (x, y) = place(cx, cy, latest.turned)
                            val moved = fit(x, y, latest.turned) != shown
                            vm.move(c.card, x, y)
                            moved
                        }
                    },
                    onRaise = { vm.raise(c.card) },
                    onFlip = { vm.flip(c.card) },
                    onReverse = { vm.reverse(c.card) },
                    onTurn = { vm.turn(c.card) },
                    onInfo = { vm.showInfo(c.card) },
                    onReturn = { vm.returnToDeck(c.card) },
                )
            }
        }

        // The card being pulled off the deck follows the finger until it's dropped.
        if (pulling) {
            val top = mat.deck.lastOrNull()
            if (top != null) {
                Box(
                    Modifier
                        .offset { IntOffset((deckCx + pileDrag.x - cw / 2).roundToInt(), (deckCy + pileDrag.y - ch / 2).roundToInt()) }
                        .size(cardW, cardH)
                        .zIndex(1000f)
                        .shadow(10.dp, CARD_SHAPE),
                ) {
                    if (mat.dealFaceUp) TarotFace(tarotCard(top), Modifier.fillMaxSize(), reversed = top in mat.upsideDown)
                    else TarotBack(back, art = backArt, modifier = Modifier.fillMaxSize())
                }
            }
        }

        if (mat.placed.isEmpty()) {
            Column(Modifier.align(Alignment.Center).padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("✦", color = Color.White.copy(alpha = 0.45f), fontSize = 22.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Tap the deck to deal, or drag a card out.",
                    color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Serif, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Tap a card to turn it · double-tap to reverse · hold for more",
                    color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MatCardView(
    c: MatCard,
    back: Color,
    backArt: Int,
    cardW: Dp,
    cardH: Dp,
    centre: Offset,
    /** Where a freshly dealt card starts (the deck), so it glides out instead of appearing. */
    from: Offset?,
    z: Int,
    /** Drops the card [delta] px from where it lay; true if that moved it (or put it back). */
    onDrop: (Offset) -> Boolean,
    onRaise: () -> Unit,
    onFlip: () -> Unit,
    onReverse: () -> Unit,
    onTurn: () -> Unit,
    onInfo: () -> Unit,
    onReturn: () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    // Where the card is drawn. It follows [centre], gliding there after a deal or a drop instead
    // of jumping; the finger offset [drag] is added on top while dragging. Both are read only in
    // the layout/draw lambdas, so moving never recomposes the card.
    val pos = remember { Animatable(from ?: centre, Offset.VectorConverter) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val drop by rememberUpdatedState(onDrop)
    val flip by rememberUpdatedState(onFlip)
    val reverse by rememberUpdatedState(onReverse)
    val target by rememberUpdatedState(centre)
    val glide = spring<Offset>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
    LaunchedEffect(centre) {
        // Fold in the finger offset so the card doesn't jump, then settle into the new spot.
        if (drag != Offset.Zero) { pos.snapTo(pos.value + drag); drag = Offset.Zero }
        pos.animateTo(centre, glide)
    }
    val cw = with(density) { cardW.toPx() }
    val ch = with(density) { cardH.toPx() }
    val rotation = (if (c.reversed) 180f else 0f) + (if (c.turned) 90f else 0f)
    // Turning a card over spins it on its long axis; past halfway the other side shows.
    val flipAngle by animateFloatAsState(if (c.faceUp) 180f else 0f, tween(380, easing = FastOutSlowInEasing), label = "flip")
    val turnAngle by animateFloatAsState(rotation, tween(320, easing = FastOutSlowInEasing), label = "turn")
    val lift by animateFloatAsState(if (dragging) 1f else 0f, tween(140), label = "lift")
    // Touch is handled on a plain, untransformed box (sideways when the card is laid across), so
    // finger movement is always in screen terms; only the inner box spins, flips and lifts.
    val boxW = if (c.turned) cardH else cardW
    val boxH = if (c.turned) cardW else cardH
    val bw = if (c.turned) ch else cw
    val bh = if (c.turned) cw else ch
    Box(
        Modifier
            .offset {
                val p = pos.value + drag
                IntOffset((p.x - bw / 2).roundToInt(), (p.y - bh / 2).roundToInt())
            }
            .size(boxW, boxH)
            .zIndex(if (dragging) 999f else z.toFloat())
            .testTag("matCard-${c.card}")
            .pointerInput(c.card) {
                dragAfterSlop(
                    onStart = { scope.launch { pos.stop() }; drag = Offset.Zero; dragging = true },
                    onEnd = {
                        dragging = false
                        if (!drop(drag)) {
                            // Dropped where it was (or nowhere new): ease back.
                            scope.launch { pos.snapTo(pos.value + drag); drag = Offset.Zero; pos.animateTo(target, glide) }
                        }
                    },
                    onDrag = { amount -> drag += amount },
                )
            }
            .combinedClickable(
                onClickLabel = "Turn over",
                onLongClickLabel = "Card menu",
                onLongClick = { menu = true },
                onDoubleClick = { reverse() },
                onClick = { flip() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .requiredSize(cardW, cardH)
                .graphicsLayer {
                    rotationZ = turnAngle
                    rotationY = flipAngle
                    cameraDistance = 14f * density.density
                    val s = 1f + 0.05f * lift
                    scaleX = s
                    scaleY = s
                    shadowElevation = (3f + 13f * lift) * density.density
                    shape = CARD_SHAPE
                    clip = false
                },
        ) {
            // The face is drawn mirrored so it reads the right way once the card has flipped over.
            if (flipAngle > 90f) {
                TarotFace(tarotCard(c.card), Modifier.fillMaxSize().graphicsLayer { rotationY = 180f })
            } else {
                TarotBack(back, art = backArt, modifier = Modifier.fillMaxSize())
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            Text(
                if (c.faceUp) tarotCard(c.card).name + if (c.reversed) " (reversed)" else "" else "Face-down card",
                style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            ActionRow(Icons.Filled.Flip, if (c.faceUp) "Turn face down" else "Turn face up", "matFlip") { onFlip(); menu = false }
            ActionRow(Icons.Filled.SwapVert, if (c.reversed) "Set upright" else "Reverse", "matReverse") { onReverse(); menu = false }
            ActionRow(Icons.Filled.RotateRight, if (c.turned) "Straighten" else "Lay sideways (crossing)", "matTurn") { onTurn(); menu = false }
            ActionRow(Icons.Filled.Info, "Card facts", "matInfo", enabled = c.faceUp) { onInfo(); menu = false }
            ActionRow(Icons.Filled.Undo, "Back to the deck", "matReturn") { onReturn(); menu = false }
        }
    }
}


/**
 * Drags that leave taps alone: nothing is consumed until the finger passes the touch slop, so a
 * clickable on the same element still gets taps, double taps and long presses. Once dragging, moves
 * are consumed, which cancels the pending click.
 */
private suspend fun PointerInputScope.dragAfterSlop(onStart: () -> Unit, onDrag: (Offset) -> Unit, onEnd: () -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var dragging = false
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            if (!dragging && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                dragging = true
                onStart()
                // Catch up with the finger: the card starts moving from where it was pressed.
                onDrag(change.position - down.position)
                change.consume()
                continue
            }
            if (dragging) {
                // positionChange() is measured in the element's current place, so it stays right
                // while the element itself moves under the finger.
                onDrag(change.positionChange())
                change.consume()
            }
        }
        if (dragging) onEnd()
    }
}
