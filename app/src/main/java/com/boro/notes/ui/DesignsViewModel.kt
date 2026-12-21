package com.boro.notes.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.boro.notes.studio.weaves
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.boro.notes.data.Design
import com.boro.notes.data.DesignRepository
import com.boro.notes.data.NoteRepository
import com.boro.notes.data.Stage
import com.boro.notes.garment.Garment
import com.boro.notes.garment.GarmentKind
import com.boro.notes.garment.GarmentSide
import com.boro.notes.garment.Garments
import com.boro.notes.garment.Fit
import com.boro.notes.garment.Profile
import com.boro.notes.garment.Profiles
import com.boro.notes.sketch.DrawOptions
import com.boro.notes.sketch.Edits
import com.boro.notes.sketch.FillPattern
import com.boro.notes.sketch.LineStyle
import com.boro.notes.sketch.Preset
import com.boro.notes.sketch.Stamp
import com.boro.notes.sketch.Geometry
import com.boro.notes.sketch.Pt
import com.boro.notes.sketch.Shape
import com.boro.notes.sketch.SketchCodec
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Tool(val label: String) {
    DRAW("Draw"),
    LINE("Line"),
    BOX("Box"),
    OVAL("Oval"),
    SELECT("Select"),
    POINTS("Points"),
    FILL("Fill"),
    HARDWARE("Hardware"),
    ERASE("Erase"),
}

/** The design open on the canvas, with its drawing and the canvas tool settings. */
data class SketchState(
    val id: Long,
    val name: String,
    val stage: Stage,
    val noteId: Long?,
    val shapes: List<Shape>,
    val tool: Tool = Tool.DRAW,
    val options: DrawOptions = DrawOptions(),
    val fillColor: Int? = FILL_COLORS[1],
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    /** Points tool: the shape being edited and its selected point. */
    val selectedShape: Int? = null,
    val selectedPoint: Int? = null,
    /** Select tool: the shapes picked (whole groups at a time). */
    val selection: Set<Int> = emptySet(),
    /** Hardware tool: what a tap places. */
    val stamp: Stamp = Stamp.RIVET,
)

/** Where your measurement profiles are kept (SharedPreferences on the phone, memory in tests). */
interface ProfileStore {
    fun load(): String?
    fun save(json: String)
}

class PrefsProfileStore(context: android.content.Context) : ProfileStore {
    private val prefs = context.getSharedPreferences("measurements", android.content.Context.MODE_PRIVATE)
    override fun load(): String? = prefs.getString("profiles", null)
    override fun save(json: String) { prefs.edit().putString("profiles", json).apply() }
}

/** Your swatch book from the fabric mill (SharedPreferences, like measurement profiles). */
class PrefsSwatchStore(context: android.content.Context) : ProfileStore {
    private val prefs = context.getSharedPreferences("mill", android.content.Context.MODE_PRIVATE)
    override fun load(): String? = prefs.getString("swatches", null)
    override fun save(json: String) { prefs.edit().putString("swatches", json).apply() }
}

/** The fabric mill: the roll on the loom, the last few rolls, and what a shuffle keeps. */
data class MillState(
    val current: com.boro.notes.studio.Swatch,
    /** Earlier rolls, newest first, to step back to. */
    val history: List<com.boro.notes.studio.Swatch> = emptyList(),
    val locks: com.boro.notes.studio.Locks = com.boro.notes.studio.Locks(),
    /** Only woven or only knit textures (null = either). */
    val base: com.boro.notes.studio.Base? = null,
    /** Only this colour harmony (null = any). */
    val harmony: com.boro.notes.studio.Harmony? = null,
    /** Shuffles may add (or take off) sashiko and boro patches. */
    val extras: Boolean = false,
)

class InMemoryProfileStore(var saved: String? = null) : ProfileStore {
    override fun load(): String? = saved
    override fun save(json: String) { saved = json }
}

/** A preset garment open in the garment editor (see [Garments]). */
data class GarmentDraft(
    val id: Long,
    val name: String,
    val stage: Stage,
    val noteId: Long?,
    val garment: Garment,
    val side: GarmentSide = GarmentSide.FRONT,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
)

/** Fill swatches; null clears a fill. */
val FILL_COLORS: List<Int?> = listOf(
    null,
    0xFFE57373.toInt(),
    0xFF64B5F6.toInt(),
    0xFF81C784.toInt(),
    0xFFFFD54F.toInt(),
    0xFFBA68C8.toInt(),
    0xFF90A4AE.toInt(),
)

class DesignsViewModel(
    private val designs: DesignRepository,
    private val notes: NoteRepository,
    private val savedState: SavedStateHandle,
    private val profileStore: ProfileStore = InMemoryProfileStore(),
    private val swatchStore: ProfileStore = InMemoryProfileStore(),
    private val random: kotlin.random.Random = kotlin.random.Random.Default,
) : ViewModel() {

    private val _swatches = MutableStateFlow(com.boro.notes.studio.Loom.decode(swatchStore.load()))
    /** Your swatch book: fabrics kept from the mill, newest first. They show in every fill popup. */
    val swatches: StateFlow<List<com.boro.notes.studio.Swatch>> = _swatches.asStateFlow()

    private val _mill = MutableStateFlow<MillState?>(null)
    /** The fabric mill, while it's open. */
    val mill: StateFlow<MillState?> = _mill.asStateFlow()
    private var lastMill: MillState? = null

    private val _pendingFill = MutableStateFlow<com.boro.notes.studio.Swatch?>(null)
    /** A swatch sent from the mill to the open design's Fill tool. */
    val pendingFill: StateFlow<com.boro.notes.studio.Swatch?> = _pendingFill.asStateFlow()

    /** Opens the mill where you left it (or on a fresh roll). */
    fun openMill() {
        _mill.value = lastMill ?: MillState(com.boro.notes.studio.Loom.roll(random))
    }

    fun closeMill() {
        lastMill = _mill.value ?: lastMill
        _mill.value = null
    }

    private fun updateMill(change: (MillState) -> MillState) {
        _mill.value = _mill.value?.let(change)
    }

    /** A new roll, keeping what's locked; the old one goes into the history. */
    fun shuffle() = updateMill { m ->
        val next = com.boro.notes.studio.Loom.roll(random, m.current, m.locks, m.base, m.harmony, m.extras)
        m.copy(current = next, history = (listOf(m.current) + m.history).take(MILL_HISTORY))
    }

    /** Back to an earlier roll (the current one joins the history). */
    fun pickRoll(s: com.boro.notes.studio.Swatch) = updateMill { m ->
        m.copy(current = s, history = (listOf(m.current) + m.history.filterNot { it == s }).take(MILL_HISTORY))
    }

    fun setLocks(locks: com.boro.notes.studio.Locks) = updateMill { it.copy(locks = locks) }
    fun setMillBase(base: com.boro.notes.studio.Base?) = updateMill { m ->
        // Switching to knit (or woven) moves the roll onto a texture of that kind straight away.
        val cur = m.current
        val weave = if (base == null || cur.base == base) cur.weave else base.weaves().let { w -> w[random.nextInt(w.size)] }
        m.copy(base = base, current = cur.copy(weave = weave))
    }
    fun setMillHarmony(h: com.boro.notes.studio.Harmony?) = updateMill { it.copy(harmony = h) }
    fun setMillExtras(on: Boolean) = updateMill { it.copy(extras = on) }

    /** Changes the roll in place (texture, motif, scale, one colour...). */
    fun editRoll(change: (com.boro.notes.studio.Swatch) -> com.boro.notes.studio.Swatch) = updateMill { it.copy(current = change(it.current)) }

    /** Keeps [s] in the swatch book (once); returns the kept copy. */
    fun keepSwatch(s: com.boro.notes.studio.Swatch): com.boro.notes.studio.Swatch {
        val list = _swatches.value
        list.firstOrNull { it.copy(id = "") == s.copy(id = "") }?.let { return it }
        val id = "s" + ((list.mapNotNull { it.id.removePrefix("s").toIntOrNull() }.maxOrNull() ?: 0) + 1)
        val kept = s.copy(id = id)
        saveSwatches(listOf(kept) + list)
        if (_mill.value?.current == s) updateMill { it.copy(current = kept) }
        return kept
    }

    fun renameSwatch(id: String, name: String) {
        saveSwatches(_swatches.value.map { if (it.id == id) it.copy(name = name) else it })
        updateMill { m -> if (m.current.id == id) m.copy(current = m.current.copy(name = name)) else m }
    }

    fun deleteSwatch(id: String) {
        saveSwatches(_swatches.value.filterNot { it.id == id })
        updateMill { m -> if (m.current.id == id) m.copy(current = m.current.copy(id = "")) else m }
    }

    private fun saveSwatches(list: List<com.boro.notes.studio.Swatch>) {
        _swatches.value = list
        swatchStore.save(com.boro.notes.studio.Loom.encode(list))
    }

    /** Keeps [s], closes the mill and hands it to the open design's Fill tool. */
    fun fillWith(s: com.boro.notes.studio.Swatch) {
        val kept = keepSwatch(s)
        closeMill()
        _pendingFill.value = kept
    }

    fun consumePendingFill() { _pendingFill.value = null }

    /** A random fabric for the Fill tool, straight from the mill's settings (not kept until you use it). */
    fun rollFill(): com.boro.notes.studio.Swatch {
        val m = _mill.value ?: lastMill
        return com.boro.notes.studio.Loom.roll(random, null, com.boro.notes.studio.Locks(), m?.base, m?.harmony, m?.extras ?: false)
    }

    private val _profiles = MutableStateFlow(Profiles.decode(profileStore.load()))
    /** Your measurement profiles; the first is used for new garments. */
    val profiles: StateFlow<List<Profile>> = _profiles.asStateFlow()

    private val _measurements = MutableStateFlow<String?>(null)
    /** The profile open in the measurements screen, if it's showing. */
    val measurements: StateFlow<String?> = _measurements.asStateFlow()

    /** Opens the measurements screen on [id], or the first profile (making one if there are none). */
    fun openMeasurements(id: String? = null) {
        val target = id ?: _profiles.value.firstOrNull()?.id ?: addProfile()
        _measurements.value = target
    }

    fun closeMeasurements() { _measurements.value = null }

    /** A new profile; returns its id. */
    fun addProfile(): String {
        val list = _profiles.value
        val id = "m" + ((list.mapNotNull { it.id.removePrefix("m").toIntOrNull() }.maxOrNull() ?: 0) + 1)
        val p = Profile(id, if (list.isEmpty()) "Me" else "Profile ${list.size + 1}")
        saveProfiles(list + p)
        if (_measurements.value != null) _measurements.value = id
        return id
    }

    fun updateProfile(p: Profile) {
        saveProfiles(_profiles.value.map { if (it.id == p.id) p else it })
        // A garment cut from this profile follows the new numbers.
        _garment.value?.takeIf { it.garment.profileId == p.id }?.let { d ->
            _garment.value = d.copy(garment = Garments.applyProfile(d.garment, p))
            scheduleSave()
        }
    }

    fun deleteProfile(id: String) {
        val rest = _profiles.value.filterNot { it.id == id }
        saveProfiles(rest)
        if (_measurements.value == id) _measurements.value = rest.firstOrNull()?.id
    }

    /** Makes [id] the profile new garments use (first in the list). */
    fun makeDefaultProfile(id: String) {
        val list = _profiles.value
        val p = list.firstOrNull { it.id == id } ?: return
        saveProfiles(listOf(p) + (list - p))
    }

    private fun saveProfiles(list: List<Profile>) {
        _profiles.value = list
        profileStore.save(Profiles.encode(list))
    }

    /** null shows every stage. */
    val stageFilter: StateFlow<Stage?> = savedState.getStateFlow<Stage?>(KEY_FILTER, null)

    val all: StateFlow<List<Design>> = designs.observeDesigns()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filtered: StateFlow<List<Design>> = combine(all, stageFilter) { list, stage ->
        if (stage == null) list else list.filter { it.stage == stage }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _sketch = MutableStateFlow<SketchState?>(null)
    val sketch: StateFlow<SketchState?> = _sketch.asStateFlow()

    private val _garment = MutableStateFlow<GarmentDraft?>(null)
    /** The preset garment being edited, if the open design is one. */
    val garment: StateFlow<GarmentDraft?> = _garment.asStateFlow()
    private val garmentUndo = ArrayDeque<String>()
    private val garmentRedo = ArrayDeque<String>()

    private val undoStack = ArrayDeque<List<Shape>>()
    private val redoStack = ArrayDeque<List<Shape>>()
    private var saveJob: Job? = null

    init {
        savedState.get<Long>(KEY_OPEN_ID)?.let { open(it) }
    }

    fun setStageFilter(stage: Stage?) {
        savedState[KEY_FILTER] = stage
    }

    fun createDesign(preset: Preset = Preset.BLANK) {
        leaveCurrent()
        viewModelScope.launch {
            val id = designs.create()
            if (preset != Preset.BLANK) {
                val shapes = SketchCodec.encode(preset.shapes())
                designs.update(id) { it.copy(name = preset.label, shapes = shapes) }
            }
            load(id)
        }
    }

    /** Starts a garment generated from your first profile (or standard sizes): the base is locked. */
    fun createGarment(kind: GarmentKind, fit: Fit = kind.fits.first(), fabric: Int? = null) {
        leaveCurrent()
        val g = Garments.create(kind, fit, _profiles.value.firstOrNull(), fabric)
        viewModelScope.launch {
            val id = designs.create()
            designs.update(id) { it.copy(name = Garments.name(kind, g.fit), shapes = Garments.encode(g)) }
            load(id)
        }
    }

    /** A change to the open garment; [record] false for live handle drags after [garmentCheckpoint]. */
    fun changeGarment(record: Boolean = true, change: (Garment) -> Garment) {
        val d = _garment.value ?: return
        val next = change(d.garment)
        if (next == d.garment) return
        if (record) pushGarmentUndo(Garments.encode(d.garment))
        _garment.value = d.copy(garment = next).withGarmentHistory()
        scheduleSave()
    }

    /** Marks an undo point before a live drag. */
    fun garmentCheckpoint() {
        val d = _garment.value ?: return
        pushGarmentUndo(Garments.encode(d.garment))
        _garment.value = d.withGarmentHistory()
    }

    fun setGarmentSide(side: GarmentSide) {
        _garment.value = _garment.value?.copy(side = side)
    }

    private fun pushGarmentUndo(state: String) {
        if (garmentUndo.lastOrNull() == state) return
        garmentUndo.addLast(state)
        if (garmentUndo.size > MAX_UNDO) garmentUndo.removeFirst()
        garmentRedo.clear()
    }

    private fun GarmentDraft.withGarmentHistory() = copy(canUndo = garmentUndo.isNotEmpty(), canRedo = garmentRedo.isNotEmpty())

    private fun stepGarment(from: ArrayDeque<String>, to: ArrayDeque<String>) {
        val d = _garment.value ?: return
        val state = from.removeLastOrNull() ?: return
        val g = Garments.decode(state) ?: return
        to.addLast(Garments.encode(d.garment))
        _garment.value = d.copy(garment = g).withGarmentHistory()
        scheduleSave()
    }

    fun open(id: Long) {
        if (_sketch.value?.id == id || _garment.value?.id == id) return
        leaveCurrent()
        viewModelScope.launch { load(id) }
    }

    fun close() {
        leaveCurrent()
        _sketch.value = null
        _garment.value = null
        garmentUndo.clear()
        garmentRedo.clear()
        undoStack.clear()
        redoStack.clear()
        savedState.remove<Long>(KEY_OPEN_ID)
    }

    fun deleteOpenDesign() {
        _garment.value?.let { g ->
            saveJob?.cancel()
            saveJob = null
            _garment.value = null
            savedState.remove<Long>(KEY_OPEN_ID)
            viewModelScope.launch {
                persistGarment(g)
                designs.trash(g.id)
            }
            return
        }
        val current = _sketch.value ?: return
        saveJob?.cancel()
        saveJob = null
        _sketch.value = null
        savedState.remove<Long>(KEY_OPEN_ID)
        // Save last edits, then move to the Trash (restorable for a week) rather than deleting.
        viewModelScope.launch {
            persist(current)
            designs.trash(current.id)
        }
    }

    fun advanceStage(id: Long) {
        viewModelScope.launch { designs.update(id) { it.copy(stage = it.stage.next()) } }
        _sketch.value?.takeIf { it.id == id }?.let { _sketch.value = it.copy(stage = it.stage.next()) }
    }

    fun setStage(stage: Stage) = updateOpen(persist = true) { it.copy(stage = stage) }

    fun rename(name: String) {
        _garment.value?.let { _garment.value = it.copy(name = name); scheduleSave(); return }
        updateOpen(persist = false) { it.copy(name = name) }
        scheduleSave()
    }

    fun setTool(tool: Tool) = updateOpen(persist = false) {
        it.copy(tool = tool, selectedShape = null, selectedPoint = null, selection = emptySet())
    }

    fun setStamp(stamp: Stamp) = updateOpen(persist = false) { it.copy(stamp = stamp, tool = Tool.HARDWARE) }

    fun setFillColor(color: Int?) = updateOpen(persist = false) { it.copy(fillColor = color, tool = Tool.FILL) }

    fun toggleSnap() = updateOpen(persist = false) {
        it.copy(options = it.options.copy(snapToGrid = !it.options.snapToGrid))
    }

    fun toggleStraighten() = updateOpen(persist = false) {
        it.copy(options = it.options.copy(straighten = !it.options.straighten))
    }

    /** The shape a stroke (in grid units) turns into with the current tool; also used for the live preview. */
    fun shapeFor(raw: List<Pt>): Shape? {
        val current = _sketch.value ?: return null
        if (raw.size < 2) return null
        val from = raw.first()
        val to = raw.last()
        return when (current.tool) {
            Tool.DRAW -> Geometry.recognize(raw, current.shapes, current.options)
            Tool.LINE -> Geometry.line(from, to, current.shapes, current.options)
            Tool.BOX -> Geometry.box(from, to, current.shapes, current.options)
            Tool.OVAL -> Geometry.oval(from, to, current.options)
            Tool.SELECT, Tool.POINTS, Tool.FILL, Tool.HARDWARE, Tool.ERASE -> null
        }
    }

    /** A finished finger stroke, in grid units. */
    fun addStroke(raw: List<Pt>) {
        val current = _sketch.value ?: return
        val shape = shapeFor(raw) ?: return
        commitShapes(current.shapes + shape)
    }

    /** A tap on the canvas: fills or erases depending on the tool. [tolerance] is in grid units. */
    fun tap(at: Pt, tolerance: Float) {
        val current = _sketch.value ?: return
        when (current.tool) {
            Tool.DRAW, Tool.LINE, Tool.BOX, Tool.OVAL -> Unit
            Tool.POINTS -> pointsTap(at, tolerance)
            Tool.SELECT -> selectTap(at, tolerance)
            Tool.HARDWARE -> {
                val spot = if (current.options.snapToGrid) Pt(Math.round(at.x * 2) / 2f, Math.round(at.y * 2) / 2f) else at
                commitShapes(current.shapes + Shape(listOf(spot), listOf(true), stamp = current.stamp))
            }
            Tool.FILL -> fillAt(at)
            Tool.ERASE -> {
                val index = Geometry.hitTarget(current.shapes, at, tolerance) ?: return
                commitShapes(current.shapes.filterIndexed { i, _ -> i != index })
            }
        }
    }

    // --- Dragging (Points handles and moving a selection) ---

    private var dragHandleIndex: Int? = null
    private var moveOrigin: Pt? = null
    private var moveBase: List<Shape> = emptyList()

    /** Called when a finger goes down; returns true if this tool takes the drag instead of drawing. */
    fun beginDrag(at: Pt, tolerance: Float): Boolean {
        val current = _sketch.value ?: return false
        when (current.tool) {
            Tool.POINTS -> {
                dragHandleIndex = handleAt(at, tolerance) ?: return false
                return true
            }
            Tool.SELECT -> {
                if (current.selection.isEmpty()) return false
                val onSelection = current.selection.any { i ->
                    val s = current.shapes.getOrNull(i) ?: return@any false
                    Geometry.distance(s, at) <= tolerance || Geometry.contains(s, at)
                }
                if (!onSelection) return false
                moveOrigin = at
                moveBase = current.shapes
                return true
            }
            else -> return false
        }
    }

    fun drag(to: Pt) {
        val current = _sketch.value ?: return
        dragHandleIndex?.let { dragHandle(it, to); return }
        val origin = moveOrigin ?: return
        if (!dragging) {
            dragging = true
            undoStack.addLast(moveBase)
            redoStack.clear()
        }
        val d = Edits.snapDelta(to - origin, current.options.snapToGrid)
        _sketch.value = current.copy(shapes = Edits.move(moveBase, current.selection, d), canUndo = true, canRedo = false)
    }

    fun endDrag() {
        dragHandleIndex = null
        moveOrigin = null
        moveBase = emptyList()
        endHandleDrag()
    }

    // --- Select tool ---

    /** Tapping a shape adds it (and its group) to the selection, or takes it out; tapping empty space clears. */
    private fun selectTap(at: Pt, tolerance: Float) {
        val current = _sketch.value ?: return
        val hit = Geometry.hitTarget(current.shapes, at, tolerance)
            ?: Geometry.fillTarget(current.shapes, at)
        if (hit == null) {
            _sketch.value = current.copy(selection = emptySet())
            return
        }
        val picked = Edits.withGroup(current.shapes, hit)
        val selection = if (current.selection.containsAll(picked)) current.selection - picked else current.selection + picked
        _sketch.value = current.copy(selection = selection)
    }

    fun clearSelection() {
        _sketch.value = _sketch.value?.copy(selection = emptySet(), selectedShape = null, selectedPoint = null)
    }

    private fun editSelection(change: (List<Shape>, Set<Int>) -> List<Shape>) {
        val current = _sketch.value ?: return
        if (current.selection.isEmpty()) return
        commitShapes(change(current.shapes, current.selection))
    }

    fun groupSelection() = editSelection(Edits::group)
    fun ungroupSelection() = editSelection(Edits::ungroup)
    fun flipSelection() = editSelection(Edits::flip)
    fun clipCorners() = editSelection { shapes, sel -> shapes.mapIndexed { i, s -> if (i in sel) Edits.corners(s, Edits.CornerStyle.CLIPPED) else s } }
    fun roundCorners() = editSelection { shapes, sel -> shapes.mapIndexed { i, s -> if (i in sel) Edits.corners(s, Edits.CornerStyle.ROUNDED) else s } }

    fun toggleStitchStyle() = editSelection { shapes, sel ->
        val makeStitch = sel.any { shapes[it].style == LineStyle.SOLID }
        shapes.mapIndexed { i, s -> if (i in sel) s.copy(style = if (makeStitch) LineStyle.STITCH else LineStyle.SOLID) else s }
    }

    /** Sets (or with null, clears) a quilting pattern inside the selected closed shapes. */
    fun setPattern(pattern: FillPattern?) = editSelection { shapes, sel ->
        shapes.mapIndexed { i, s -> if (i in sel && s.closed && s.stamp == null) s.copy(pattern = pattern) else s }
    }

    /** Topstitch on/off for the selected outlines (see [Edits.toggleTopstitch]). */
    fun topstitchSelection() {
        val current = _sketch.value ?: return
        if (current.selection.isEmpty()) return
        val (shapes, selection) = Edits.toggleTopstitch(current.shapes, current.selection)
        if (shapes == current.shapes) return
        commitShapes(shapes)
        _sketch.value = _sketch.value?.copy(selection = selection)
    }

    /** Points tool: clips or rounds just the selected corner. */
    fun styleSelectedCorner(style: Edits.CornerStyle) {
        val current = _sketch.value ?: return
        val shapeIndex = current.selectedShape ?: return
        val index = current.selectedPoint ?: return
        val shape = current.shapes.getOrNull(shapeIndex) ?: return
        val updated = Edits.corners(shape, style, only = setOf(index))
        if (updated == shape) return
        commitShapes(current.shapes.toMutableList().also { it[shapeIndex] = updated })
        _sketch.value = _sketch.value?.copy(selectedPoint = null)
    }

    fun duplicateSelection(mirror: Boolean) {
        val current = _sketch.value ?: return
        if (current.selection.isEmpty()) return
        val (shapes, copies) = Edits.duplicate(current.shapes, current.selection, mirror)
        commitShapes(shapes)
        _sketch.value = _sketch.value?.copy(selection = copies)
    }

    fun deleteSelection() {
        editSelection(Edits::delete)
        _sketch.value = _sketch.value?.copy(selection = emptySet())
    }

    // --- Points tool ---

    private var dragging = false

    private fun selected(): Shape? = _sketch.value?.let { s -> s.selectedShape?.let { s.shapes.getOrNull(it) } }

    /** The point of the selected shape under the finger, if any; [tolerance] is in grid units. */
    fun handleAt(at: Pt, tolerance: Float): Int? = selected()?.let { Geometry.pointAt(it, at, tolerance) }

    /** Moves a point of the selected shape while the finger drags it. */
    fun dragHandle(index: Int, to: Pt) {
        val current = _sketch.value ?: return
        val shapeIndex = current.selectedShape ?: return
        val shape = current.shapes.getOrNull(shapeIndex) ?: return
        if (index !in shape.points.indices) return
        if (!dragging) {
            dragging = true
            undoStack.addLast(current.shapes)
            redoStack.clear()
        }
        val target = if (current.options.snapToGrid) Geometry.snap(to) else to
        val moved = shape.copy(points = shape.points.toMutableList().also { it[index] = target })
        _sketch.value = current.copy(
            shapes = current.shapes.toMutableList().also { it[shapeIndex] = moved },
            selectedPoint = index,
            canUndo = true,
            canRedo = false,
        )
    }

    fun endHandleDrag() {
        dragging = false
        scheduleSave()
    }

    /** Points tool tap: pick a point, add a point on the selected line, or select another line. */
    private fun pointsTap(at: Pt, tolerance: Float) {
        val current = _sketch.value ?: return
        val shape = selected()
        if (shape != null) {
            Geometry.pointAt(shape, at, tolerance)?.let { index ->
                _sketch.value = current.copy(selectedPoint = index)
                return
            }
            if (Geometry.distance(shape, at) <= tolerance) {
                val insertAt = Geometry.nearestSegment(shape, at) + 1
                val point = if (current.options.snapToGrid) Geometry.snap(at) else at
                val updated = shape.copy(
                    points = shape.points.toMutableList().also { it.add(insertAt, point) },
                    corners = shape.corners.toMutableList().also { it.add(insertAt, false) },
                )
                commitShapes(current.shapes.toMutableList().also { it[current.selectedShape!!] = updated })
                _sketch.value = _sketch.value?.copy(selectedPoint = insertAt)
                return
            }
        }
        val hit = Geometry.hitTarget(current.shapes, at, tolerance)?.takeIf { current.shapes[it].stroke }
        _sketch.value = current.copy(selectedShape = hit, selectedPoint = null)
    }

    fun deleteSelectedPoint() {
        val current = _sketch.value ?: return
        val shapeIndex = current.selectedShape ?: return
        val index = current.selectedPoint ?: return
        val shape = current.shapes.getOrNull(shapeIndex) ?: return
        if (shape.points.size <= if (shape.closed) 3 else 2) return
        val updated = shape.copy(
            points = shape.points.filterIndexed { i, _ -> i != index },
            corners = shape.corners.filterIndexed { i, _ -> i != index },
        )
        commitShapes(current.shapes.toMutableList().also { it[shapeIndex] = updated })
        _sketch.value = _sketch.value?.copy(selectedPoint = null)
    }

    /** Switches the selected point between a sharp corner and a smooth curve. */
    fun toggleSelectedCorner() {
        val current = _sketch.value ?: return
        val shapeIndex = current.selectedShape ?: return
        val index = current.selectedPoint ?: return
        val shape = current.shapes.getOrNull(shapeIndex) ?: return
        val updated = shape.copy(corners = shape.corners.toMutableList().also { it[index] = !it[index] })
        commitShapes(current.shapes.toMutableList().also { it[shapeIndex] = updated })
    }

    /**
     * Fills the innermost area around [at]: a closed shape, or an area closed off by separate
     * lines meeting end to end (stored as a fill-only region under the lines).
     */
    private fun fillAt(at: Pt) {
        val current = _sketch.value ?: return
        val shapes = current.shapes
        val index = Geometry.fillTarget(shapes, at)
        val region = Geometry.enclosedRegion(shapes, at)
        val regionWins = region != null &&
            (index == null || Geometry.polygonArea(region) < Geometry.area(shapes[index]))
        when {
            regionWins -> {
                val color = current.fillColor ?: return
                val fillShape = Shape(region!!, List(region.size) { true }, closed = true, fill = color, stroke = false)
                commitShapes(listOf(fillShape) + shapes)
            }
            index != null -> {
                val target = shapes[index]
                if (target.fill == current.fillColor) return
                commitShapes(
                    if (!target.stroke && current.fillColor == null) {
                        shapes.filterIndexed { i, _ -> i != index }
                    } else {
                        shapes.toMutableList().also { it[index] = target.copy(fill = current.fillColor) }
                    }
                )
            }
        }
    }

    fun undo() {
        if (_garment.value != null) return stepGarment(garmentUndo, garmentRedo)
        val current = _sketch.value ?: return
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(current.shapes)
        setShapes(previous)
        clearSelection()
    }

    fun redo() {
        if (_garment.value != null) return stepGarment(garmentRedo, garmentUndo)
        val current = _sketch.value ?: return
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(current.shapes)
        setShapes(next)
        clearSelection()
    }

    fun clearCanvas() {
        val current = _sketch.value ?: return
        if (current.shapes.isNotEmpty()) commitShapes(emptyList())
        clearSelection()
    }

    /** Creates a note named after the open design and links it. */
    fun createLinkedNote() {
        val current = _sketch.value ?: return
        viewModelScope.launch {
            val noteId = notes.create()
            notes.save(noteId, current.name.ifBlank { "Design notes" }, "")
            designs.update(current.id) { it.copy(noteId = noteId) }
            _sketch.value = _sketch.value?.takeIf { it.id == current.id }?.copy(noteId = noteId)
        }
    }

    fun unlinkNote() = updateOpen(persist = true) { it.copy(noteId = null) }

    /** Writes the open design now (on close, or the app going to the background). */
    fun flush() {
        _garment.value?.let { g ->
            saveJob?.cancel()
            saveJob = null
            viewModelScope.launch { persistGarment(g) }
            return
        }
        val current = _sketch.value ?: return
        saveJob?.cancel()
        saveJob = null
        viewModelScope.launch { persist(current) }
    }

    /** Saves the open design, or deletes it if nothing was drawn, named or linked. */
    private fun leaveCurrent() {
        if (_garment.value != null) { flush(); return }
        val current = _sketch.value ?: return
        if (current.name.isBlank() && current.shapes.isEmpty() && current.noteId == null && current.stage == Stage.IDEA) {
            saveJob?.cancel()
            saveJob = null
            viewModelScope.launch { designs.delete(current.id) }
        } else {
            flush()
        }
    }

    private suspend fun load(id: Long) {
        var design = designs.get(id) ?: return
        // A linked note that was deleted (e.g. left blank) shouldn't leave a dangling link.
        if (design.noteId != null && notes.get(design.noteId!!) == null) {
            designs.update(id) { it.copy(noteId = null) }
            design = design.copy(noteId = null)
        }
        undoStack.clear()
        redoStack.clear()
        garmentUndo.clear()
        garmentRedo.clear()
        val decoded = if (Garments.isGarment(design.shapes)) Garments.decode(design.shapes) else null
        // Follow the profile if it was re-measured since.
        val g = decoded?.let { gg -> _profiles.value.firstOrNull { it.id == gg.profileId }?.takeIf { it.body != gg.body }?.let { Garments.applyProfile(gg, it) } ?: gg }
        if (g != null) {
            _sketch.value = null
            _garment.value = GarmentDraft(design.id, design.name, design.stage, design.noteId, g)
            savedState[KEY_OPEN_ID] = design.id
            return
        }
        _garment.value = null
        _sketch.value = SketchState(
            id = design.id,
            name = design.name,
            stage = design.stage,
            noteId = design.noteId,
            shapes = SketchCodec.decode(design.shapes),
        )
        savedState[KEY_OPEN_ID] = design.id
    }

    private fun commitShapes(shapes: List<Shape>) {
        val current = _sketch.value ?: return
        undoStack.addLast(current.shapes)
        if (undoStack.size > MAX_UNDO) undoStack.removeFirst()
        redoStack.clear()
        setShapes(shapes)
    }

    private fun setShapes(shapes: List<Shape>) {
        val current = _sketch.value ?: return
        _sketch.value = current.copy(
            shapes = shapes,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
        )
        scheduleSave()
    }

    private fun updateOpen(persist: Boolean, change: (SketchState) -> SketchState) {
        val current = _sketch.value ?: return
        val updated = change(current)
        _sketch.value = updated
        if (persist) viewModelScope.launch { persist(updated) }
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(AUTOSAVE_DELAY_MS)
            _garment.value?.let { persistGarment(it) }
            _sketch.value?.let { persist(it) }
        }
    }

    private suspend fun persistGarment(d: GarmentDraft) {
        val encoded = Garments.encode(d.garment)
        designs.update(d.id) { it.copy(name = d.name, stage = d.stage, noteId = d.noteId, shapes = encoded) }
    }

    private suspend fun persist(state: SketchState) {
        val encoded = SketchCodec.encode(state.shapes)
        designs.update(state.id) {
            it.copy(name = state.name, stage = state.stage, noteId = state.noteId, shapes = encoded)
        }
    }

    companion object {
        const val AUTOSAVE_DELAY_MS = 400L
        private const val MAX_UNDO = 100
        private const val KEY_OPEN_ID = "designOpenId"
        private const val KEY_FILTER = "designStageFilter"
        const val MILL_HISTORY = 12

        fun factory(
            designs: DesignRepository,
            notes: NoteRepository,
            profiles: ProfileStore = InMemoryProfileStore(),
            swatches: ProfileStore = InMemoryProfileStore(),
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { DesignsViewModel(designs, notes, createSavedStateHandle(), profiles, swatches) }
            }
    }
}
