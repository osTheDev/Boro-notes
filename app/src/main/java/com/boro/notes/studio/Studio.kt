package com.boro.notes.studio

import com.boro.notes.sketch.DrawOptions
import com.boro.notes.sketch.Geometry
import com.boro.notes.sketch.Pt
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Sketch pads are 3 wide by 4 tall; coordinates are fractions of the width (so y runs 0..[PAD_HEIGHT]). */
const val PAD_HEIGHT = 4f / 3f

/** Grid units across the pad, so the sketch engine's tolerances (made for ~1 inch squares) fit a finger. */
private const val PAD_UNITS = 24f

/**
 * One mark on a sketch pad. [points] are x,y pairs as fractions of the pad width. [width] is in dp
 * on a 360 dp wide pad (it scales with the pad). [fill] is an index into [FABRICS].
 */
@Serializable
data class PadStroke(
    val color: Long,
    val width: Float,
    val points: List<Float>,
    val closed: Boolean = false,
    /** Drawn as a smooth curve through the points (freehand), or straight between them. */
    val smooth: Boolean = true,
    val fill: Int? = null,
) {
    fun pts(): List<Pt> = points.chunked(2).mapNotNull { if (it.size == 2) Pt(it[0], it[1]) else null }
}

/**
 * One layer of a sketch, like tracing paper: rough it out on one, then perfect it on another.
 * [alpha] fades the whole layer; hidden layers aren't drawn.
 */
@Serializable
data class PadLayer(
    val id: String,
    val name: String = "Layer",
    val strokes: List<PadStroke> = emptyList(),
    val alpha: Float = 1f,
    val visible: Boolean = true,
)

/**
 * A loose sketch in [layers] (bottom first), optionally traced over a faded photo. Units: 1.0 is
 * the width of a new pad, which starts [padW] by [padH] and can grow in any direction.
 */
@Serializable
data class SketchPad(
    val layers: List<PadLayer> = listOf(PadLayer("1", "Layer 1")),
    /** The layer new marks go on. */
    val active: Int = 0,
    /** Strokes saved before layers existed; [StudioJson.pad] moves them into the first layer. */
    @kotlinx.serialization.SerialName("strokes")
    val legacyStrokes: List<PadStroke> = emptyList(),
    /** Photo to trace over (file name in filesDir/images). */
    val photo: String? = null,
    val photoAlpha: Float = 0.45f,
    val showPhoto: Boolean = true,
    /** The photo's top-left corner and width (pad units) and its turn in degrees (about its centre). */
    val photoX: Float = 0f,
    val photoY: Float = 0f,
    val photoW: Float = 1f,
    val photoRot: Float = 0f,
    val padW: Float = 1f,
    val padH: Float = PAD_HEIGHT,
    /** Set for a Paint picture: the pixels live in a PNG and the pad is just its frame. */
    val paint: PaintRef? = null,
) {
    /** Every stroke on every layer, bottom first. */
    val strokes: List<PadStroke> get() = layers.flatMap { it.strokes }
    val activeIndex: Int get() = active.coerceIn(0, (layers.size - 1).coerceAtLeast(0))
    val activeLayer: PadLayer get() = layers.getOrElse(activeIndex) { PadLayer("1", "Layer 1") }
    val isEmpty get() = layers.all { it.strokes.isEmpty() } && photo == null && (paint == null || paint.rev == 0)
}

/**
 * A Paint picture: [file] is its PNG in filesDir/images, [w] × [h] pixels on a [bg] background.
 * [rev] goes up each time the PNG is saved (so thumbnails reload); 0 means nothing painted yet.
 * [outline] is a garment locked under the paint; the PNG holds only the paint, never the outline.
 */
@Serializable
data class PaintRef(val file: String, val w: Int, val h: Int, val bg: Long = 0xFFFFFFFF, val rev: Int = 0, val outline: com.boro.notes.paint.PaintOutline? = null)

/** A side of the pad, for growing it. */
enum class PadSide { LEFT, TOP, RIGHT, BOTTOM }

@Serializable
enum class CollageKind { PHOTO, IDEA, DESIGN, TEXT }

/**
 * One thing on a collage. Position and width are fractions of the board width (the board is
 * square); height follows the content. [rot] is in degrees. List order is stacking order.
 */
@Serializable
data class CollageItem(
    val id: String,
    val kind: CollageKind,
    /** Photo file name, or the idea / design id. */
    val ref: String = "",
    val text: String = "",
    val x: Float = 0.1f,
    val y: Float = 0.1f,
    val w: Float = 0.4f,
    val rot: Float = 0f,
    /** Text note colour (ARGB). */
    val color: Long = 0xFFF3E3A6,
    /** A photo laid out in the collage's [Mosaic] grid instead of where it was dropped. */
    val inMosaic: Boolean = false,
    /** Notes pinned to spots on a photo. */
    val pins: List<CollagePin> = emptyList(),
    /** The part of a photo shown, as fractions of its width and height. */
    val cropL: Float = 0f,
    val cropT: Float = 0f,
    val cropR: Float = 1f,
    val cropB: Float = 1f,
    /** Sticky note text size, as a multiple of the normal size. */
    val textSize: Float = 1f,
    /** A sticky note's height (board units) set by its handles; 0 = the default for its width. It still grows to fit its text. */
    val h: Float = 0f,
    /** The width a sticky note's text is sized for; 0 = its width. Handles keep it, so the text wraps instead of scaling. */
    val fontW: Float = 0f,
) {
    /** The width a sticky note's text is sized for. */
    val textW: Float get() = if (fontW > 0f) fontW else w
    /** A sticky note's height before its text makes it taller. */
    val noteH: Float get() = if (h > 0f) h else w * 0.8f
    val cropped: Boolean get() = cropL > 0f || cropT > 0f || cropR < 1f || cropB < 1f
}

/** A note pinned at ([x], [y]) on a photo, as fractions of its width and height. */
@Serializable
data class CollagePin(val x: Float, val y: Float, val text: String)

/** Red yarn tied between two items, conspiracy-board style. */
@Serializable
data class CollageLink(val from: String, val to: String)

/**
 * A grid that photos snap into: [columns] across, [gap] between tiles, each tile [shape] tall per
 * unit wide. The grid's top-left is ([x], [y]) and it is [w] wide (board units).
 */
@Serializable
data class Mosaic(
    val on: Boolean = false,
    val columns: Int = 3,
    val gap: Float = 0.01f,
    val shape: Float = 1f,
    val x: Float = 0.05f,
    val y: Float = 0.05f,
    val w: Float = 0.9f,
)

/**
 * A pen mark drawn on a board (circling something, an arrow to a detail). [points] are x,y pairs
 * in board units; [width] is dp on a 360 dp wide board, so it scales with the board.
 */
@Serializable
data class BoardMark(
    val points: List<Float>,
    val color: Long = 0xFFC62828,
    val width: Float = 2.5f,
    /** Ends in an arrow head. */
    val arrow: Boolean = false,
    /** A loop (circling something). */
    val closed: Boolean = false,
    /** Freehand (smoothed); false once auto-straightened, drawn straight point to point. */
    val smooth: Boolean = true,
) {
    fun pts(): List<Pt> = points.chunked(2).mapNotNull { if (it.size == 2) Pt(it[0], it[1]) else null }
}

/**
 * An endless board. Units are board widths: 1.0 is the width of the screen at 100%, and items can
 * sit anywhere (negative or far out), so the board grows as you add to it.
 */
@Serializable
data class Collage(
    val items: List<CollageItem> = emptyList(),
    val paper: Long? = null,
    val links: List<CollageLink> = emptyList(),
    val mosaic: Mosaic = Mosaic(),
    /** Pen marks over the board, oldest first. */
    val marks: List<BoardMark> = emptyList(),
    /** Grid on the paper: null follows the desk, otherwise 0 plain, 1 dots, 2 graph. */
    val grid: Int? = null,
    /** Photos take a warm old-print tone. */
    val oldPrint: Boolean = false,
) {
    val isEmpty get() = items.isEmpty() && marks.isEmpty()
}

/** A tile in the mosaic, in board units. */
data class Slot(val x: Float, val y: Float, val w: Float, val h: Float)

/** Plain board logic for collages (tested in StudioTest). */
object Board {
    /** Turning snaps to the nearest right angle when it's within [within] degrees of one. */
    fun snapTurn(rot: Float, within: Float = 6f): Float {
        val nearest = Math.round(rot / 90f) * 90f
        return if (kotlin.math.abs(rot - nearest) <= within) nearest else rot
    }

    /** Where each mosaic photo sits, in list order, while the mosaic is on. */
    fun mosaicSlots(c: Collage): Map<String, Slot> {
        val m = c.mosaic
        if (!m.on) return emptyMap()
        val cols = m.columns.coerceIn(1, 8)
        val tileW = ((m.w - m.gap * (cols - 1)) / cols).coerceAtLeast(0.01f)
        val tileH = tileW * m.shape
        return c.items.filter { it.kind == CollageKind.PHOTO && it.inMosaic }.withIndex().associate { (i, item) ->
            item.id to Slot(m.x + (i % cols) * (tileW + m.gap), m.y + (i / cols) * (tileH + m.gap), tileW, tileH)
        }
    }

    /** Turns the mosaic on (every photo joins it) or off (photos stay where the grid put them). */
    fun setMosaic(c: Collage, on: Boolean): Collage {
        if (on == c.mosaic.on) return c
        if (on) return c.copy(mosaic = c.mosaic.copy(on = true), items = c.items.map { if (it.kind == CollageKind.PHOTO) it.copy(inMosaic = true) else it })
        val slots = mosaicSlots(c)
        return c.copy(
            mosaic = c.mosaic.copy(on = false),
            items = c.items.map { item -> slots[item.id]?.let { s -> item.copy(x = s.x, y = s.y, w = s.w, rot = 0f, inMosaic = false) } ?: item },
        )
    }

    /** Ties yarn between [a] and [b], or cuts it if they're already tied. */
    fun toggleLink(c: Collage, a: String, b: String): Collage {
        if (a == b) return c
        val existing = c.links.firstOrNull { (it.from == a && it.to == b) || (it.from == b && it.to == a) }
        return c.copy(links = if (existing != null) c.links - existing else c.links + CollageLink(a, b))
    }

    /** Takes an item off the board, with any yarn tied to it. */
    fun remove(c: Collage, id: String): Collage =
        c.copy(items = c.items.filter { it.id != id }, links = c.links.filter { it.from != id && it.to != id })

    /**
     * A finished pen stroke: points closer than [minGap] (board units) to the last kept one are
     * dropped, so a slow finger doesn't store hundreds of points. Null if it's too short to keep.
     */
    fun penMark(
        raw: List<Pt>, color: Long, width: Float, arrow: Boolean,
        minGap: Float = 0.004f,
        /** Clean it up with the sketch engine: straight runs become lines, a loop closes. */
        straighten: Boolean = false,
        /** Sketch-engine units per board unit (about 24 squares across the screen). */
        scale: Float = 24f,
    ): BoardMark? {
        if (raw.size < 2) return null
        if (straighten && scale > 0f) {
            val shape = Geometry.recognize(raw.map { it * scale }, emptyList(), DrawOptions(snapToGrid = false, straighten = true))
            if (shape != null) {
                val out = Geometry.outline(shape).map { it * (1f / scale) }
                if (out.size >= 2) return BoardMark(out.flatMap { listOf(it.x, it.y) }, color, width, arrow && !shape.closed, closed = shape.closed, smooth = false)
            }
        }
        val kept = ArrayList<Pt>()
        raw.forEach { p -> if (kept.isEmpty() || hypot(p.x - kept.last().x, p.y - kept.last().y) >= minGap) kept += p }
        if (kept.last() != raw.last()) kept += raw.last()
        if (kept.size < 2) return null
        return BoardMark(kept.flatMap { listOf(it.x, it.y) }, color, width, arrow)
    }

    /**
     * The two barbs of an arrow head at the end of [points] (x,y pairs), [size] long: returns
     * left barb end, tip, right barb end as x,y pairs, or null for a mark with no length. The
     * direction comes from a point about [size] back, so a wobbly finger end doesn't skew it.
     */
    fun arrowHead(points: List<Float>, size: Float): List<Float>? {
        if (points.size < 4) return null
        val tx = points[points.size - 2]
        val ty = points[points.size - 1]
        var i = points.size - 4
        var bx = points[i]
        var by = points[i + 1]
        while (i >= 0) {
            bx = points[i]; by = points[i + 1]
            if (hypot(tx - bx, ty - by) >= size) break
            i -= 2
        }
        val len = hypot(tx - bx, ty - by)
        if (len < 1e-6f) return null
        val ux = (tx - bx) / len
        val uy = (ty - by) / len
        val a = 28.0 * PI / 180.0
        val c = cos(a).toFloat()
        val s = sin(a).toFloat()
        // Rotate the backward direction by ±a.
        val lx = -ux * c - (-uy) * s
        val ly = -ux * s + (-uy) * c
        val rx = -ux * c + (-uy) * s
        val ry = ux * s + (-uy) * c
        return listOf(tx + lx * size, ty + ly * size, tx, ty, tx + rx * size, ty + ry * size)
    }

    /**
     * The eraser: arrows and straightened lines go whole, freehand pen is rubbed away where the
     * finger passes (splitting it), and yarn touched within [r] is cut.
     */
    fun rub(c: Collage, x: Float, y: Float, r: Float): Collage {
        val p = Pt(x, y)
        var changed = false
        val marks = c.marks.flatMap { m ->
            val pts = m.pts()
            if (!touches(pts, p, r, m.closed)) return@flatMap listOf(m)
            changed = true
            if (m.arrow || !m.smooth) return@flatMap emptyList()
            // Split the line where the eraser passed; keep the runs either side.
            val runs = ArrayList<List<Pt>>()
            var run = ArrayList<Pt>()
            pts.forEach { q ->
                if (q.dist(p) <= r) {
                    if (run.size >= 2) runs += run
                    run = ArrayList()
                } else run += q
            }
            if (run.size >= 2) runs += run
            runs.map { BoardMark(it.flatMap { q -> listOf(q.x, q.y) }, m.color, m.width) }
        }
        val links = c.links.filterNot { l -> yarn(c, l)?.let { touches(it, p, r, false) } == true }
        if (links.size != c.links.size) changed = true
        return if (changed) c.copy(marks = marks, links = links) else c
    }

    private fun touches(pts: List<Pt>, p: Pt, r: Float, closed: Boolean): Boolean {
        if (pts.size == 1) return pts[0].dist(p) <= r
        val segs = pts.zipWithNext() + if (closed && pts.size > 2) listOf(pts.last() to pts.first()) else emptyList()
        return segs.any { (a, b) -> Geometry.distToSegment(p, a, b) <= r }
    }

    /** Where yarn is pinned on an item: the middle of its top edge. */
    fun pinPoint(c: Collage, id: String, slots: Map<String, Slot> = mosaicSlots(c)): Pt? {
        val it = c.items.firstOrNull { item -> item.id == id } ?: return null
        val s = slots[id]
        return Pt((s?.x ?: it.x) + (s?.w ?: it.w) / 2, (s?.y ?: it.y) + 0.012f)
    }

    /** Points along a piece of yarn, sagging a little between its two pins (board units). */
    fun yarn(c: Collage, link: CollageLink, slots: Map<String, Slot> = mosaicSlots(c), steps: Int = 24): List<Pt>? {
        val a = pinPoint(c, link.from, slots) ?: return null
        val b = pinPoint(c, link.to, slots) ?: return null
        return yarnBetween(a, b, steps)
    }

    fun yarnBetween(a: Pt, b: Pt, steps: Int = 24): List<Pt> {
        val sag = a.dist(b) * 0.12f
        val m = Pt((a.x + b.x) / 2, (a.y + b.y) / 2 + sag)
        return (0..steps).map { i ->
            val t = i / steps.toFloat()
            val u = 1 - t
            Pt(u * u * a.x + 2 * u * t * m.x + t * t * b.x, u * u * a.y + 2 * u * t * m.y + t * t * b.y)
        }
    }

    /** The top-most item under ([x], [y]); [heights] are measured heights (board units), width if unknown. */
    fun itemAt(c: Collage, heights: Map<String, Float>, x: Float, y: Float): String? {
        val slots = mosaicSlots(c)
        return c.items.asReversed().firstOrNull { item ->
            val s = slots[item.id]
            val ix = s?.x ?: item.x
            val iy = s?.y ?: item.y
            val w = s?.w ?: item.w
            val h = s?.h ?: heights[item.id] ?: w
            val rot = if (s != null) 0f else item.rot
            // Turn the point back by the item's turn, about its centre.
            val cx = ix + w / 2
            val cy = iy + h / 2
            val a = -rot * PI.toFloat() / 180f
            val dx = x - cx
            val dy = y - cy
            val lx = dx * cos(a) - dy * sin(a)
            val ly = dx * sin(a) + dy * cos(a)
            kotlin.math.abs(lx) <= w / 2 && kotlin.math.abs(ly) <= h / 2
        }?.id
    }

    /** The top-most pen mark within [r] of ([x], [y]). */
    fun markAt(c: Collage, x: Float, y: Float, r: Float): Int? =
        c.marks.indices.reversed().firstOrNull { touches(c.marks[it].pts(), Pt(x, y), r, c.marks[it].closed) }

    /** The yarn within [r] of ([x], [y]). */
    fun linkAt(c: Collage, x: Float, y: Float, r: Float): Int? {
        val slots = mosaicSlots(c)
        return c.links.indices.reversed().firstOrNull { i -> yarn(c, c.links[i], slots)?.let { touches(it, Pt(x, y), r, false) } == true }
    }

    fun moveMark(c: Collage, index: Int, dx: Float, dy: Float): Collage {
        val m = c.marks.getOrNull(index) ?: return c
        val moved = m.copy(points = m.points.mapIndexed { i, v -> if (i % 2 == 0) v + dx else v + dy })
        return c.copy(marks = c.marks.mapIndexed { i, old -> if (i == index) moved else old })
    }

    /** Moves one item a step up (+1) or down (-1) the stack. */
    fun restack(c: Collage, id: String, step: Int): Collage {
        val i = c.items.indexOfFirst { it.id == id }
        if (i < 0) return c
        val j = (i + step).coerceIn(0, c.items.lastIndex)
        if (i == j) return c
        val list = c.items.toMutableList()
        val item = list.removeAt(i)
        list.add(j, item)
        return c.copy(items = list)
    }

    /**
     * Lays [files] onto the board around ([cx], [cy]): into the mosaic grid ([grid] given: columns,
     * gap, tile shape, grid width), or fanned out loose. New ids come from [newId].
     */
    fun addPhotos(c: Collage, files: List<String>, cx: Float, cy: Float, grid: Mosaic?, newId: () -> String): Collage {
        if (files.isEmpty()) return c
        if (grid != null) {
            val hadGrid = c.mosaic.on && c.items.any { it.inMosaic && it.kind == CollageKind.PHOTO }
            val base = setMosaic(c, true)
            val m = if (hadGrid) base.mosaic.copy(columns = grid.columns, gap = grid.gap, shape = grid.shape)
            else grid.copy(on = true, x = cx - grid.w / 2, y = cy - grid.w / 2)
            val added = files.map { CollageItem(id = newId(), kind = CollageKind.PHOTO, ref = it, w = m.w / m.columns, inMosaic = true) }
            return base.copy(mosaic = m, items = base.items + added)
        }
        val w = 0.34f
        val added = files.mapIndexed { i, f ->
            CollageItem(
                id = newId(), kind = CollageKind.PHOTO, ref = f,
                x = cx - w / 2 + ((i % 4) - 1.5f) * 0.2f, y = cy - w / 2 + (i / 4) * 0.28f + ((i % 3) - 1) * 0.03f, w = w,
                rot = listOf(-4f, 3f, -2f, 5f, 0f)[i % 5],
            )
        }
        return c.copy(items = c.items + added)
    }

    /** The area everything covers, measured heights used where known, for fitting the view. */
    fun fit(c: Collage, heights: Map<String, Float>, viewW: Float, viewH: Float, margin: Float = 0.06f): Pair<Float, Pt> {
        if (c.isEmpty || viewW <= 0f || viewH <= 0f) return 1f to Pt(0f, 0f)
        val slots = mosaicSlots(c)
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        fun take(x: Float, y: Float) { minX = minOf(minX, x); minY = minOf(minY, y); maxX = maxOf(maxX, x); maxY = maxOf(maxY, y) }
        c.items.forEach { item ->
            val s = slots[item.id]
            val x = s?.x ?: item.x
            val y = s?.y ?: item.y
            val w = s?.w ?: item.w
            take(x, y); take(x + w, y + (s?.h ?: heights[item.id] ?: w))
        }
        c.marks.forEach { m -> m.pts().forEach { take(it.x, it.y) } }
        val bw = (maxX - minX).coerceAtLeast(0.05f)
        val bh = (maxY - minY).coerceAtLeast(0.05f)
        // viewW is one board width in px at zoom 1; zoom fits the box with a margin all round.
        val zoom = minOf(viewW * (1 - 2 * margin) / (bw * viewW), viewH * (1 - 2 * margin) / (bh * viewW)).coerceIn(0.15f, 4f)
        val px = (viewW - bw * viewW * zoom) / 2 - minX * viewW * zoom
        val py = (viewH - bh * viewW * zoom) / 2 - minY * viewW * zoom
        return zoom to Pt(px, py)
    }

    /**
     * Sets a photo's crop to [l],[t],[r],[b] (fractions of the photo) while the photo itself stays
     * put on the board: the item's place and width follow the visible part. [aspect] is the
     * photo's width / height.
     */
    fun cropTo(item: CollageItem, aspect: Float, l: Float, t: Float, r: Float, b: Float): CollageItem {
        val fullW = item.w / (item.cropR - item.cropL).coerceAtLeast(0.01f)
        val fullH = fullW / aspect.coerceAtLeast(0.01f)
        val nl = l.coerceIn(0f, 1f); val nr = r.coerceIn(nl + 0.01f, 1f)
        val nt = t.coerceIn(0f, 1f); val nb = b.coerceIn(nt + 0.01f, 1f)
        return item.copy(
            x = item.x + (nl - item.cropL) * fullW,
            y = item.y + (nt - item.cropT) * fullH,
            w = (nr - nl) * fullW,
            cropL = nl, cropT = nt, cropR = nr, cropB = nb,
        )
    }

    /**
     * Drags a crop handle by ([dx], [dy]) board units (in the photo's own unturned frame): corners
     * 0..3 (top-left, top-right, bottom-right, bottom-left) move the frame's edges; 4 slides the
     * photo under the frame. The photo stays put; the frame never gets smaller than [min].
     */
    fun dragCrop(item: CollageItem, aspect: Float, handle: Int, dx: Float, dy: Float, min: Float = 0.06f): CollageItem {
        val fullW = item.w / (item.cropR - item.cropL).coerceAtLeast(0.01f)
        val fullH = fullW / aspect.coerceAtLeast(0.01f)
        val fx = dx / fullW
        val fy = dy / fullH
        var l = item.cropL; var t = item.cropT; var r = item.cropR; var b = item.cropB
        when (handle) {
            0 -> { l = (l + fx).coerceIn(0f, r - min); t = (t + fy).coerceIn(0f, b - min) }
            1 -> { r = (r + fx).coerceIn(l + min, 1f); t = (t + fy).coerceIn(0f, b - min) }
            2 -> { r = (r + fx).coerceIn(l + min, 1f); b = (b + fy).coerceIn(t + min, 1f) }
            3 -> { l = (l + fx).coerceIn(0f, r - min); b = (b + fy).coerceIn(t + min, 1f) }
            else -> {
                // The frame stays where it is on the board; the photo slides under it.
                val mx = (-fx).coerceIn(-l, 1f - r)
                val my = (-fy).coerceIn(-t, 1f - b)
                return item.copy(cropL = l + mx, cropR = r + mx, cropT = t + my, cropB = b + my)
            }
        }
        return cropTo(item, aspect, l, t, r, b)
    }

    /** A crop of shape [ratio] (width / height), as big as fits, centred where the crop is now. */
    fun cropShape(item: CollageItem, aspect: Float, ratio: Float?): CollageItem {
        if (ratio == null) return cropTo(item, aspect, 0f, 0f, 1f, 1f)
        val f = ratio / aspect // the crop's width / height in photo fractions
        val (fw, fh) = if (f >= 1f) 1f to 1f / f else f to 1f
        val cx = ((item.cropL + item.cropR) / 2).coerceIn(fw / 2, 1f - fw / 2)
        val cy = ((item.cropT + item.cropB) / 2).coerceIn(fh / 2, 1f - fh / 2)
        return cropTo(item, aspect, cx - fw / 2, cy - fh / 2, cx + fw / 2, cy + fh / 2)
    }

    /**
     * Which crop handle is at ([x], [y]) on the board: a corner 0..3 within [r], 4 inside the
     * frame, or null. [h] is the item's height (board units).
     */
    fun cropHandleAt(item: CollageItem, h: Float, x: Float, y: Float, r: Float): Int? {
        val (lx, ly) = local(item, h, x, y)
        val corners = listOf(Pt(0f, 0f), Pt(item.w, 0f), Pt(item.w, h), Pt(0f, h))
        corners.indices.minByOrNull { corners[it].dist(Pt(lx, ly)) }?.let { if (corners[it].dist(Pt(lx, ly)) <= r) return it }
        return if (lx in 0f..item.w && ly in 0f..h) 4 else null
    }

    /**
     * Drags one of a sticky note's eight handles by ([dx], [dy]) board units in the note's own
     * (unturned) frame: 0 top-left, 1 top, 2 top-right, 3 right, 4 bottom-right, 5 bottom,
     * 6 bottom-left, 7 left. The opposite edge stays put on the board (turned notes too), the text
     * keeps its size and rewraps, and the note never gets smaller than [minW] x [minH]. [h] is the
     * note's height when the drag started.
     */
    fun resizeNote(item: CollageItem, h: Float, handle: Int, dx: Float, dy: Float, minW: Float = 0.06f, minH: Float = 0.04f): CollageItem {
        var l = 0f; var t = 0f; var r = item.w; var b = h
        val left = handle == 0 || handle == 6 || handle == 7
        val right = handle == 2 || handle == 3 || handle == 4
        val top = handle == 0 || handle == 1 || handle == 2
        val bottom = handle == 4 || handle == 5 || handle == 6
        if (left) l = (l + dx).coerceAtMost(r - minW)
        if (right) r = (r + dx).coerceAtLeast(l + minW)
        if (top) t = (t + dy).coerceAtMost(b - minH)
        if (bottom) b = (b + dy).coerceAtLeast(t + minH)
        val nw = r - l
        val nh = b - t
        // The new centre, moved from the old one in the note's frame, turned back onto the board.
        val mx = (l + r) / 2 - item.w / 2
        val my = (t + b) / 2 - h / 2
        val a = item.rot * PI.toFloat() / 180f
        val cx = item.x + item.w / 2 + mx * cos(a) - my * sin(a)
        val cy = item.y + h / 2 + mx * sin(a) + my * cos(a)
        return item.copy(x = cx - nw / 2, y = cy - nh / 2, w = nw, h = nh, fontW = item.textW)
    }

    /** Which of a note's eight handles (see [resizeNote]) is within [r] of ([x], [y]), nearest first. */
    fun noteHandleAt(item: CollageItem, h: Float, x: Float, y: Float, r: Float): Int? {
        val (lx, ly) = local(item, h, x, y)
        val w = item.w
        val pts = listOf(Pt(0f, 0f), Pt(w / 2, 0f), Pt(w, 0f), Pt(w, h / 2), Pt(w, h), Pt(w / 2, h), Pt(0f, h), Pt(0f, h / 2))
        val p = Pt(lx, ly)
        return pts.indices.minByOrNull { pts[it].dist(p) }?.takeIf { pts[it].dist(p) <= r }
    }

    /** A board point in an item's own frame (top-left at 0,0, unturned). */
    fun local(item: CollageItem, h: Float, x: Float, y: Float): Pair<Float, Float> {
        val cx = item.x + item.w / 2
        val cy = item.y + h / 2
        val a = -item.rot * PI.toFloat() / 180f
        val dx = x - cx
        val dy = y - cy
        return (dx * cos(a) - dy * sin(a) + item.w / 2) to (dx * sin(a) + dy * cos(a) + h / 2)
    }

    /** Turns a board-space move into the item's own (unturned) frame. */
    fun localMove(item: CollageItem, dx: Float, dy: Float): Pair<Float, Float> {
        val a = -item.rot * PI.toFloat() / 180f
        return (dx * cos(a) - dy * sin(a)) to (dx * sin(a) + dy * cos(a))
    }

    /** Rubs out every pen mark that passes within [r] of ([x], [y]). */
    fun eraseMarks(c: Collage, x: Float, y: Float, r: Float): Collage {
        val left = c.marks.filterNot { m ->
            val pts = m.points
            var hit = false
            var i = 0
            while (!hit && i + 1 < pts.size) {
                if (i + 3 < pts.size) {
                    hit = segDist(x, y, pts[i], pts[i + 1], pts[i + 2], pts[i + 3]) <= r
                } else if (i == 0) {
                    hit = hypot(x - pts[0], y - pts[1]) <= r
                }
                i += 2
            }
            hit
        }
        return if (left.size == c.marks.size) c else c.copy(marks = left)
    }

    private fun segDist(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val l2 = dx * dx + dy * dy
        val t = if (l2 == 0f) 0f else (((px - ax) * dx + (py - ay) * dy) / l2).coerceIn(0f, 1f)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }

    /** The area everything covers (at least the first screen), for fitting a thumbnail. Heights are guessed as square. */
    fun bounds(c: Collage): Slot {
        val slots = mosaicSlots(c)
        var minX = 0f; var minY = 0f; var maxX = 1f; var maxY = 1f
        c.items.forEach { item ->
            val s = slots[item.id] ?: Slot(item.x, item.y, item.w, if (item.kind == CollageKind.TEXT) item.noteH else item.w)
            minX = minOf(minX, s.x); minY = minOf(minY, s.y)
            maxX = maxOf(maxX, s.x + s.w); maxY = maxOf(maxY, s.y + s.h)
        }
        c.marks.forEach { m ->
            m.points.chunked(2).forEach { p ->
                if (p.size == 2) {
                    minX = minOf(minX, p[0]); maxX = maxOf(maxX, p[0])
                    minY = minOf(minY, p[1]); maxY = maxOf(maxY, p[1])
                }
            }
        }
        return Slot(minX, minY, maxX - minX, maxY - minY)
    }
}

object StudioJson {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun pad(s: String): SketchPad = runCatching { json.decodeFromString<SketchPad>(s) }.getOrDefault(SketchPad()).let { p ->
        when {
            p.legacyStrokes.isNotEmpty() -> p.copy(legacyStrokes = emptyList(), layers = listOf(PadLayer("1", "Layer 1", p.legacyStrokes)), active = 0)
            p.layers.isEmpty() -> p.copy(layers = listOf(PadLayer("1", "Layer 1")), active = 0)
            else -> p
        }
    }
    fun collage(s: String): Collage = runCatching { json.decodeFromString<Collage>(s) }.getOrDefault(Collage())
    fun encode(p: SketchPad) = json.encodeToString(p)
    fun encode(c: Collage) = json.encodeToString(c)
}

/** Quick shapes dragged corner to corner. */
enum class PadShape { LINE, BOX, OVAL, TRIANGLE }

object Pad {
    /** The mirror line runs down the middle of a pad [padW] wide. */
    fun mirror(s: PadStroke, padW: Float = 1f): PadStroke =
        s.copy(points = s.points.chunked(2).flatMap { if (it.size == 2) listOf(padW - it[0], it[1]) else emptyList() })

    /** Makes the pad bigger by [amount] on [side]; growing left or up shifts the drawing so it stays put. */
    fun grow(pad: SketchPad, side: PadSide, amount: Float = 0.5f): SketchPad {
        val dx = if (side == PadSide.LEFT) amount else 0f
        val dy = if (side == PadSide.TOP) amount else 0f
        return pad.shifted(dx, dy).copy(
            padW = pad.padW + if (side == PadSide.LEFT || side == PadSide.RIGHT) amount else 0f,
            padH = pad.padH + if (side == PadSide.TOP || side == PadSide.BOTTOM) amount else 0f,
        )
    }

    /** Shrinks the pad to the drawing plus a small margin (never smaller than half a pad). */
    fun trim(pad: SketchPad, margin: Float = 0.06f): SketchPad {
        val pts = pad.strokes.flatMap { it.pts() }
        if (pts.isEmpty()) return pad
        val minX = pts.minOf { it.x } - margin
        val minY = pts.minOf { it.y } - margin
        val w = maxOf(0.5f, pts.maxOf { it.x } + margin - minX)
        val h = maxOf(0.5f, pts.maxOf { it.y } + margin - minY)
        return pad.shifted(-minX, -minY).copy(padW = w, padH = h)
    }

    private fun SketchPad.shifted(dx: Float, dy: Float): SketchPad =
        if (dx == 0f && dy == 0f) this else copy(
            layers = layers.map { l -> l.copy(strokes = l.strokes.map { s -> s.copy(points = s.points.mapIndexed { i, v -> if (i % 2 == 0) v + dx else v + dy }) }) },
            photoX = photoX + dx,
            photoY = photoY + dy,
        )

    /**
     * Auto-level: turns each straight run so its angle is a multiple of [stepDeg] (90 keeps to right
     * angles, 45 adds diagonals, 15 is finer). Curves keep their shape and just move along.
     */
    fun level(points: List<Pt>, corners: List<Boolean>, stepDeg: Int): List<Pt> {
        if (stepDeg <= 0 || points.size < 2) return points
        val step = Math.toRadians(stepDeg.toDouble())
        val out = ArrayList<Pt>(points.size)
        out += points[0]
        var delta = Pt(0f, 0f)
        for (i in 1 until points.size) {
            val moved = points[i] + delta
            if (corners.getOrElse(i - 1) { true } && corners.getOrElse(i) { true }) {
                val v = points[i] - points[i - 1]
                val len = v.length()
                val angle = Math.round(kotlin.math.atan2(v.y.toDouble(), v.x.toDouble()) / step) * step
                val snapped = Pt(out[i - 1].x + (len * cos(angle)).toFloat(), out[i - 1].y + (len * sin(angle)).toFloat())
                delta = snapped - points[i]
                out += snapped
            } else {
                out += moved
            }
        }
        return out
    }

    /**
     * Turns a raw finger stroke (pad fractions) into a stroke. With [straighten] it goes through the
     * sketch engine: straight runs become lines, curves become smooth, and a loop closes.
     */
    fun stroke(raw: List<Pt>, color: Long, width: Float, straighten: Boolean, levelDeg: Int = 0): PadStroke? {
        if (raw.isEmpty()) return null
        if (raw.size == 1 || Geometry.pathLength(raw) < 0.004f) {
            // A tap leaves a dot.
            return PadStroke(color, width, listOf(raw[0].x, raw[0].y))
        }
        if (straighten) {
            val units = raw.map { it * PAD_UNITS }
            val shape = Geometry.recognize(units, emptyList(), DrawOptions(snapToGrid = false, straighten = true))
            if (shape != null) {
                val levelled = shape.copy(points = level(shape.points, shape.corners, levelDeg))
                val outline = Geometry.outline(levelled).map { it * (1f / PAD_UNITS) }
                return PadStroke(color, width, outline.flatMap { listOf(it.x, it.y) }, closed = shape.closed, smooth = false)
            }
        }
        val length = Geometry.pathLength(raw)
        val closed = length > 0.15f && raw.first().dist(raw.last()) < maxOf(0.03f, 0.08f * length)
        val pts = Geometry.rdp(raw, 0.0015f)
        return PadStroke(color, width, pts.flatMap { listOf(it.x, it.y) }, closed = closed)
    }

    fun shape(kind: PadShape, from: Pt, to: Pt, color: Long, width: Float, levelDeg: Int = 0): PadStroke? {
        if (from.dist(to) < 0.01f) return null
        val pts: List<Pt> = when (kind) {
            PadShape.LINE -> level(listOf(from, to), listOf(true, true), levelDeg)
            PadShape.BOX -> listOf(from, Pt(to.x, from.y), to, Pt(from.x, to.y))
            PadShape.TRIANGLE -> listOf(Pt((from.x + to.x) / 2, from.y), Pt(to.x, to.y), Pt(from.x, to.y))
            PadShape.OVAL -> {
                val c = Pt((from.x + to.x) / 2, (from.y + to.y) / 2)
                val rx = kotlin.math.abs(to.x - from.x) / 2
                val ry = kotlin.math.abs(to.y - from.y) / 2
                (0 until 48).map { i ->
                    val a = 2 * PI * i / 48
                    Pt(c.x + rx * cos(a).toFloat(), c.y + ry * sin(a).toFloat())
                }
            }
        }
        return PadStroke(
            color, width, pts.flatMap { listOf(it.x, it.y) },
            closed = kind != PadShape.LINE,
            smooth = false,
        )
    }

    /** The topmost closed stroke under [p], for filling. */
    fun fillTarget(strokes: List<PadStroke>, p: Pt): Int? =
        strokes.indices.reversed().firstOrNull { i -> strokes[i].closed && contains(strokes[i].pts(), p) }

    /** Strokes passing within [radius] of any point of [path] (for the eraser). */
    fun touched(strokes: List<PadStroke>, path: List<Pt>, radius: Float): Set<Int> =
        strokes.indices.filter { i ->
            val pts = strokes[i].pts()
            when {
                pts.size == 1 -> path.any { it.dist(pts[0]) < radius }
                else -> path.any { q ->
                    val segs = pts.zipWithNext() + if (strokes[i].closed) listOf(pts.last() to pts.first()) else emptyList()
                    segs.any { (a, b) -> Geometry.distToSegment(q, a, b) < radius }
                } || (strokes[i].closed && strokes[i].fill != null && path.any { contains(pts, it) })
            }
        }.toSet()

    // ---- Layers ----

    /** Changes the strokes of the active layer (showing it, so you see what you did). */
    fun editActive(pad: SketchPad, change: (List<PadStroke>) -> List<PadStroke>): SketchPad {
        val i = pad.activeIndex
        val layers = pad.layers.ifEmpty { listOf(PadLayer("1", "Layer 1")) }
        return pad.copy(layers = layers.mapIndexed { j, l -> if (j == i) l.copy(strokes = change(l.strokes), visible = true) else l }, active = i)
    }

    fun updateLayer(pad: SketchPad, index: Int, change: (PadLayer) -> PadLayer): SketchPad =
        pad.copy(layers = pad.layers.mapIndexed { j, l -> if (j == index) change(l) else l })

    /** A new empty layer just above the active one, which becomes active. */
    fun addLayer(pad: SketchPad): SketchPad {
        val n = (pad.layers.mapNotNull { it.name.removePrefix("Layer ").toIntOrNull() }.maxOrNull() ?: pad.layers.size) + 1
        val id = ((pad.layers.mapNotNull { it.id.toIntOrNull() }.maxOrNull() ?: 0) + 1).toString()
        val at = (pad.activeIndex + 1).coerceAtMost(pad.layers.size)
        val layers = pad.layers.toMutableList().apply { add(at, PadLayer(id, "Layer $n")) }
        return pad.copy(layers = layers, active = at)
    }

    /**
     * The fill tool at [at] on the active layer: recolours the closed shape there, or else fills the
     * area the lines enclose (this layer's lines first, then every shown layer's) as a fill of its
     * own under the lines. Returns [pad] unchanged when there's nothing closed to fill.
     */
    fun fill(pad: SketchPad, at: Pt, fabric: Int): SketchPad {
        val mine = pad.activeLayer.strokes
        val target = fillTarget(mine, at)
        if (target != null) return editActive(pad) { list -> list.mapIndexed { i, s -> if (i == target) s.copy(fill = fabric) else s } }
        val poly = floodFill(mine, at, pad.padW, pad.padH)
            ?: floodFill(pad.layers.filter { it.visible }.flatMap { it.strokes }, at, pad.padW, pad.padH)
            ?: return pad
        val colour = FABRICS.getOrNull(fabric)?.base ?: 0xFF000000
        val area = PadStroke(colour, 0f, poly.flatMap { listOf(it.x, it.y) }, closed = true, smooth = false, fill = fabric)
        return editActive(pad) { listOf(area) + it }
    }

    /** Removes a layer (there is always at least one). */
    fun deleteLayer(pad: SketchPad, index: Int): SketchPad {
        if (pad.layers.size <= 1 || index !in pad.layers.indices) return pad
        val layers = pad.layers.filterIndexed { j, _ -> j != index }
        val active = when {
            pad.activeIndex > index -> pad.activeIndex - 1
            pad.activeIndex == index -> (index - 1).coerceAtLeast(0)
            else -> pad.activeIndex
        }
        return pad.copy(layers = layers, active = active.coerceIn(0, layers.size - 1))
    }

    /** Moves a layer one step up (towards the top) or down; the active layer follows it. */
    fun moveLayer(pad: SketchPad, index: Int, up: Boolean): SketchPad {
        val to = if (up) index + 1 else index - 1
        if (index !in pad.layers.indices || to !in pad.layers.indices) return pad
        val layers = pad.layers.toMutableList().apply { add(to, removeAt(index)) }
        val active = when (pad.activeIndex) {
            index -> to
            to -> index
            else -> pad.activeIndex
        }
        return pad.copy(layers = layers, active = active)
    }

    // ---- Eraser ----

    /**
     * The smudge eraser: rubs out only what the eraser circle passes over, splitting lines where it
     * cuts them. A filled shape keeps its fill when its outline is cut; a fill is rubbed out whole.
     */
    fun eraseArea(strokes: List<PadStroke>, path: List<Pt>, radius: Float): List<PadStroke> = strokes.flatMap { s ->
        val pts = s.pts()
        fun hit(p: Pt) = path.any { it.dist(p) < radius }
        when {
            pts.isEmpty() -> emptyList()
            pts.size == 1 -> if (hit(pts[0])) emptyList() else listOf(s)
            // A fill on its own (from the fill tool) has no line to cut: it goes if you rub inside it.
            s.width <= 0f -> if (path.any { contains(pts, it) } || pts.any(::hit)) emptyList() else listOf(s)
            else -> {
                val ring = if (s.closed) pts + pts.first() else pts
                val dense = densify(ring, radius / 3f)
                if (dense.none(::hit)) {
                    // Rubbing inside a filled shape takes the fill and leaves the line.
                    if (s.closed && s.fill != null && path.any { contains(pts, it) }) listOf(s.copy(fill = null)) else listOf(s)
                } else {
                    val runs = mutableListOf<MutableList<Pt>>()
                    var cur: MutableList<Pt>? = null
                    for (p in dense) {
                        if (hit(p)) cur = null else {
                            if (cur == null) { cur = mutableListOf(); runs += cur }
                            cur += p
                        }
                    }
                    // A closed line cut once stays one piece around the seam.
                    if (s.closed && runs.size >= 2 && !hit(dense.first()) && !hit(dense.last())) {
                        val last = runs.removeAt(runs.lastIndex)
                        runs[0] = (last + runs[0]).toMutableList()
                    }
                    val keptFill = if (s.closed && s.fill != null) listOf(s.copy(width = 0f)) else emptyList()
                    keptFill + runs.filter { it.size >= 2 }.map { r ->
                        s.copy(points = Geometry.rdp(r, 0.0008f).flatMap { listOf(it.x, it.y) }, closed = false, fill = null)
                    }
                }
            }
        }
    }

    private fun densify(pts: List<Pt>, step: Float): List<Pt> {
        if (pts.size < 2 || step <= 0f) return pts
        val out = ArrayList<Pt>()
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val n = kotlin.math.ceil(a.dist(b) / step).toInt().coerceAtLeast(1)
            for (k in 0 until n) out += a + (b - a) * (k.toFloat() / n)
        }
        out += pts.last()
        return out
    }

    // ---- Fill ----

    /**
     * Fills the area around [at] that the lines enclose, like a paint bucket: it works across
     * several strokes and jumps small gaps ([gap], pad units), so a hand-drawn pocket fills even when
     * it isn't one perfect closed line. Returns the area's outline, or null if it leaks to the edge.
     */
    fun floodFill(strokes: List<PadStroke>, at: Pt, padW: Float, padH: Float, gap: Float = 0.012f): List<Pt>? {
        // About 250 cells across a page, fewer on a big pad so it stays quick.
        var cell = 0.004f
        while ((padW / cell) * (padH / cell) > 400_000f) cell *= 1.25f
        val cols = kotlin.math.ceil(padW / cell).toInt() + 2
        val rows = kotlin.math.ceil(padH / cell).toInt() + 2
        fun cx(x: Float) = (x / cell).toInt() + 1
        fun cy(y: Float) = (y / cell).toInt() + 1
        val wall = BooleanArray(cols * rows)
        val gapCells = gap / cell
        for (s in strokes) {
            if (s.width <= 0f) continue
            val pts = s.pts()
            if (pts.isEmpty()) continue
            val r = (s.width / 360f / 2f) / cell + gapCells
            val ri = kotlin.math.ceil(r).toInt()
            val ring = if (s.closed && pts.size > 2) pts + pts.first() else pts
            for (p in densify(ring, cell / 2f)) {
                val px = cx(p.x)
                val py = cy(p.y)
                for (dy in -ri..ri) for (dx in -ri..ri) {
                    if (dx * dx + dy * dy > r * r) continue
                    val x = px + dx
                    val y = py + dy
                    if (x in 0 until cols && y in 0 until rows) wall[y * cols + x] = true
                }
            }
        }
        val sx = cx(at.x)
        val sy = cy(at.y)
        if (sx !in 1 until cols - 1 || sy !in 1 until rows - 1 || wall[sy * cols + sx]) return null
        // Flood the open cells; touching the border means the shape isn't closed.
        val region = BooleanArray(cols * rows)
        val queue = IntArray(cols * rows)
        var head = 0
        var tail = 0
        queue[tail++] = sy * cols + sx
        region[sy * cols + sx] = true
        while (head < tail) {
            val c = queue[head++]
            val x = c % cols
            val y = c / cols
            if (x <= 0 || y <= 0 || x >= cols - 1 || y >= rows - 1) return null
            for (n in intArrayOf(c - 1, c + 1, c - cols, c + cols)) {
                if (!region[n] && !wall[n]) { region[n] = true; queue[tail++] = n }
            }
        }
        // Grow back under the lines (by the gap allowance) so the fill meets the ink.
        val grow = kotlin.math.ceil(gapCells).toInt() + 1
        val filled = region.copyOf()
        for (c in 0 until cols * rows) {
            if (!region[c]) continue
            val x = c % cols
            val y = c / cols
            for (dy in -grow..grow) for (dx in -grow..grow) {
                if (dx * dx + dy * dy > grow * grow) continue
                val nx = x + dx
                val ny = y + dy
                if (nx in 1 until cols - 1 && ny in 1 until rows - 1) filled[ny * cols + nx] = true
            }
        }
        val outline = traceOutline(filled, cols, rows) ?: return null
        val poly = outline.map { (x, y) -> Pt((x - 1 + 0.5f) * cell, (y - 1 + 0.5f) * cell) }
        val simple = Geometry.rdp(poly + poly.first(), cell * 0.75f).dropLast(1)
        return if (simple.size >= 3) simple else null
    }

    /** The outer edge of the cells set in [mask], in order (Moore neighbour tracing). */
    private fun traceOutline(mask: BooleanArray, cols: Int, rows: Int): List<Pair<Int, Int>>? {
        val start = mask.indexOfFirst { it }.takeIf { it >= 0 } ?: return null
        val dx = intArrayOf(1, 1, 0, -1, -1, -1, 0, 1)
        val dy = intArrayOf(0, 1, 1, 1, 0, -1, -1, -1)
        fun on(x: Int, y: Int) = x in 0 until cols && y in 0 until rows && mask[y * cols + x]
        val sx = start % cols
        val sy = start / cols
        val out = ArrayList<Pair<Int, Int>>()
        var x = sx
        var y = sy
        var back = 4 // came from the west, which is empty
        val limit = cols * rows * 4
        var steps = 0
        var first: Pair<Int, Int>? = null
        while (steps++ < limit) {
            out += x to y
            var found = -1
            for (k in 1..8) {
                val d = (back + k) % 8
                if (on(x + dx[d], y + dy[d])) { found = d; break }
            }
            if (found < 0) break // a single cell
            val prev = (found + 7) % 8
            val nx = x + dx[found]
            val ny = y + dy[found]
            // The new backtrack points from the next cell to the last empty cell checked.
            val bx = x + dx[prev] - nx
            val by = y + dy[prev] - ny
            back = (0 until 8).first { dx[it] == bx && dy[it] == by }
            if (x == sx && y == sy) {
                if (first == null) first = nx to ny else if (first == nx to ny) break
            }
            x = nx
            y = ny
        }
        if (out.size > 1 && out.last() == out.first()) out.removeAt(out.lastIndex)
        return out
    }

    fun contains(poly: List<Pt>, p: Pt): Boolean {
        if (poly.size < 3) return false
        var inside = false
        var j = poly.lastIndex
        for (i in poly.indices) {
            val a = poly[i]
            val b = poly[j]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) inside = !inside
            j = i
        }
        return inside
    }

    fun distance(a: Pt, b: Pt) = hypot(a.x - b.x, a.y - b.y)
}

/** A soft fabric colour: [base], with an optional woven stripe (hickory), drawn with a [weave] texture. */
data class Fabric(val name: String, val base: Long, val stripe: Long? = null, val weave: Weave = Weave.TWILL, val swatch: Swatch? = null)

/** The texture a fabric fill is drawn with. */
@Serializable
enum class Weave(val label: String) {
    TWILL("Twill"),
    PLAIN("Plain weave"),
    CANVAS("Canvas"),
    KNIT("Knit"),
    RIB("Rib knit"),
    CORDUROY("Corduroy"),
    HERRINGBONE("Herringbone"),
    RIPSTOP("Ripstop"),
    WAFFLE("Waffle"),
    SMOOTH("Smooth"),
}

/**
 * The cloth to draw: fabric [index] (into [FABRICS]), recoloured with your own [colour] (ARGB) if
 * set (a stripe goes, it's a plain colour then), and drawn with [weave]; null with neither.
 */
fun cloth(index: Int?, colour: Long? = null, weave: Weave? = null, swatch: Swatch? = null): Fabric? {
    // A milled swatch carries its own colours and texture.
    if (swatch != null) return Fabric(swatch.name.ifBlank { swatch.motif.label }, swatch.ground or 0xFF000000, null, swatch.weave, swatch)
    val f = index?.let { FABRICS.getOrNull(it) }
    if (f == null && colour == null) return null
    val base = f ?: FABRICS[0]
    val c = colour?.let { it or 0xFF000000 }
    return Fabric(if (c != null) hex(c) else base.name, c ?: base.base, if (c != null) null else base.stripe, weave ?: base.weave)
}

/** "#1E2A47" for an ARGB colour. */
fun hex(argb: Long): String = "#" + (argb and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')

/** Reads "#1E2A47", "1e2a47" or "#abc" as an opaque ARGB colour, or null. */
fun parseHex(text: String): Long? {
    var t = text.trim().removePrefix("#")
    if (t.length == 3) t = t.map { "$it$it" }.joinToString("")
    if (t.length != 6 || t.any { it.lowercaseChar() !in "0123456789abcdef" }) return null
    return 0xFF000000 or t.toLong(16)
}

/**
 * A big swatch grid for contrast: rows of hues from deep to pale, then greys. ARGB, row by row
 * ([SWATCH_COLUMNS] a row).
 */
const val SWATCH_COLUMNS = 8

val SWATCHES: List<Long> = run {
    val hues = listOf(0f, 18f, 35f, 50f, 75f, 110f, 150f, 175f, 195f, 215f, 235f, 260f, 285f, 320f, 345f, 25f)
    val shades = listOf(0.22f to 0.55f, 0.36f to 0.6f, 0.5f to 0.62f, 0.66f to 0.55f, 0.8f to 0.45f)
    val out = ArrayList<Long>()
    // Each column is a hue (two blocks of eight hues), each row a shade.
    for (block in 0 until 2) for ((l, s) in shades) for (c in 0 until SWATCH_COLUMNS) out += hsl(hues[block * SWATCH_COLUMNS + c], s, l)
    // Greys and neutrals: ink to paper.
    listOf(0.08f, 0.2f, 0.32f, 0.45f, 0.58f, 0.72f, 0.86f, 0.96f).forEach { out += hsl(40f, 0.06f, it) }
    out
}

/** An opaque ARGB colour from hue (degrees), saturation and lightness (0..1). */
fun hsl(h: Float, s: Float, l: Float): Long {
    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val hh = ((h % 360f) + 360f) % 360f / 60f
    val x = c * (1f - kotlin.math.abs(hh % 2f - 1f))
    val (r, g, b) = when (hh.toInt()) {
        0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
    }
    val m = l - c / 2f
    fun ch(v: Float) = ((v + m).coerceIn(0f, 1f) * 255f + 0.5f).toLong()
    return 0xFF000000 or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
}

/** Fabric fills shared by sketches (and designs later): solid, slightly soft colours with a twill grain. */
val FABRICS = listOf(
    Fabric("Raw indigo", 0xFF1E2A47),
    Fabric("Faded indigo", 0xFF5D7398),
    Fabric("Black", 0xFF2B2B2F),
    Fabric("Ecru", 0xFFE6DCC4),
    Fabric("Duck brown", 0xFFA4744A),
    Fabric("Hickory stripe", 0xFFE4DDCC, stripe = 0xFF2C3654),
    Fabric("Olive", 0xFF66683F),
    Fabric("Rust", 0xFF9A4B2E),
    Fabric("Grey marl", 0xFF8E8E8C),
    Fabric("Sashiko white", 0xFFF4F1EA),
)
