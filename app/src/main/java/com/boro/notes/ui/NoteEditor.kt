package com.boro.notes.ui

import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import com.boro.notes.notes.PaperPattern
import com.boro.notes.notes.PaperColor
import com.boro.notes.notes.Paper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.boro.notes.notes.Block
import com.boro.notes.notes.BoxFill
import com.boro.notes.notes.CheckBlock
import com.boro.notes.notes.ColumnsBlock
import com.boro.notes.notes.DividerBlock
import com.boro.notes.notes.DrawingBlock
import com.boro.notes.notes.ImageBlock
import com.boro.notes.notes.NoteDoc
import com.boro.notes.notes.TableBlock
import com.boro.notes.notes.TextBlock
import com.boro.notes.notes.TextKind
import com.mohamedrejeb.richeditor.model.RichTextState
import androidx.compose.ui.text.rememberTextMeasurer
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop

const val TAG_NOTE_EDITOR = "noteEditor"
const val TAG_FORMAT_BAR = "formatBar"
const val TAG_NOTE_TABLE = "noteTable"
const val TAG_NOTE_COLUMNS = "noteColumns"
const val TAG_NOTE_CHECK = "noteCheck"
const val TAG_NOTE_BLANK = "noteBlank"
const val TAG_NOTE_PAPER = "notePaper"

/** How many steps back a page remembers while it's open. */
private const val MAX_UNDO = 60


/**
 * The formatted note body: rich text, checklists, tables, columns and dividers, with a compact
 * formatting bar. Reports every change (debounced) as document JSON plus plain text.
 */
@Composable
internal fun NoteEditor(
    note: EditorState,
    onChange: (content: String, plain: String) -> Unit,
    wide: Boolean,
    modifier: Modifier = Modifier,
    /** Shown above the body on the same paper (the title field). */
    header: @Composable () -> Unit = {},
    /** Put the formatting bar at the top, holding [barStart] and [barEnd] (inner screen). */
    toolbarAtTop: Boolean = false,
    barStart: @Composable () -> Unit = {},
    barEnd: @Composable () -> Unit = {},
    /** False hides the formatting bar (e.g. the journal's book view with formatting tucked away). */
    showToolbar: Boolean = true,
    /** Reading only: nothing can be typed, drawn or changed. */
    readOnly: Boolean = false,
    /** Hands out the editor, for a formatting bar shown somewhere else (the journal's book view). */
    onEditor: (DocEditor) -> Unit = {},
) {
    // The editor owns the document once a note is open; reload only when another note opens.
    key(note.id) {
        NoteEditorContent(note, onChange, wide, modifier, header, toolbarAtTop, barStart, barEnd, showToolbar && !readOnly, readOnly, onEditor)
    }
}

/** Editor state for one open note: the document plus a rich text state per text area. */
internal class DocEditor(initial: NoteDoc) {
    var doc by mutableStateOf(initial)
        private set
    /** Rich text areas keyed by block id, or "blockId#column" for columns. */
    val rich = HashMap<String, RichTextState>()
    /** What has focus: a block id, "id#column" or "id@row,col" for a table cell. */
    var focused by mutableStateOf<String?>(null)
    /** A block to focus as soon as it's on screen (e.g. a new checklist item). */
    var pendingFocus by mutableStateOf<String?>(null)
    /** Pen for drawing blocks. */
    var inkColor by mutableStateOf(INK_COLORS[0])
    var inkWidth by mutableStateOf(3f)
    var eraser by mutableStateOf(false)
    /** The drawing open in the paint overlay (new or existing), or null. */
    var sketching by mutableStateOf<DrawingBlock?>(null)
    /** Width of the page's writing area in dp, so the overlay canvas matches where the drawing will sit. */
    var pageWidthDp by mutableStateOf(0f)
    /** Reading only: typing, drawing and selecting blocks are off. */
    var readOnly by mutableStateOf(false)

    /** The photo or drawing being dragged, or null. */
    var drag by mutableStateOf<BlockDrag?>(null)
    val map = PageMap()
    /** The block just moved with the arrows (and a count, so each move is new), to keep it on screen. */
    var stepped by mutableStateOf<Pair<String, Int>?>(null)
    /** A photo's corner is being dragged to resize it. */
    var sizing by mutableStateOf(false)
    /** A finger is moving or resizing something on the page, so it isn't turning it. */
    val handling get() = drag != null || sizing
    /** The photo open in the crop screen (its block id), or null. */
    var cropping by mutableStateOf<String?>(null)

    /** Undo: the page as it was at each pause, oldest first, how it is now, and what was undone. */
    private val past = ArrayDeque<NoteDoc>()
    private val undone = ArrayDeque<NoteDoc>()
    private var present: NoteDoc = initial
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    init {
        ensureStates(initial)
        present = snapshot()
    }

    /** Notes the page as it is now as a step to undo to, if it changed. Returns it. */
    fun settle(): NoteDoc {
        val now = snapshot()
        if (now != present) {
            past.addLast(present)
            if (past.size > MAX_UNDO) past.removeFirst()
            undone.clear()
            present = now
            showUndo()
        }
        return now
    }

    fun undo() {
        settle()
        val back = past.removeLastOrNull() ?: return
        undone.addLast(present)
        restore(back)
    }

    fun redo() {
        settle()
        val next = undone.removeLastOrNull() ?: return
        past.addLast(present)
        restore(next)
    }

    private fun showUndo() {
        canUndo = past.isNotEmpty()
        canRedo = undone.isNotEmpty()
    }

    /** Puts the page back to [d]. Texts that stay keep their field, so the keyboard stays up too. */
    private fun restore(d: NoteDoc) {
        val now = snapshot()
        update(d)
        letGo()
        for (b in d.blocks) {
            val was = now.blocks.firstOrNull { it.id == b.id } ?: continue
            when {
                b is TextBlock && (was as? TextBlock)?.html != b.html -> reload(b.id, b.html)
                b is ColumnsBlock -> b.columns.forEachIndexed { i, html ->
                    if ((was as? ColumnsBlock)?.columns?.getOrNull(i) != html) reload("${b.id}#$i", html)
                }
            }
        }
        if (d.blocks.none { it.id == focusedBlockId }) focused = null
        // Read back rather than taken as is: the text may write the same words a little differently.
        present = snapshot()
        showUndo()
    }

    private fun reload(key: String, html: String) {
        rich[key]?.let { if (html.isEmpty()) it.clear() else it.setHtml(html) }
    }

    private fun ensureStates(d: NoteDoc) {
        for (b in d.blocks) when (b) {
            is TextBlock -> rich.getOrPut(b.id) {
                RichTextState().apply { if (b.text != null) setText(b.text) else if (b.html.isNotEmpty()) setHtml(b.html) }
            }
            is ColumnsBlock -> b.columns.forEachIndexed { i, html ->
                rich.getOrPut("${b.id}#$i") { RichTextState().apply { if (html.isNotEmpty()) setHtml(html) } }
            }
            else -> Unit
        }
    }

    fun update(d: NoteDoc) {
        ensureStates(d)
        doc = d
    }

    /** Takes a document whose texts were split or joined, and lets go of the texts that are gone. */
    private fun rearrange(d: NoteDoc) {
        settle()
        update(d)
        letGo()
    }

    private fun letGo() {
        rich.keys.retainAll { key -> doc.blocks.any { it.id == key.substringBefore('#') } }
    }

    /** Takes a photo, table, drawing or divider off the page. */
    fun delete(id: String) {
        rearrange(snapshot().delete(id))
        focused = null
    }

    /** Which line of a text (by its [starts]) the character at [at] is on. */
    private fun lineAt(starts: List<Int>, at: Int) = starts.indexOfLast { it <= at }.coerceAtLeast(0)

    /** Gives the line the cursor is on, or every line with something selected, the style [kind]. */
    fun restyle(kind: TextKind) {
        val id = focused ?: return
        val state = rich[id] ?: return
        val starts = lineStarts(id)
        val sel = state.selection
        val first = lineAt(starts, sel.min)
        // A selection that stops right at the start of a line doesn't include that line.
        val last = lineAt(starts, if (sel.collapsed) sel.max else sel.max - 1)
        val (d, line) = snapshot().restyle(id, first, last, kind) ?: return
        rearrange(d)
        reload(id, (d.blocks.first { it.id == id } as TextBlock).html)
        select(id, line, sel.min - starts.getOrElse(first) { 0 }, sel.max - sel.min)
    }

    /** Puts the cursor [from] characters into line [line] of the text [id], selecting [length]. */
    private fun select(id: String, line: Int, from: Int, length: Int = 0) {
        val state = rich[id] ?: return
        val end = state.annotatedString.text.length
        val at = (lineStarts(id).getOrElse(line) { 0 } + from).coerceIn(0, end)
        state.selection = TextRange(at, (at + length).coerceIn(at, end))
    }

    /** Backspace at the very start of a text right under another one: its first line joins the line above. */
    fun joinAbove(id: String): Boolean {
        val (d, line) = snapshot().joinUp(id) ?: return false
        rearrange(d)
        reload(id, (d.blocks.first { it.id == id } as TextBlock).html)
        val at = lineStarts(id).getOrElse(line) { 0 }
        // Both lines are in one text now: take out the break between them.
        if (at > 0) rich[id]?.removeTextRange(TextRange(at - 1, at))
        rich[id]?.selection = TextRange((at - 1).coerceAtLeast(0))
        return true
    }

    /** Enter after a title or heading: the new line is ordinary writing, not another heading. */
    fun leaveHeading(id: String) {
        val state = rich[id] ?: return
        val end = state.annotatedString.text.length
        val starts = lineStarts(id)
        if (starts.size < 2 || starts.last() != end || state.selection != TextRange(end)) return
        state.removeTextRange(TextRange(end - 1, end))
        val i = doc.indexOf(id)
        val next = doc.blocks.getOrNull(i + 1) as? TextBlock
        if (next != null && i + 1 == doc.blocks.lastIndex && next.kind == TextKind.BODY && rich[next.id]?.annotatedString?.text.isNullOrEmpty()) {
            focusEnd(next.id)
        } else {
            val line = TextBlock(NoteDoc.newId())
            update(doc.insertAfter(id, line))
            pendingFocus = line.id
        }
    }

    /** The arrows: moves block [id] past one line of text or one other block. */
    fun step(id: String, down: Boolean) {
        rearrange(snapshot().step(id, down))
        stepped = id to (stepped?.second ?: 0) + 1
    }

    fun startDrag(id: String, ghost: ImageBitmap?) {
        focused = id
        drag = BlockDrag(id, snapshot(), ghost)
    }

    /** The finger is now at [finger] in the window: finds the nearest gap to drop in. */
    fun dragTo(finger: Offset) {
        val d = drag ?: return
        val page = map.page?.takeIf { it.isAttached } ?: return
        d.finger = finger
        d.at = page.windowToLocal(finger)
        val (sides, gaps) = map.drops(this, d).partition { it.x != null }
        d.drop = sides.filter { d.at.y in it.y..it.bottom }.minByOrNull { kotlin.math.abs(it.x!! - d.at.x) }
            ?: gaps.minByOrNull { kotlin.math.abs(it.y - d.at.y) }
    }

    fun endDrag() {
        val d = drag ?: return
        drag = null
        d.drop?.let { rearrange(snapshot().moveTo(d.id, it.spot)) }
    }

    /** Where each line (paragraph) of text [key] starts in its characters. */
    fun lineStarts(key: String): List<Int> = rich[key]?.annotatedString?.paragraphStyles.orEmpty().map { it.start }.sorted()

    /** [block] put into the note under the line the cursor is on, or after the selected block. */
    private fun insertedAtCursor(block: Block): NoteDoc {
        val id = focusedBlockId
        val text = doc.blocks.firstOrNull { it.id == id } as? TextBlock ?: return doc.insertAfter(id, block)
        val cursor = rich[text.id]?.selection?.max ?: return doc.insertAfter(id, block)
        val line = lineStarts(text.id).indexOfLast { it <= cursor }.coerceAtLeast(0)
        return snapshot().insertInText(text.id, line, block)
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Block> latest(b: T): T = (doc.blocks.firstOrNull { it.id == b.id } as? T) ?: b

    val focusedBlockId: String? get() = focused?.substringBefore('#')?.substringBefore('@')

    val activeRich: RichTextState? get() = focused?.let { rich[it] }

    /** The current document with all rich text written out as HTML. */
    fun snapshot(): NoteDoc = doc.copy(blocks = doc.blocks.map { b ->
        when (b) {
            is TextBlock -> rich[b.id]?.let { b.copy(html = it.toHtml(), text = null) } ?: b
            is ColumnsBlock -> b.copy(columns = b.columns.mapIndexed { i, h -> rich["${b.id}#$i"]?.toHtml() ?: h })
            else -> b
        }
    })

    fun plain(): String = doc.blocks.joinToString("\n") { b ->
        when (b) {
            is TextBlock -> rich[b.id]?.annotatedString?.text ?: ""
            is CheckBlock -> b.text
            is TableBlock -> b.rows.joinToString("\n") { it.joinToString("  ") }
            is ColumnsBlock -> b.columns.indices.joinToString("\n") { rich["${b.id}#$it"]?.annotatedString?.text ?: "" }
            is DividerBlock -> ""
            is ImageBlock -> b.caption
            is DrawingBlock -> b.caption
        }
    }.trim()

    /**
     * Adds a block under the cursor's line, or after the focused block. From the formatting bar the new block is only selected
     * (so its menus show) and the keyboard stays shut; typing into it is one tap away.
     * [keyboard] moves real focus there, for flows that are already typing (checklist Enter).
     */
    /** Puts a drawing from the overlay into the note: replaces it if it's already there, else inserts it. */
    fun saveDrawing(d: DrawingBlock) {
        if (doc.blocks.any { it.id == d.id }) update(doc.replace(d))
        else rearrange(insertedAtCursor(d))
        focused = null
        sketching = null
        eraser = false
    }

    fun insert(block: Block, focusKey: String = block.id, keyboard: Boolean = false) {
        rearrange(insertedAtCursor(block))
        if (keyboard) pendingFocus = focusKey else focused = focusKey
    }

    /** Adds photos one after the other where the cursor is, and selects the last. */
    fun insertPhotos(photos: List<ImageBlock>) {
        if (photos.isEmpty()) return
        var d = insertedAtCursor(photos.first())
        photos.zipWithNext { above, photo -> d = d.insertAfter(above.id, photo) }
        rearrange(d)
        focused = photos.last().id
    }

    /** Where typing continues at the end of [b], or null for a block you can't type in. */
    fun endKey(b: Block): String? = when (b) {
        is TextBlock, is CheckBlock -> b.id
        is ColumnsBlock -> "${b.id}#${b.columns.lastIndex}"
        is TableBlock -> "${b.id}@${b.rowCount - 1},${b.columnCount - 1}"
        is DividerBlock, is ImageBlock, is DrawingBlock -> null
    }

    /** Where the cursor goes in a checklist item the next time it's shown: (block id, offset). */
    var checkCursor by mutableStateOf<Pair<String, Int>?>(null)

    /** Moves the cursor (and keyboard) to the end of [key]. */
    fun focusEnd(key: String) {
        rich[key]?.let { it.selection = TextRange(it.annotatedString.text.length) }
        (doc.blocks.firstOrNull { it.id == key } as? CheckBlock)?.let { checkCursor = key to it.text.length }
        pendingFocus = key
    }

    /** Tapping the blank space under the note: continue typing on the last line. */
    fun focusLast() {
        val last = doc.blocks.lastOrNull()
        if (last is TextBlock || last is CheckBlock) {
            endKey(last)?.let(::focusEnd)
            return
        }
        // Under a photo, drawing, table or columns: start a fresh line there and open the keyboard.
        val line = TextBlock(NoteDoc.newId())
        update(doc.copy(blocks = doc.blocks + line))
        focused = null
        pendingFocus = line.id
    }

    /**
     * Backspace in an empty line or checklist item: the blank goes away and the cursor moves to
     * the end of what's above. Right under a divider, the divider goes instead.
     * Returns false when there's nothing to remove, so the key is handled as usual.
     */
    fun backspaceEmpty(b: Block): Boolean {
        val i = doc.indexOf(b.id)
        if (i <= 0) return false
        val above = doc.blocks[i - 1]
        if (above is DividerBlock) {
            update(doc.remove(above.id))
            return true
        }
        val target = doc.blocks.take(i).asReversed().firstNotNullOfOrNull(::endKey) ?: return false
        val isLast = i == doc.blocks.lastIndex
        // The last line under a table or columns is always kept, so there's somewhere to type.
        if (!(isLast && b is TextBlock && above !is TextBlock)) {
            update(doc.remove(b.id))
            rich.remove(b.id)
        }
        focusEnd(target)
        return true
    }

    /**
     * Backspace at the very start of a checklist item, like any other editor:
     * an empty item goes (the cursor moves up to the end of the line above); words join the item
     * above when that's a checklist item too; otherwise the checkbox goes and the words stay
     * as an ordinary line.
     */
    fun backspaceCheck(b: CheckBlock) {
        val i = doc.indexOf(b.id)
        if (i < 0) return
        if (b.text.isEmpty() && backspaceEmpty(b)) return
        val above = doc.blocks.getOrNull(i - 1)
        if (above is CheckBlock) {
            update(doc.replace(above.copy(text = above.text + b.text)).remove(b.id))
            checkCursor = above.id to above.text.length
            pendingFocus = above.id
            return
        }
        val line = TextBlock(NoteDoc.newId(), text = b.text)
        update(doc.copy(blocks = doc.blocks.map { if (it.id == b.id) line else it }))
        rich[line.id]?.selection = TextRange(0)
        focused = null
        pendingFocus = line.id
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun NoteEditorContent(
    note: EditorState,
    onChange: (String, String) -> Unit,
    wide: Boolean,
    modifier: Modifier,
    header: @Composable () -> Unit,
    toolbarAtTop: Boolean,
    barStart: @Composable () -> Unit,
    barEnd: @Composable () -> Unit,
    showToolbar: Boolean,
    readOnly: Boolean,
    onEditor: (DocEditor) -> Unit,
) {
    val editor = remember { DocEditor(NoteDoc.load(note.content, note.body)) }
    LaunchedEffect(editor) { onEditor(editor) }
    SideEffect {
        if (editor.readOnly != readOnly) {
            editor.readOnly = readOnly
            if (readOnly) editor.focused = null
        }
    }
    val latestOnChange by rememberUpdatedState(onChange)

    // Save shortly after typing stops.
    LaunchedEffect(editor) {
        snapshotFlow {
            val d = editor.doc
            d to d.blocks.flatMap { b ->
                when (b) {
                    is TextBlock -> listOfNotNull(editor.rich[b.id]?.annotatedString)
                    is ColumnsBlock -> b.columns.indices.mapNotNull { editor.rich["${b.id}#$it"]?.annotatedString }
                    else -> emptyList()
                }
            }
        }
            .drop(1)
            .debounce(300)
            .collect { latestOnChange(editor.settle().encode(), editor.plain()) }
    }

    val paper = editor.doc.paper
    val lined = paper.pattern != PaperPattern.PLAIN
    Column(modifier) {
        if (toolbarAtTop && showToolbar) FormattingBar(editor, atTop = true, start = barStart, end = barEnd)
        else if (toolbarAtTop) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            barStart(); Spacer(Modifier.weight(1f)); barEnd()
        }
        PaperTheme(paper) {
          // The page is at least as tall as the screen, so paper and lines always reach the bottom.
          BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { editor.map.window = it }) {
            val pageHeight = maxHeight
            val scroll = rememberScrollState()
            DragScroller(editor, scroll)
            Column(
                Modifier
                    .fillMaxSize()
                    .background(paper.color.argb?.let { Color(it) } ?: Color.Transparent)
                    .verticalScroll(scroll)
                    .testTag(TAG_NOTE_PAPER),
            ) {
                header()
                val bodyStyle = richTextStyle(TextKind.BODY)
                val lineHeight = with(LocalDensity.current) { bodyStyle.lineHeight.toDp() }
                // The ruled lines follow the text's real spacing, measured the way the editor lays it
                // out (one paragraph per line), rather than a worked-out figure that can drift from it.
                val measurer = rememberTextMeasurer()
                val pitch = remember(bodyStyle, measurer) {
                    runCatching {
                        val sample = RichTextState().apply { setText(List(40) { "Ag" }.joinToString("\n")) }.annotatedString
                        val r = measurer.measure(sample, bodyStyle)
                        if (r.lineCount < 2) null else (r.getLineBottom(r.lineCount - 1) - r.getLineTop(0)) / r.lineCount
                    }.getOrNull()
                }
                val start = if (paper.margin) 40.dp else 16.dp
                val editorDensity = LocalDensity.current.density
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = pageHeight)
                        .onGloballyPositioned { editor.map.page = it }
                        .showDrag(editor, MaterialTheme.colorScheme.primary)
                        .paperLines(paper, lineHeight, pitch, top = 8.dp, marginX = if (paper.margin) 30.dp else null)
                        .padding(start = start, end = 16.dp, top = 8.dp, bottom = 8.dp)
                        .onSizeChanged { editor.pageWidthDp = it.width / editorDensity }
                        .testTag(TAG_NOTE_EDITOR),
                    // On lined paper, text blocks sit flush so they stay on the lines.
                    verticalArrangement = Arrangement.spacedBy(if (lined) 0.dp else 6.dp),
                ) {
                    val rows = editor.doc.rows()
                    val pairs = rows.filter { it.size > 1 }.flatten().mapTo(HashSet()) { it.id }
                    PageRows(rows.map { it.size }, if (lined) 0.dp else 6.dp) {
                      editor.doc.blocks.forEachIndexed { index, block ->
                        key(block.id) {
                          BlockPlace(editor, block.id) {
                            when (block) {
                                is TextBlock -> TextBlockView(editor, block, placeholder = index == 0 && editor.doc.blocks.size == 1)
                                is CheckBlock -> CheckBlockView(editor, block)
                                is TableBlock -> TableBlockView(editor, block, wide)
                                is ColumnsBlock -> ColumnsBlockView(editor, block, wide)
                                is DividerBlock -> DividerBlockView(editor, block)
                                is ImageBlock -> ImageBlockView(editor, block, paired = block.id in pairs)
                                is DrawingBlock -> DrawingBlockView(editor, block)
                            }
                          }
                        }
                      }
                    }
                    // Blank space under the note, down to the bottom of the page and a little past it
                    // (so the last line can scroll up from behind the keyboard). Tap it to keep typing.
                    val tapToType = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { if (!editor.readOnly) editor.focusLast() }
                    Box(Modifier.fillMaxWidth().weight(1f).then(tapToType).testTag(TAG_NOTE_BLANK))
                    Box(Modifier.fillMaxWidth().height(lineHeight * 6).then(tapToType))
                }
            }
          }
        }
        if (!toolbarAtTop && showToolbar) FormattingBar(editor)
    }
    editor.cropping?.let { id ->
        val photo = editor.doc.blocks.firstOrNull { it.id == id } as? ImageBlock
        if (photo == null) SideEffect { editor.cropping = null }
        else PhotoCropDialog(
            photo.file, photo.crop,
            onDone = { crop -> editor.update(editor.doc.replace(editor.latest(photo).copy(crop = crop))); editor.cropping = null },
            onCancel = { editor.cropping = null },
        )
    }
    editor.sketching?.let { d ->
        DrawingOverlay(editor, d, onDone = { editor.saveDrawing(it) }, onCancel = { editor.sketching = null; editor.eraser = false })
    }
}

/**
 * The page's blocks top to bottom, with two small photos in a row laid side by side. One flat
 * layout (not a Row inside the Column) so a photo keeps its picture when it joins or leaves a pair.
 */
@Composable
private fun PageRows(rows: List<Int>, spacing: Dp, content: @Composable () -> Unit) {
    Layout(content, Modifier.fillMaxWidth()) { blocks, constraints ->
        val width = constraints.maxWidth
        val between = 10.dp.roundToPx()
        val full = constraints.copy(minWidth = 0, minHeight = 0)
        val cell = (width * ImageBlock.SMALL).toInt()
        var next = 0
        val placed = rows.map { n ->
            blocks.subList(next, next + n).map { it.measure(if (n == 1) full else full.copy(minWidth = cell, maxWidth = cell)) }.also { next += n }
        }
        val gap = spacing.roundToPx()
        val height = placed.sumOf { row -> row.maxOf { it.height } } + gap * (placed.size - 1).coerceAtLeast(0)
        layout(width, height) {
            var y = 0
            for (row in placed) {
                var x = if (row.size == 1) 0 else (width - row.sumOf { it.width } - between * (row.size - 1)) / 2
                for (p in row) { p.placeRelative(x, y); x += p.width + between }
                y += row.maxOf { it.height } + gap
            }
        }
    }
}

/** Holds one block: notes where it is for dragging, and follows it when the arrows move it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BlockPlace(editor: DocEditor, id: String, content: @Composable () -> Unit) {
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(editor.stepped) {
        if (editor.stepped?.first == id) {
            withFrameNanos { } // once it's laid out in its new place
            bring.bringIntoView()
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bring)
            .onGloballyPositioned { editor.map.blocks[id] = it }
            .graphicsLayer { alpha = if (editor.drag?.id == id) 0.35f else 1f },
    ) { content() }
}

/** Recolours the note's content for its paper; the default paper follows the app theme. */
@Composable
internal fun PaperTheme(paper: Paper, content: @Composable () -> Unit) {
    val argb = paper.color.argb
    if (argb == null) {
        content()
        return
    }
    val cs = MaterialTheme.colorScheme
    val ink = if (paper.color.dark) Color(0xFFF1EEE8) else Color(0xFF1F1B16)
    val base = Color(argb)
    fun shade(a: Float) = ink.copy(alpha = a).compositeOver(base)
    MaterialTheme(
        // Menus, popups and cards drawn on this paper take its colour too, so their ink stays readable
        // (in dark mode they used to be dark panels with the paper's dark ink on them).
        colorScheme = cs.copy(
            surface = base,
            background = base,
            surfaceBright = base,
            surfaceDim = shade(0.08f),
            surfaceContainerLowest = base,
            surfaceContainerLow = shade(0.03f),
            surfaceContainer = shade(0.05f),
            surfaceContainerHighest = shade(0.12f),
            surfaceVariant = shade(0.08f),
            onBackground = ink,
            onSurface = ink,
            onSurfaceVariant = ink.copy(alpha = 0.6f),
            outline = ink.copy(alpha = 0.45f),
            outlineVariant = ink.copy(alpha = 0.25f),
            surfaceContainerHigh = ink.copy(alpha = 0.07f),
            primary = if (paper.color.dark) Color(0xFFB8C7FF) else Color(0xFF3B5BA9),
        ),
        content = content,
    )
}

/**
 * Draws the paper's lines behind the note. Ruled lines fall at the bottom of each body text line
 * ([lineHeight] apart, starting [top] down), so writing sits on them like a notebook.
 */
@Composable
private fun Modifier.paperLines(paper: Paper, lineHeight: Dp, pitch: Float?, top: Dp, marginX: Dp?): Modifier {
    val ink = MaterialTheme.colorScheme.onSurface
    val marginColor = Color(0xFFE57373)
    return drawBehind {
        // The measured spacing of the text's lines; else whole pixels, as text rounds its lines.
        val step = pitch?.takeIf { it > 0f } ?: kotlin.math.ceil(lineHeight.toPx())
        val y0 = top.toPx()
        val thin = 1.dp.toPx()
        val line = ink.copy(alpha = 0.14f)
        fun horizontal(gap: Float, color: Color) {
            var y = y0 + gap
            while (y < size.height) { drawLine(color, Offset(0f, y), Offset(size.width, y), thin); y += gap }
        }
        fun vertical(gap: Float, color: Color) {
            var x = gap
            while (x < size.width) { drawLine(color, Offset(x, y0), Offset(x, size.height), thin); x += gap }
        }
        when (paper.pattern) {
            PaperPattern.PLAIN -> Unit
            PaperPattern.RULED -> horizontal(step, line)
            PaperPattern.GRID -> { horizontal(step, line); vertical(step, line) }
            PaperPattern.GRAPH -> {
                horizontal(step / 2, ink.copy(alpha = 0.07f)); vertical(step / 2, ink.copy(alpha = 0.07f))
                horizontal(step * 2, line); vertical(step * 2, line)
            }
            PaperPattern.DOTS -> {
                val r = 1.4.dp.toPx()
                var y = y0 + step
                while (y < size.height) {
                    var x = step
                    while (x < size.width) { drawCircle(ink.copy(alpha = 0.3f), r, Offset(x, y)); x += step }
                    y += step
                }
            }
        }
        marginX?.let { m -> drawLine(marginColor.copy(alpha = 0.6f), Offset(m.toPx(), 0f), Offset(m.toPx(), size.height), thin) }
    }
}

@Composable
private fun Modifier.trackFocus(editor: DocEditor, key: String): Modifier {
    val requester = remember { FocusRequester() }
    // Ask for the keyboard whenever a line takes focus: after the photo picker (another screen)
    // the window can come back without it, so a tap focused the line but no keyboard opened.
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(editor.pendingFocus) {
        if (editor.pendingFocus == key) {
            runCatching { requester.requestFocus() }
            editor.pendingFocus = null
        }
    }
    return this
        .focusRequester(requester)
        .onFocusChanged {
            if (it.isFocused) {
                editor.focused = key
                if (!editor.readOnly) keyboard?.show()
            }
        }
}

@Composable
internal fun richTextStyle(kind: TextKind): TextStyle {
    val t = MaterialTheme.typography
    val base = when (kind) {
        TextKind.TITLE -> t.headlineMedium.copy(fontWeight = FontWeight.Bold)
        TextKind.HEADING -> t.titleLarge.copy(fontWeight = FontWeight.SemiBold)
        TextKind.SUBHEADING -> t.titleMedium.copy(fontWeight = FontWeight.Medium)
        TextKind.QUOTE -> t.bodyLarge.copy(fontStyle = FontStyle.Italic)
        TextKind.BODY -> t.bodyLarge
    }
    return base.copy(color = MaterialTheme.colorScheme.onSurface).onWholePixels()
}

/**
 * Snaps the line height to whole pixels. Text rounds each line up to a whole pixel, so a line
 * height of e.g. 62.6 px would set every line 0.4 px lower than the paper's ruled lines, and after
 * ten or so lines the writing would sit visibly off them. Just under the whole pixel, so rounding
 * up lands exactly on it.
 */
@Composable
private fun TextStyle.onWholePixels(): TextStyle {
    if (!lineHeight.isSp) return this
    val density = LocalDensity.current
    val whole = with(density) { kotlin.math.round(lineHeight.toPx()) }
    return copy(lineHeight = with(density) { (whole - 0.002f).toSp() })
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RichArea(
    editor: DocEditor,
    key: String,
    style: TextStyle,
    placeholder: String?,
    modifier: Modifier = Modifier,
    /** Called on backspace while the area is empty; return true if handled. */
    onEmptyBackspace: (() -> Boolean)? = null,
    /** Called on backspace at the very start of an area with words in it; return true if handled. */
    onStartBackspace: (() -> Boolean)? = null,
    /** Space inside the field (still tappable), e.g. for boxed columns. */
    contentPadding: Dp = 0.dp,
) {
    val state = editor.rich[key] ?: return
    // Keep the cursor on screen while typing: the page scrolls as text grows past the bottom.
    val bringIntoView = remember { BringIntoViewRequester() }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val lineGap = with(LocalDensity.current) { 32.dp.toPx() }
    // ...and again once the keyboard has slid up, so the line being written sits just above it.
    val keyboard = rememberKeyboardHeight()
    LaunchedEffect(state, editor.focused == key) {
        if (editor.focused != key) return@LaunchedEffect
        var lastKeyboard = keyboard()
        snapshotFlow { Triple(state.selection, state.annotatedString.text.length, layout) to keyboard() }
            .collectLatest { (t, kb) ->
                val (sel, _, l) = t
                if (l == null) return@collectLatest
                // While the keyboard is still moving, wait for it to settle.
                if (kb != lastKeyboard) { lastKeyboard = kb; delay(80) }
                val offset = sel.end.coerceIn(0, l.layoutInput.text.length)
                val r = runCatching { l.getCursorRect(offset) }.getOrNull() ?: return@collectLatest
                bringIntoView.bringIntoView(Rect(r.left, r.top, r.right + 1f, r.bottom + lineGap))
            }
    }
    BasicRichTextEditor(
        state = state,
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        onTextLayout = { layout = it; editor.map.layouts[key] = it },
        readOnly = editor.readOnly,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView)
            .onBackspaceWhen({ state.annotatedString.text.isEmpty() }, onEmptyBackspace)
            .onBackspaceWhen({ state.annotatedString.text.isNotEmpty() && state.selection == TextRange.Zero }, onStartBackspace)
            .trackFocus(editor, key)
            .onGloballyPositioned { editor.map.texts[key] = it },
        decorationBox = { inner ->
            Box(Modifier.padding(contentPadding)) {
                if (placeholder != null && state.annotatedString.text.isEmpty()) {
                    Text(placeholder, style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                }
                inner()
            }
        },
    )
}

@Composable
private fun TextBlockView(editor: DocEditor, block: TextBlock, placeholder: Boolean) {
    val style = richTextStyle(block.kind)
    val hint = if (placeholder) "Start writing" else null
    val heading = block.kind != TextKind.BODY && block.kind != TextKind.QUOTE
    LaunchedEffect(heading, editor.focused == block.id) {
        if (!heading || editor.focused != block.id || editor.readOnly) return@LaunchedEffect
        val state = editor.rich[block.id] ?: return@LaunchedEffect
        // Only a line that's just been typed: the text got longer and ends in a new, empty line.
        var before = state.annotatedString.text.length
        snapshotFlow { state.annotatedString.text.length to state.selection }.collect { (length, _) ->
            val grew = length > before
            before = length
            if (grew) editor.leaveHeading(block.id)
        }
    }
    if (block.kind == TextKind.QUOTE) {
        // Bar drawn behind rather than measured, so the rich editor never gets intrinsic measuring.
        val bar = MaterialTheme.colorScheme.primary
        RichArea(
            editor, block.id, style, hint,
            onEmptyBackspace = { editor.backspaceEmpty(editor.latest(block)) },
            onStartBackspace = { editor.joinAbove(block.id) },
            modifier = Modifier
                .drawBehind { drawRect(bar, size = Size(3.dp.toPx(), size.height)) }
                .padding(start = 15.dp),
        )
    } else {
        RichArea(
            editor, block.id, style, hint,
            onEmptyBackspace = { editor.backspaceEmpty(editor.latest(block)) },
            onStartBackspace = { editor.joinAbove(block.id) },
        )
    }
}

/**
 * Checklist items keep a hidden space in front of the words. Soft keyboards (Samsung's in
 * particular) don't send a backspace key when there's nothing before the cursor, so without it a
 * backspace at the start of an item never reaches the app; with it, that backspace deletes the
 * space, which we see as "backspace at the start". A space (rather than an invisible character)
 * keeps the keyboard's auto-capitals and word suggestions working.
 */
private const val CHECK_LEAD = " "

/** Hides [CHECK_LEAD]: the cursor can never sit in front of it. */
private val hideCheckLead = VisualTransformation { text ->
    val shown = text.text.length - CHECK_LEAD.length
    TransformedText(
        AnnotatedString(text.text.drop(CHECK_LEAD.length)),
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = (offset - CHECK_LEAD.length).coerceIn(0, shown.coerceAtLeast(0))
            override fun transformedToOriginal(offset: Int) = (offset + CHECK_LEAD.length).coerceAtMost(text.text.length)
        },
    )
}

@Composable
private fun CheckBlockView(editor: DocEditor, block: CheckBlock) {
    val lead = CHECK_LEAD.length
    var value by remember { mutableStateOf(TextFieldValue(CHECK_LEAD + block.text, TextRange(lead + block.text.length))) }
    // Follow changes made outside the field (an item merged into this one, the cursor moved here).
    val cursor = editor.checkCursor?.takeIf { it.first == block.id }?.second
    if (value.text.substring(lead) != block.text || cursor != null) {
        val at = (cursor ?: (value.selection.end - lead)).coerceIn(0, block.text.length) + lead
        value = TextFieldValue(CHECK_LEAD + block.text, TextRange(at))
        if (cursor != null) editor.checkCursor = null
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag(TAG_NOTE_CHECK)) {
        Checkbox(
            checked = block.checked,
            enabled = !editor.readOnly,
            onCheckedChange = { editor.update(editor.doc.replace(editor.latest(block).copy(checked = it))) },
        )
        BasicTextField(
            value = value,
            onValueChange = { v ->
                val current = editor.latest(block)
                if (v.text == value.text.substring(lead) && v.selection == TextRange(0)) {
                    // Only the hidden space went: backspace at the start of the item.
                    value = value.copy(selection = TextRange(lead))
                    editor.backspaceCheck(current)
                    return@BasicTextField
                }
                value = if (v.text.startsWith(CHECK_LEAD)) {
                    v.copy(selection = TextRange(maxOf(lead, v.selection.start), maxOf(lead, v.selection.end)))
                } else {
                    // The space was replaced along with everything else (e.g. select all + paste).
                    TextFieldValue(CHECK_LEAD + v.text, TextRange(lead + v.text.length))
                }
                val text = value.text.substring(lead)
                if (text != current.text) editor.update(editor.doc.replace(current.copy(text = text)))
            },
            singleLine = true,
            readOnly = editor.readOnly,
            visualTransformation = hideCheckLead,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = if (block.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (block.checked) TextDecoration.LineThrough else null,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = {
                // Enter adds the next checklist item.
                editor.insert(CheckBlock(NoteDoc.newId()), keyboard = true)
            }),
            modifier = Modifier
                .weight(1f)
                .liftAboveKeyboard()
                .trackFocus(editor, block.id),
        )
    }
}

/** Runs [onBackspace] when backspace is pressed while [applies]; other keys pass through. */
private fun Modifier.onBackspaceWhen(applies: () -> Boolean, onBackspace: (() -> Boolean)?): Modifier =
    if (onBackspace == null) this else onPreviewKeyEvent { e ->
        e.type == KeyEventType.KeyDown && e.key == Key.Backspace && applies() && onBackspace()
    }

@Composable
private fun TableBlockView(editor: DocEditor, block: TableBlock, wide: Boolean) {
  FillTheme(block.fill) { fillColor ->
    val line = MaterialTheme.colorScheme.outlineVariant
    BoxWithConstraints(Modifier.fillMaxWidth().testTag(TAG_NOTE_TABLE)) {
        val cols = block.columnCount.coerceAtLeast(1)
        val cellWidth = max(if (wide) 120.dp else 100.dp, maxWidth / cols)
        Column(
            Modifier
                .horizontalScroll(rememberScrollState())
                .background(fillColor, RoundedCornerShape(6.dp))
                .border(1.dp, line, RoundedCornerShape(6.dp))
        ) {
            block.rows.forEachIndexed { r, row ->
                Row(Modifier.height(IntrinsicSize.Min)) {
                    row.forEachIndexed { c, cell ->
                        BasicTextField(
                            value = cell,
                            onValueChange = { v -> editor.update(editor.doc.replace(editor.latest(block).setCell(r, c, v))) },
                            readOnly = editor.readOnly,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (r == 0) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            // Padding inside the field, so a tap anywhere in the cell lands in it.
                            decorationBox = { inner -> Box(Modifier.fillMaxSize().padding(8.dp)) { inner() } },
                            modifier = Modifier
                                .width(cellWidth)
                                .fillMaxHeight()
                                .heightIn(min = 40.dp)
                                .background(if (r == 0) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
                                .border(0.5.dp, line)
                                .liftAboveKeyboard()
                                .trackFocus(editor, "${block.id}@$r,$c"),
                        )
                    }
                }
            }
        }
    }
  }
}

/**
 * Gives a table or columns block its fill: null keeps it see-through (paper lines show), a fill
 * paints it solid. Light fills switch to dark text so it stays readable on dark paper.
 */
@Composable
private fun FillTheme(fill: BoxFill?, content: @Composable (Color) -> Unit) {
    val argb = fill?.argb
    when {
        fill == null -> content(Color.Transparent)
        argb == null -> content(MaterialTheme.colorScheme.surface)
        else -> {
            val ink = Color(0xFF1F1B16)
            MaterialTheme(
                colorScheme = MaterialTheme.colorScheme.copy(
                    surface = Color(argb),
                    onSurface = ink,
                    onSurfaceVariant = ink.copy(alpha = 0.6f),
                    outline = ink.copy(alpha = 0.45f),
                    outlineVariant = ink.copy(alpha = 0.25f),
                    surfaceContainerHigh = ink.copy(alpha = 0.07f),
                    primary = Color(0xFF3B5BA9),
                ),
            ) { content(Color(argb)) }
        }
    }
}

@Composable
private fun ColumnsBlockView(editor: DocEditor, block: ColumnsBlock, wide: Boolean) {
    val style = richTextStyle(TextKind.BODY)
    // Columns stay side by side on both screens; the cover screen just uses tighter gaps.
    val gap = if (wide) 10.dp else 6.dp
    val shape = RoundedCornerShape(8.dp)
    FillTheme(block.fill) { fillColor ->
        // No intrinsic height here: the rich text editor keeps re-laying out under intrinsic measuring.
        Row(
            Modifier.fillMaxWidth().testTag(TAG_NOTE_COLUMNS),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            block.columns.indices.forEach { i ->
                // The whole box is the text field, so a tap anywhere in it starts typing.
                RichArea(
                    editor, "${block.id}#$i", style, "Column ${i + 1}",
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 96.dp)
                        .background(fillColor, shape)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
                    contentPadding = if (wide) 10.dp else 6.dp,
                )
            }
        }
    }
}

@Composable
private fun DividerBlockView(editor: DocEditor, block: DividerBlock) {
    val selected = editor.focused == block.id
    val focus = LocalFocusManager.current
    Box(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = !editor.readOnly) { focus.clearFocus(); editor.focused = block.id }
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .padding(vertical = 12.dp)
    ) {
        HorizontalDivider(thickness = 2.dp)
    }
}

