package com.boro.notes.notes

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

/** How a text block is styled as a whole. */
@Serializable
enum class TextKind(val label: String) {
    BODY("Body"),
    TITLE("Title"),
    HEADING("Heading"),
    SUBHEADING("Subheading"),
    QUOTE("Quote"),
}

/** The page a note is written on. Every note can look different. */
@Serializable
data class Paper(
    val color: PaperColor = PaperColor.DEFAULT,
    val pattern: PaperPattern = PaperPattern.PLAIN,
    /** A notebook margin line down the left. */
    val margin: Boolean = false,
)

/** Page colours. [argb] null follows the app theme; [dark] pages get light text. */
@Serializable
enum class PaperColor(val label: String, val argb: Long?, val dark: Boolean = false) {
    DEFAULT("Default", null),
    CREAM("Cream", 0xFFFBF5E6),
    KRAFT("Kraft", 0xFFE6D3AE),
    SAGE("Sage", 0xFFE3EADB),
    BLUSH("Blush", 0xFFF6E3DF),
    SKY("Sky", 0xFFE2ECF6),
    DENIM("Denim", 0xFF22385A, dark = true),
    INDIGO("Indigo", 0xFF1A1D33, dark = true),
    CHARCOAL("Charcoal", 0xFF262626, dark = true),
}

/** Solid fill for tables and columns, hiding the paper's lines. [argb] null uses the paper's own colour. */
@Serializable
enum class BoxFill(val label: String, val argb: Long?) {
    PAPER("Paper", null),
    WHITE("White", 0xFFFFFFFF),
    CREAM("Cream", 0xFFFFF6DD),
    BUTTER("Butter", 0xFFFFEDA8),
    KRAFT("Kraft", 0xFFE9D7B5),
    SAGE("Sage", 0xFFDDE8D3),
    SKY("Sky", 0xFFD8E7F5),
    BLUSH("Blush", 0xFFF7DCD7),
    LILAC("Lilac", 0xFFE6DDF3),
}

@Serializable
enum class PaperPattern(val label: String) {
    PLAIN("Plain"),
    RULED("Ruled lines"),
    GRID("Grid"),
    GRAPH("Graph (fine grid)"),
    DOTS("Dots"),
}

/** A note's content: a list of blocks, top to bottom, on a [paper]. */
@Serializable
data class NoteDoc(val blocks: List<Block>, val paper: Paper = Paper()) {

    /** Plain text of the whole note, used for search and the list preview. */
    fun plainText(htmlToText: (String) -> String = ::stripHtml): String = blocks.joinToString("\n") { b ->
        when (b) {
            is TextBlock -> b.text ?: htmlToText(b.html)
            is CheckBlock -> b.text
            is TableBlock -> b.rows.joinToString("\n") { it.joinToString("  ") }
            is ColumnsBlock -> b.columns.joinToString("\n", transform = htmlToText)
            is DividerBlock -> ""
            is ImageBlock -> b.caption
            is DrawingBlock -> b.caption
        }
    }.trim()

    fun encode(): String = json.encodeToString(this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true; classDiscriminator = "type" }

        /** A paper setting on its own (e.g. a journal's page paper), as JSON. */
        fun encodePaper(paper: Paper): String = json.encodeToString(paper)
        fun decodePaper(text: String?): Paper? = text?.let { runCatching { json.decodeFromString<Paper>(it) }.getOrNull() }

        fun newId(): String = UUID.randomUUID().toString().take(8)

        fun empty() = NoteDoc(listOf(TextBlock(newId())))

        /** A note saved before formatting existed: its plain text becomes one text block. */
        fun fromPlain(text: String) = NoteDoc(listOf(TextBlock(newId(), text = text)))

        /** The note's document, from saved [content] or else from its plain [body]. */
        fun load(content: String?, body: String): NoteDoc =
            content?.let { runCatching { json.decodeFromString<NoteDoc>(it) }.getOrNull() }
                ?.takeIf { it.blocks.isNotEmpty() }
                ?.normalized()
                ?: fromPlain(body)

        /** Rough HTML-to-text, good enough for search when the editor isn't available. */
        fun stripHtml(html: String): String = html
            .replace(Regex("(?i)<br\\s*/?>|</p>|</li>|</h[1-6]>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")
            .lines().joinToString("\n") { it.trimEnd() }
            .trim()
    }

    /** Always ends with a text block, so there's somewhere to keep typing after a table or divider. */
    fun normalized(): NoteDoc =
        if (blocks.lastOrNull() is TextBlock) this else copy(blocks = blocks + TextBlock(newId()))

    /** The blocks as they lie on the page: small photos that follow each other sit side by side, in twos. */
    fun rows(): List<List<Block>> {
        val rows = mutableListOf<List<Block>>()
        for (b in blocks) {
            val left = rows.lastOrNull()?.singleOrNull()
            if (b is ImageBlock && b.small && left is ImageBlock && left.small) rows[rows.lastIndex] = listOf(left, b)
            else rows += listOf(b)
        }
        return rows
    }

    fun indexOf(id: String) = blocks.indexOfFirst { it.id == id }

    /** Inserts [block] after the block [afterId] (or at the end), keeping the doc normalized. */
    fun insertAfter(afterId: String?, block: Block): NoteDoc {
        val at = afterId?.let(::indexOf)?.takeIf { it >= 0 }?.plus(1) ?: blocks.size
        return copy(blocks = blocks.toMutableList().also { it.add(at, block) }).normalized()
    }

    fun replace(block: Block): NoteDoc = copy(blocks = blocks.map { if (it.id == block.id) block else it })

    fun remove(id: String): NoteDoc {
        val left = blocks.filterNot { it.id == id }
        return copy(blocks = left.ifEmpty { listOf(TextBlock(newId())) }).normalized()
    }

    /**
     * The places inside [b] another block can go, as how many of its lines stay above: 0 is over the
     * whole text, the line count is under it. Never right under a blank line: the blank stays below
     * the block instead, because a blank at the end of a text isn't kept when the note is saved.
     */
    fun cuts(b: TextBlock): List<Int> {
        val lines = b.lines()
        return (0..maxOf(1, lines.size)).filter { it == 0 || it >= lines.size || !lines[it - 1].blank }
    }

    /**
     * Moves a block to [spot], opening up the text there if it's in the middle of one. The text it
     * leaves behind closes up again. Text blocks need their HTML up to date (`DocEditor.snapshot`).
     */
    fun moveTo(id: String, spot: Spot): NoteDoc {
        val block = blocks.firstOrNull { it.id == id } ?: return this
        if (spot.blockId == id || indexOf(spot.blockId) < 0) return this
        val list: List<Block?> = blocks.flatMap { b ->
            when (b.id) {
                id -> listOf(null)
                spot.blockId -> b.with(block, spot.line)
                else -> listOf(b)
            }
        }
        val gap = list.indexOf(null)
        val above = list.getOrNull(gap - 1)
        val below = list.getOrNull(gap + 1)
        val moved = if (above is TextBlock && below is TextBlock && above.kind == below.kind) {
            list.take(gap - 1) + above.joinedWith(below) + list.drop(gap + 2)
        } else {
            list
        }.filterNotNull()
        return if (moved.map { it.id } == blocks.map { it.id }) this else copy(blocks = moved).normalized()
    }

    /** Takes a photo, table... out for good, closing up the text it sat between. */
    fun delete(id: String): NoteDoc {
        val i = indexOf(id)
        if (i < 0) return this
        val above = blocks.getOrNull(i - 1)
        val below = blocks.getOrNull(i + 1)
        if (above !is TextBlock || below !is TextBlock || above.kind != below.kind) return remove(id)
        return copy(blocks = blocks.take(i - 1) + above.joinedWith(below) + blocks.drop(i + 2)).normalized()
    }

    /**
     * Gives lines [first]..[last] of the text [id] another style, leaving its other lines as they
     * are: they become texts of their own, and the restyled lines join a text of the same style
     * they touch. The restyled lines keep the id, so the cursor can stay in them. Returns the
     * document and which line of that text [first] is now; null when there's nothing to change.
     */
    fun restyle(id: String, first: Int, last: Int, kind: TextKind): Pair<NoteDoc, Int>? {
        val i = indexOf(id)
        val text = blocks.getOrNull(i) as? TextBlock ?: return null
        if (text.kind == kind) return null
        val lines = text.linesOrBlank()
        val from = first.coerceIn(0, lines.lastIndex)
        val to = last.coerceIn(from, lines.lastIndex)
        val picked = lines.subList(from, to + 1)
        val same = { b: Block -> b is TextBlock && b.kind == kind }
        // A blank line isn't put at the end of a text: blanks there aren't kept when the note is saved.
        val above = if (from > 0 || picked.all { it.blank }) emptyList() else blocks.take(i).takeLastWhile(same)
        val below = if (to < lines.lastIndex) emptyList() else blocks.drop(i + 1).takeWhile(same)
        fun List<Block>.allLines() = flatMap { (it as TextBlock).linesOrBlank() }
        val joined = above.allLines() + picked + below.allLines()
        val keep = (joined.indexOfLast { !it.blank } + 1).coerceAtLeast(1)
        val styled = TextBlock(id, htmlOf(joined.take(keep)), kind)
        return copy(
            blocks = blocks.take(i - above.size) + pieces(lines.take(from), text.kind) + styled +
                pieces(joined.drop(keep), kind) + pieces(lines.drop(to + 1), text.kind) + blocks.drop(i + 1 + below.size),
        ).normalized() to above.allLines().size
    }

    /**
     * Joins the text [id] onto the text right above it, taking that one's style but keeping its own
     * id. Returns the document and the line it now starts on; null when there's no text above.
     */
    fun joinUp(id: String): Pair<NoteDoc, Int>? {
        val i = indexOf(id)
        val text = blocks.getOrNull(i) as? TextBlock ?: return null
        val above = blocks.getOrNull(i - 1) as? TextBlock ?: return null
        val top = above.lines()
        val joined = if (top.all { it.blank }) text else TextBlock(id, htmlOf(top + text.linesOrBlank()), above.kind)
        return copy(blocks = blocks.take(i - 1) + joined + blocks.drop(i + 1)) to (if (joined === text) 0 else top.size)
    }

    /** [lines] as texts of their own, each blank line at the end in its own text so it's kept. */
    private fun pieces(lines: List<HtmlLine>, kind: TextKind): List<TextBlock> {
        val keep = lines.indexOfLast { !it.blank } + 1
        val words = if (keep > 0) listOf(TextBlock(newId(), htmlOf(lines.take(keep)), kind)) else emptyList()
        return words + List(lines.size - keep) { TextBlock(newId(), kind = kind) }
    }

    private fun htmlOf(lines: List<HtmlLine>) = if (lines.size == 1 && lines[0].blank) "" else HtmlLines.join(lines)

    private fun TextBlock.linesOrBlank() = lines().ifEmpty { listOf(HtmlLine("<br>")) }

    /** Moves a block up or down by one step: past one line of text, or past one whole other block. */
    fun step(id: String, down: Boolean): NoteDoc {
        val i = indexOf(id)
        if (i < 0) return this
        val next = blocks.getOrNull(if (down) i + 1 else i - 1) ?: return this
        if (next !is TextBlock || blocks[i] is TextBlock) return moveTo(id, Spot(next.id, if (down) 1 else 0))
        val lines = next.lines()
        // Only the empty line kept at the end of the note is below: already at the bottom.
        if (down && i + 1 == blocks.lastIndex && lines.all { it.blank }) return this
        val cut = if (down) cuts(next).first { it > 0 } else cuts(next).last { it == 0 || it < lines.size }
        return moveTo(id, Spot(next.id, cut))
    }

    /**
     * Inserts [block] under line [line] (from 0) of the text [textId], where the cursor is. On an
     * empty line it takes that line's place under the last words, leaving the empty line below it.
     */
    fun insertInText(textId: String, line: Int, block: Block): NoteDoc {
        val text = blocks.firstOrNull { it.id == textId } as? TextBlock ?: return insertAfter(textId, block)
        val lines = text.lines()
        val cut = lines.take(line + 1).indexOfLast { !it.blank } + 1
        if (cut == 0) {
            // An empty text right under a photo, table...: the new block goes straight under that one.
            val i = indexOf(textId)
            val under = lines.all { it.blank } && i > 0 && blocks[i - 1].let { it !is TextBlock && it !is CheckBlock }
            return insertAfter(if (under) blocks[i - 1].id else textId, block)
        }
        return copy(blocks = blocks.flatMap { if (it.id == textId) it.with(block, cut) else listOf(it) }).normalized()
    }

    private fun TextBlock.lines(): List<HtmlLine> =
        if (text != null) text.lines().map { if (it.isEmpty()) HtmlLine("<br>") else HtmlLine("<p>${escape(it)}</p>") } else HtmlLines.split(html)

    /** This block with [block] put in after [line] of its lines (any other block: before it at 0, else after). */
    private fun Block.with(block: Block, line: Int): List<Block> {
        val lines = (this as? TextBlock)?.lines().orEmpty()
        return when {
            line <= 0 -> listOf(block, this)
            this !is TextBlock || line >= lines.size -> listOf(this, block)
            else -> listOf(piece(lines.take(line)), block, piece(lines.drop(line)))
        }
    }

    /** A new id, because the editor keeps the live text of each block by its id. */
    private fun TextBlock.piece(lines: List<HtmlLine>) =
        TextBlock(newId(), htmlOf(lines), kind)

    private fun TextBlock.joinedWith(below: TextBlock): TextBlock {
        val a = lines()
        val b = below.lines()
        return when {
            b.isEmpty() || (b.size == 1 && b[0].blank) -> this
            a.isEmpty() -> below
            else -> piece(a + b)
        }
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}

/** A place in the note: next to block [blockId], or inside its text with [line] lines above. */
data class Spot(val blockId: String, val line: Int)

@Serializable
sealed interface Block {
    val id: String
}

/** Rich text. [html] is the formatted text; [text] holds plain text from before formatting existed. */
@Serializable
@SerialName("text")
data class TextBlock(
    override val id: String,
    val html: String = "",
    val kind: TextKind = TextKind.BODY,
    val text: String? = null,
) : Block

@Serializable
@SerialName("check")
data class CheckBlock(override val id: String, val text: String = "", val checked: Boolean = false) : Block

@Serializable
@SerialName("table")
data class TableBlock(override val id: String, val rows: List<List<String>>, val fill: BoxFill? = null) : Block {
    val rowCount get() = rows.size
    val columnCount get() = rows.maxOfOrNull { it.size } ?: 0

    fun setCell(r: Int, c: Int, value: String) =
        copy(rows = rows.mapIndexed { i, row -> if (i == r) row.mapIndexed { j, v -> if (j == c) value else v } else row })

    fun addRow(after: Int = rowCount - 1) =
        copy(rows = rows.toMutableList().also { it.add((after + 1).coerceIn(0, rowCount), List(columnCount) { "" }) })

    fun addColumn(after: Int = columnCount - 1) =
        copy(rows = rows.map { row -> row.toMutableList().also { it.add((after + 1).coerceIn(0, row.size), "") } })

    fun removeRow(r: Int) = if (rowCount <= 1) this else copy(rows = rows.filterIndexed { i, _ -> i != r })

    fun removeColumn(c: Int) = if (columnCount <= 1) this else copy(rows = rows.map { row -> row.filterIndexed { j, _ -> j != c } })

    companion object {
        fun blank(rows: Int = 3, columns: Int = 3) = TableBlock(NoteDoc.newId(), List(rows) { List(columns) { "" } })
    }
}

/** Side-by-side rich text columns (stacked on the cover screen). */
@Serializable
@SerialName("columns")
data class ColumnsBlock(override val id: String, val columns: List<String>, val fill: BoxFill? = null) : Block

@Serializable
@SerialName("divider")
data class DividerBlock(override val id: String) : Block

/** A photo stored in the app's files ([file] is its name in the images folder). [width] is the share of the page width. */
@Serializable
@SerialName("image")
data class ImageBlock(
    override val id: String,
    val file: String,
    val caption: String = "",
    val width: Float = 1f,
    /** The part that shows; null = all of it. The stored photo is never cut, so a crop can be undone. */
    val crop: PhotoCrop? = null,
) : Block {
    /** Small enough that two fit next to each other. */
    val small get() = width <= SMALL

    /** This photo shown from [file], a copy of it turned a quarter clockwise. */
    fun turned(file: String) = copy(file = file, crop = crop?.turned())

    companion object {
        const val SMALL = 0.4f
        const val MIN = 0.3f
        private val STOPS = listOf(SMALL, 0.6f, 1f)

        /** A width dragged to [w]: kept on the page, and pulled onto Small, Half or Full when near. */
        fun snapWidth(w: Float): Float = STOPS.firstOrNull { kotlin.math.abs(it - w) < 0.03f } ?: w.coerceIn(MIN, 1f)
    }
}

/** The part of a photo that shows, as fractions of its width and height. */
@Serializable
data class PhotoCrop(val l: Float = 0f, val t: Float = 0f, val r: Float = 1f, val b: Float = 1f) {
    val whole get() = l <= 0f && t <= 0f && r >= 1f && b >= 1f

    /** The same part once the photo is turned a quarter clockwise. */
    fun turned() = PhotoCrop(1f - b, l, 1f - t, r)

    /** Drags corner 0..3 (clockwise from the top left), or the whole frame (4), by fractions of the photo. */
    fun drag(handle: Int, dx: Float, dy: Float): PhotoCrop {
        if (handle == 4) {
            val x = dx.coerceIn(-l, maxOf(-l, 1f - r))
            val y = dy.coerceIn(-t, maxOf(-t, 1f - b))
            return PhotoCrop(l + x, t + y, r + x, b + y)
        }
        val left = handle == 0 || handle == 3
        val top = handle == 0 || handle == 1
        return PhotoCrop(
            if (left) (l + dx).coerceIn(0f, r - MIN) else l,
            if (top) (t + dy).coerceIn(0f, b - MIN) else t,
            if (left) r else (r + dx).coerceIn(l + MIN, 1f),
            if (top) b else (b + dy).coerceIn(t + MIN, 1f),
        )
    }

    companion object {
        /** The smallest share of the photo a crop can keep each way. */
        const val MIN = 0.08f

        /** The biggest middle part of shape [ratio] (width / height) in a photo of shape [photo]. */
        fun shaped(ratio: Float, photo: Float): PhotoCrop {
            val w = (ratio / photo).coerceAtMost(1f)
            val h = (photo / ratio).coerceAtMost(1f)
            return PhotoCrop((1 - w) / 2, (1 - h) / 2, (1 + w) / 2, (1 + h) / 2)
        }
    }
}

/** A finger drawing. [height] is in dp; stroke x positions are fractions of the width so it scales across screens. */
@Serializable
@SerialName("drawing")
data class DrawingBlock(
    override val id: String,
    val strokes: List<InkStroke> = emptyList(),
    val height: Int = 280,
    val caption: String = "",
    /** Canvas colour (ARGB); null = a soft card that follows the page, 0 = clear (sits right on the page). */
    val paper: Long? = null,
    /** Canvas guide: 0 none, 1 dots, 2 grid, 3 lines. */
    val pattern: Int = 0,
) : Block

/** One stroke: colour (ARGB), width in dp, and points as x (fraction of width), y (dp) pairs. */
@Serializable
data class InkStroke(val color: Long, val width: Float, val points: List<Float>)
