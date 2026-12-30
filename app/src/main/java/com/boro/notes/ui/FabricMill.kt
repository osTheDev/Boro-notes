package com.boro.notes.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boro.notes.garment.Fit
import com.boro.notes.garment.GarmentKind
import com.boro.notes.garment.Garments
import com.boro.notes.studio.Base
import com.boro.notes.studio.Harmony
import com.boro.notes.studio.Loom
import com.boro.notes.studio.Motif
import com.boro.notes.studio.Patching
import com.boro.notes.studio.SASHIKO_THREADS
import com.boro.notes.studio.Stitch
import com.boro.notes.studio.Swatch
import com.boro.notes.studio.cloth
import com.boro.notes.studio.hex
import com.boro.notes.studio.weaves

const val TAG_MILL = "fabricMill"

/**
 * The fabric mill: a big cut swatch of procedurally generated cloth. Shuffle (or shake the phone,
 * or tap the swatch) for a new one; lock the base, pattern or colours to keep them. Keep the ones
 * you like in the swatch book, which shows in every Fill popup, or send one straight to the open
 * design's Fill tool.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FabricMill(vm: DesignsViewModel) {
    val state by vm.mill.collectAsStateWithLifecycle()
    val m = state ?: return
    val book by vm.swatches.collectAsStateWithLifecycle()
    val designOpen = vm.garment.collectAsStateWithLifecycle().value != null
    val profile = vm.profiles.collectAsStateWithLifecycle().value.firstOrNull()
    val cs = MaterialTheme.colorScheme
    val desk = rememberDesk()
    val s = m.current
    val kept = s.id.isNotEmpty() && book.any { it.id == s.id }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("mill", Context.MODE_PRIVATE) }
    var shake by remember { mutableStateOf(prefs.getBoolean("shake", true)) }
    var deleting by remember { mutableStateOf<Swatch?>(null) }
    ShakeToShuffle(shake) { vm.shuffle() }

    Surface(Modifier.fillMaxSize().testTag(TAG_MILL), color = Color.Transparent) {
        Column(Modifier.fillMaxSize().deskPaper(desk).statusBarsPadding().navigationBarsPadding()) {
            // Top bar: the actions you use every roll sit right here; the rest is under the cog.
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = vm::closeMill, modifier = Modifier.testTag(TAG_BACK)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = desk.onCard) }
                Column(Modifier.weight(1f)) {
                    Text("Fabric mill", style = MaterialTheme.typography.titleLarge, color = desk.onCard)
                    Text(
                        listOfNotNull(s.weave.label, s.motif.label, s.sashiko.takeIf { it != Stitch.NONE }?.label, s.patches.takeIf { it != Patching.NONE }?.let { "patched" }, s.harmony.label).joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                        color = desk.onCardMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledIconButton(onClick = vm::shuffle, modifier = Modifier.testTag("mill-shuffle")) { Icon(Icons.Filled.Casino, "Shuffle") }
                IconButton(
                    onClick = { if (kept) deleting = s else vm.keepSwatch(s) },
                    modifier = Modifier.testTag("mill-keep"),
                ) { Icon(if (kept) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, if (kept) "In your swatch book" else "Keep in swatch book", tint = if (kept) cs.primary else desk.onCard) }
                if (designOpen) {
                    IconButton(onClick = { vm.fillWith(s) }, modifier = Modifier.testTag("mill-fill")) { Icon(Icons.Filled.FormatColorFill, "Fill a panel with it", tint = desk.onCard) }
                }
                CompositionLocalProvider(LocalContentColor provides desk.onCard) {
                    ToolPopup(Icons.Filled.Settings, "Mill settings", "mill-settings") { _ ->
                        ToggleRow("Shake to shuffle", "Give the phone a shake for a new fabric", shake, "mill-shake") { shake = it; prefs.edit().putBoolean("shake", it).apply() }
                        PopupSection("Shuffle from") {
                            ChoiceChips(listOf("Woven or knit", "Woven", "Knit"), m.base?.let { it.ordinal + 1 } ?: 0, "mill-base") { i -> vm.setMillBase(if (i == 0) null else Base.entries[i - 1]) }
                        }
                        ToggleRow("Surprise sashiko & patches", "Shuffles sometimes stitch or patch the cloth", m.extras, "mill-extras") { vm.setMillExtras(it) }
                        PopupSection("Colours") {
                            ChoiceChips(listOf("Any") + Harmony.entries.map { it.label }, m.harmony?.let { it.ordinal + 1 } ?: 0, "mill-harmony") { i -> vm.setMillHarmony(if (i == 0) null else Harmony.entries[i - 1]) }
                        }
                    }
                }
            }

            // The swatch itself, cut with pinking shears. Tap it for another.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                val wide = maxWidth > maxHeight * 1.1f
                val sideW = maxWidth * 0.32f
                val stripH = maxHeight * 0.26f
                if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SwatchCut(s, Modifier.weight(1f).fillMaxSize()) { vm.shuffle() }
                    TryOn(s, profile, Modifier.width(sideW).fillMaxSize(), vertical = true)
                } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SwatchCut(s, Modifier.weight(1f).fillMaxWidth()) { vm.shuffle() }
                    TryOn(s, profile, Modifier.fillMaxWidth().height(stripH), vertical = false)
                }
            }

            // Locks: what the next shuffle keeps.
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Keep", style = MaterialTheme.typography.labelLarge, color = desk.onCardMuted)
                LockChip("Base", m.locks.base, "mill-lock-base") { vm.setLocks(m.locks.copy(base = it)) }
                LockChip("Pattern", m.locks.motif, "mill-lock-motif") { vm.setLocks(m.locks.copy(motif = it)) }
                LockChip("Colours", m.locks.colours, "mill-lock-colours") { vm.setLocks(m.locks.copy(colours = it)) }
            }

            // Tools: one popup each.
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolGroup(cs.primaryContainer, cs.onPrimaryContainer) {
                    ToolPopup(Icons.Filled.Texture, "Base", "mill-tool-base", accent = Color(s.ground)) { _ ->
                        PopupSection("Woven or knit") {
                            ChoiceChips(Base.entries.map { it.label }, s.base.ordinal, "mill-kind") { i ->
                                val b = Base.entries[i]
                                if (b != s.base) vm.editRoll { it.copy(weave = b.weaves().first()) }
                            }
                        }
                        PopupSection("Texture") {}
                        WeaveDots(s.weave, s.ground, s.base.weaves()) { wv -> vm.editRoll { it.copy(weave = wv) } }
                    }
                    ToolPopup(Icons.Filled.Grid4x4, "Pattern", "mill-tool-motif") { _ ->
                        PopupSection("Pattern") {
                            ChoiceChips(Motif.entries.map { it.label }, s.motif.ordinal, "mill-motif") { i -> vm.editRoll { it.copy(motif = Motif.entries[i]).let { n -> n.copy(name = Loom.name(n)) } } }
                        }
                        PopupSection("Size") {
                            ChoiceChips(MILL_SIZES.map { it.first }, MILL_SIZES.indexOfFirst { it.second == s.scale }, "mill-size") { i -> vm.editRoll { it.copy(scale = MILL_SIZES[i].second) } }
                        }
                        ActionRow(Icons.Filled.Casino, "Same pattern, new layout", "mill-relayout") { vm.editRoll { it.copy(seed = kotlin.random.Random.nextInt(1, Int.MAX_VALUE)) } }
                    }
                    ToolPopup(Icons.Filled.Palette, "Colours", "mill-tool-colours", accent = Color(s.colours.getOrElse(1) { s.ground })) { _ ->
                        var editing by remember { mutableStateOf(0) }
                        PopupSection("${s.harmony.label} · tap one to change it") {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                s.colours.take(Loom.used(s)).forEachIndexed { i, c ->
                                    Box(
                                        Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(Color(c))
                                            .border(if (i == editing) 3.dp else 1.dp, if (i == editing) cs.primary else cs.outline, RoundedCornerShape(8.dp))
                                            .clickable { editing = i }.testTag("mill-colour-$i"),
                                    )
                                }
                            }
                        }
                        HexColourPicker(s.colours.getOrNull(editing), "mill-hex") { c -> vm.editRoll { it.copy(colours = it.colours.mapIndexed { i, old -> if (i == editing) c else old }) } }
                        ActionRow(Icons.Filled.Casino, "New colours", "mill-recolour") {
                            vm.editRoll { it.copy(colours = Loom.palette(m.harmony ?: it.harmony, kotlin.random.Random)).let { n -> n.copy(name = Loom.name(n)) } }
                        }
                    }
                }
                // Sashiko stitched on top and boro patches: they stay through shuffles unless the cog says surprise me.
                ToolGroup(cs.tertiaryContainer, cs.onTertiaryContainer) {
                    ToolPopup(
                        Icons.Filled.Healing, "Sashiko & patches", "mill-tool-sashiko", selected = s.sashiko != Stitch.NONE || s.patches != Patching.NONE,
                        accent = if (s.sashiko != Stitch.NONE) Color(s.threadColour) else null,
                    ) { _ ->
                        PopupSection("Sashiko") {
                            ChoiceChips(Stitch.entries.map { it.label }, s.sashiko.ordinal, "mill-sashiko") { i -> vm.editRoll { it.copy(sashiko = Stitch.entries[i]) } }
                        }
                        if (s.sashiko != Stitch.NONE) {
                            PopupSection("Thread") {
                                ColourDots(SASHIKO_THREADS.map { it.second }, s.threadColour, "mill-thread") { c -> vm.editRoll { it.copy(thread = c) } }
                            }
                            PopupSection("Stitch size") {
                                ChoiceChips(STITCH_SIZES.map { it.first }, STITCH_SIZES.indexOfFirst { it.second == s.stitchSize }, "mill-stitch-size") { i -> vm.editRoll { it.copy(stitchSize = STITCH_SIZES[i].second) } }
                            }
                            if (s.sashiko == Stitch.HITOMEZASHI) ActionRow(Icons.Filled.Casino, "New hitomezashi", "mill-hitomezashi") { vm.editRoll { it.copy(seed = kotlin.random.Random.nextInt(1, Int.MAX_VALUE)) } }
                        }
                        PopupSection("Boro patches") {
                            ChoiceChips(Patching.entries.map { it.label }, s.patches.ordinal, "mill-patches") { i -> vm.editRoll { it.copy(patches = Patching.entries[i]) } }
                        }
                    }
                }
            }

            // Earlier rolls, then your swatch book.
            if (m.history.isNotEmpty()) SwatchStrip("Earlier", m.history, null, desk.onCardMuted, "mill-history", onPick = vm::pickRoll)
            SwatchStrip(
                if (book.isEmpty()) "Swatch book · tap the bookmark to keep a fabric" else "Swatch book · hold one to remove it",
                book, s.id.ifEmpty { null }, desk.onCardMuted, "mill-book", onPick = vm::pickRoll, onHold = { deleting = it },
            )
            Spacer(Modifier.height(6.dp))
        }
    }
    deleting?.let { d ->
        ConfirmDeleteDialog(
            "\"${d.name}\" from your swatch book", toTrash = false,
            onConfirm = { vm.deleteSwatch(d.id); deleting = null }, onDismiss = { deleting = null },
        )
    }
}

private val STITCH_SIZES = listOf("Fine" to 0.6f, "Medium" to 1f, "Bold" to 1.6f)

private val MILL_SIZES = listOf("Small" to 0.6f, "Medium" to 1f, "Large" to 1.6f, "Huge" to 2.4f)

@Composable
private fun LockChip(label: String, on: Boolean, tag: String, onToggle: (Boolean) -> Unit) {
    FilterChip(
        selected = on, onClick = { onToggle(!on) },
        label = { Text(label) },
        leadingIcon = { Icon(if (on) Icons.Filled.Lock else Icons.Filled.LockOpen, null, Modifier.size(16.dp)) },
        modifier = Modifier.testTag(tag),
    )
}

/** The swatch as a piece of cloth cut with pinking shears, with a paper tag naming it. */
@Composable
private fun SwatchCut(s: Swatch, modifier: Modifier, onTap: () -> Unit) {
    val fabric = remember(s) { cloth(null, weave = s.weave, swatch = s) }
    Box(modifier.clickable(onClick = onTap).testTag("mill-swatch")) {
        Canvas(Modifier.fillMaxSize()) {
            val tooth = 7.dp.toPx()
            val inset = 6.dp.toPx()
            val r = Rect(inset, inset, size.width - inset, size.height - inset)
            val edge = pinked(r, tooth)
            // A soft shadow under the cloth.
            drawPath(pinked(r.translate(Offset(2.dp.toPx(), 3.dp.toPx())), tooth), Color.Black.copy(alpha = 0.18f))
            if (fabric != null) fillFabric(edge, fabric, density * 1.4f)
            drawPath(edge, Color.Black.copy(alpha = 0.18f), style = Stroke(1.dp.toPx()))
        }
        // The merchant's tag.
        Column(
            Modifier.align(Alignment.BottomStart).padding(18.dp).clip(RoundedCornerShape(4.dp))
                .background(Color(0xFFF4EEDF)).border(1.dp, Color(0x33000000), RoundedCornerShape(4.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(s.name.ifBlank { s.motif.label }, style = MaterialTheme.typography.titleSmall, color = Color(0xFF2B2822), modifier = Modifier.testTag("mill-name"))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                s.colours.take(Loom.used(s)).forEach { c -> Box(Modifier.size(12.dp).background(Color(c), CircleShape).border(0.5.dp, Color(0x55000000), CircleShape)) }
                Text(" " + s.colours.take(Loom.used(s)).joinToString(" ") { hex(it) }, style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B655A), maxLines = 1)
            }
        }
    }
}

/** A rectangle with a zigzag (pinked) edge all round. */
private fun pinked(r: Rect, tooth: Float): Path = Path().apply {
    fun side(from: Offset, to: Offset, outX: Float, outY: Float, first: Boolean) {
        val len = (to - from).getDistance()
        val n = (len / tooth).toInt().coerceAtLeast(2)
        if (first) moveTo(from.x, from.y)
        for (i in 1..n) {
            val t = i.toFloat() / n
            val mid = (i - 0.5f) / n
            lineTo(from.x + (to.x - from.x) * mid + outX * tooth * 0.45f, from.y + (to.y - from.y) * mid + outY * tooth * 0.45f)
            lineTo(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t)
        }
    }
    val a = Offset(r.left, r.top); val b = Offset(r.right, r.top); val c = Offset(r.right, r.bottom); val d = Offset(r.left, r.bottom)
    side(a, b, 0f, -1f, true); side(b, c, 1f, 0f, false); side(c, d, 0f, 1f, false); side(d, a, -1f, 0f, false)
    close()
}

/** The swatch tried on: jeans and a chore coat cut from it, in your measurements. */
@Composable
private fun TryOn(s: Swatch, profile: com.boro.notes.garment.Profile?, modifier: Modifier, vertical: Boolean) {
    val desk = rememberDesk()
    val jeans = remember(s, profile) { Garments.create(GarmentKind.JEAN, Fit.STRAIGHT, profile).copy(swatch = s) }
    val top = remember(s, profile) { Garments.create(GarmentKind.DETROIT, Fit.BASIC, profile).copy(swatch = s) }
    val ink = if (desk.dark) Color(0xFFE8E2D4) else Color(0xFF2B2B2B)
    val content: @Composable (Modifier) -> Unit = { m ->
        GarmentPreview(top, m.testTag("mill-try-top"), ink = ink)
        GarmentPreview(jeans, m.testTag("mill-try-jeans"), ink = ink)
    }
    Box(modifier.paperCard(desk, RoundedCornerShape(10.dp)).padding(8.dp)) {
        if (vertical) Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) { content(Modifier.weight(1f).fillMaxWidth()) }
        else Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { content(Modifier.weight(1f).fillMaxSize()) }
    }
}

/** A titled row of little swatch squares to tap (and hold). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SwatchStrip(
    title: String,
    swatches: List<Swatch>,
    selectedId: String?,
    titleColour: Color,
    tag: String,
    onHold: ((Swatch) -> Unit)? = null,
    onPick: (Swatch) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = titleColour)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            swatches.forEachIndexed { i, sw ->
                SwatchSquare(
                    sw, sw.id.isNotEmpty() && sw.id == selectedId,
                    Modifier.combinedClickable(onClick = { onPick(sw) }, onLongClick = onHold?.let { h -> { h(sw) } }).testTag("$tag-$i"),
                )
            }
        }
    }
}

/** A swatch as a small square of its cloth. */
@Composable
internal fun SwatchSquare(s: Swatch, selected: Boolean, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 44.dp) {
    val cs = MaterialTheme.colorScheme
    val fabric = remember(s) { cloth(null, weave = s.weave, swatch = s) }
    Canvas(
        Modifier.size(size).clip(RoundedCornerShape(8.dp))
            .border(if (selected) 3.dp else 1.dp, if (selected) cs.primary else cs.outline.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .then(modifier),
    ) {
        val path = Path().apply { addRect(Rect(Offset.Zero, this@Canvas.size)) }
        if (fabric != null) fillFabric(path, fabric, density)
    }
}

/** Calls [onShake] when the phone is given a good shake (at most about once a second). */
@Composable
private fun ShakeToShuffle(enabled: Boolean, onShake: () -> Unit) {
    val context = LocalContext.current
    val current by rememberUpdatedState(onShake)
    DisposableEffect(enabled) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (!enabled || sm == null || sensor == null) return@DisposableEffect onDispose { }
        var last = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val (x, y, z) = Triple(e.values[0], e.values[1], e.values[2])
                val g = kotlin.math.sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
                val now = System.currentTimeMillis()
                if (g > 1.7f && now - last > 900) { last = now; current() }
            }
            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {}
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(listener) }
    }
}
