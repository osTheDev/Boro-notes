package com.boro.notes.paint

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * The Paint canvas: a plain pixel grid (ARGB ints, no Android), like MS Paint. Nothing is
 * anti-aliased, so the paint bucket fills exactly what the lines enclose. Every drawing call returns
 * the area it changed ([IRect]) so the screen only copies that part to its bitmap.
 */

/** A pixel rectangle; [r] and [b] are exclusive. */
data class IRect(val l: Int, val t: Int, val r: Int, val b: Int) {
    val w get() = r - l
    val h get() = b - t
    val isEmpty get() = r <= l || b <= t

    fun union(o: IRect?): IRect = if (o == null || o.isEmpty) this else if (isEmpty) o else IRect(min(l, o.l), min(t, o.t), max(r, o.r), max(b, o.b))
    fun clip(w: Int, h: Int) = IRect(l.coerceIn(0, w), t.coerceIn(0, h), r.coerceIn(0, w), b.coerceIn(0, h))
    fun contains(x: Int, y: Int) = x in l until r && y in t until b

    companion object {
        val EMPTY = IRect(0, 0, 0, 0)
        fun around(x0: Int, y0: Int, x1: Int, y1: Int, pad: Int = 0) =
            IRect(min(x0, x1) - pad, min(y0, y1) - pad, max(x0, x1) + pad + 1, max(y0, y1) + pad + 1)
    }
}

/** A point on the canvas, in pixels (fractions allowed while a finger moves). */
data class PPt(val x: Float, val y: Float)

/** How a brush tip stamps: a round dot, a square, or a slanted calligraphy nib. */
enum class Tip { ROUND, SQUARE, SLANT }

/** How a closed shape is drawn: outline or solid (main colour), or outlined in the main colour and filled with the second. */
enum class ShapeStyle { OUTLINE, FILLED, BOTH }

enum class PaintShape { LINE, CURVE, BOX, ROUNDED, OVAL, TRIANGLE, POLYGON }

const val WHITE = 0xFFFFFFFF.toInt()
const val CLEAR = 0

/** A block of pixels lifted off the canvas (a selection, pasted text, an undo step). Alpha 0 is see-through. */
class Patch(val w: Int, val h: Int, val px: IntArray = IntArray(w * h)) {
    operator fun get(x: Int, y: Int) = px[y * w + x]

    fun flippedH() = Patch(w, h, IntArray(w * h) { i -> px[(i / w) * w + (w - 1 - i % w)] })
    fun flippedV() = Patch(w, h, IntArray(w * h) { i -> px[(h - 1 - i / w) * w + i % w] })

    /** Turned a quarter clockwise. */
    fun turned() = Patch(h, w, IntArray(w * h) { i ->
        val nx = i % h
        val ny = i / h
        // New (nx, ny) comes from old (ny, h - 1 - nx).
        px[(h - 1 - nx) * w + ny]
    })

    /** Stretched to [nw] × [nh] by nearest pixel, so it stays crisp. */
    fun scaled(nw: Int, nh: Int): Patch {
        val tw = max(1, nw)
        val th = max(1, nh)
        if (tw == w && th == h) return this
        return Patch(tw, th, IntArray(tw * th) { i ->
            val sx = ((i % tw) * w / tw).coerceIn(0, w - 1)
            val sy = ((i / tw) * h / th).coerceIn(0, h - 1)
            px[sy * w + sx]
        })
    }

    /** With every pixel of [colour] made see-through (Paint's "transparent selection"). */
    fun without(colour: Int) = Patch(w, h, IntArray(w * h) { i -> if (px[i] == colour) CLEAR else px[i] })
}

/** The fabric look for the paint bucket: a soft solid with a fine twill and (hickory) woven stripes. */
data class FabricInk(val base: Int, val stripe: Int? = null) {
    fun at(x: Int, y: Int): Int {
        if (stripe != null && x.mod(9) < 3) return stripe
        val ridge = (x + y).mod(5)
        return when (ridge) {
            0 -> shade(base, if (luma(base) < 0.4f) 0.10f else 0.16f)
            3 -> shade(base, -0.07f)
            else -> base
        }
    }

    companion object {
        private fun luma(c: Int) = (0.299f * ((c shr 16) and 255) + 0.587f * ((c shr 8) and 255) + 0.114f * (c and 255)) / 255f

        /** Lighter (k > 0, towards white) or darker (k < 0, towards black). */
        fun shade(c: Int, k: Float): Int {
            fun ch(v: Int) = if (k >= 0) (v + (255 - v) * k).roundToInt() else (v * (1 + k)).roundToInt()
            return (c and 0xFF000000.toInt()) or (ch((c shr 16) and 255) shl 16) or (ch((c shr 8) and 255) shl 8) or ch(c and 255)
        }
    }
}

class Raster(val w: Int, val h: Int, val px: IntArray = IntArray(w * h) { WHITE }) {
    init { require(px.size == w * h) }

    val full get() = IRect(0, 0, w, h)

    operator fun get(x: Int, y: Int): Int = if (x in 0 until w && y in 0 until h) px[y * w + x] else CLEAR

    fun set(x: Int, y: Int, c: Int) { if (x in 0 until w && y in 0 until h) px[y * w + x] = c }

    fun copy() = Raster(w, h, px.copyOf())

    // ---- Pens ----

    /** One stamp of a brush tip of [size] px centred on (x, y). */
    fun dab(x: Int, y: Int, size: Int, tip: Tip, c: Int): IRect {
        if (size <= 1) { set(x, y, c); return IRect(x, y, x + 1, y + 1).clip(w, h) }
        val r = size / 2
        val lo = -r
        val hi = size - 1 - r
        when (tip) {
            Tip.SQUARE -> for (dy in lo..hi) for (dx in lo..hi) set(x + dx, y + dy, c)
            Tip.ROUND -> {
                val rr = size / 2f
                for (dy in lo..hi) for (dx in lo..hi) {
                    val fx = dx + 0.5f - (size % 2) * 0.5f
                    val fy = dy + 0.5f - (size % 2) * 0.5f
                    if (fx * fx + fy * fy <= rr * rr + 0.25f) set(x + dx, y + dy, c)
                }
            }
            // A nib leaning at 45°: thin going one way, broad the other.
            Tip.SLANT -> for (i in lo..hi) { set(x + i, y - i, c); set(x + i + 1, y - i, c) }
        }
        return if (tip == Tip.SLANT) IRect(x + lo, y - hi, x + hi + 2, y - lo + 1).clip(w, h)
        else IRect(x + lo, y + lo, x + hi + 1, y + hi + 1).clip(w, h)
    }

    /** A straight line of dabs from one pixel to another (Bresenham, so 1 px lines have no gaps or doubles). */
    fun line(x0: Int, y0: Int, x1: Int, y1: Int, size: Int, tip: Tip, c: Int): IRect {
        var x = x0
        var y = y0
        val dx = abs(x1 - x0)
        val dy = -abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1
        var err = dx + dy
        var dirty = IRect.EMPTY
        while (true) {
            dirty = dirty.union(dab(x, y, size, tip, c))
            if (x == x1 && y == y1) break
            val e2 = 2 * err
            if (e2 >= dy) { err += dy; x += sx }
            if (e2 <= dx) { err += dx; y += sy }
        }
        return dirty
    }

    fun polyline(pts: List<PPt>, size: Int, tip: Tip, c: Int, closed: Boolean = false): IRect {
        if (pts.isEmpty()) return IRect.EMPTY
        var dirty = dab(pts[0].x.px(), pts[0].y.px(), size, tip, c)
        for (i in 1 until pts.size) dirty = dirty.union(line(pts[i - 1].x.px(), pts[i - 1].y.px(), pts[i].x.px(), pts[i].y.px(), size, tip, c))
        if (closed && pts.size > 2) dirty = dirty.union(line(pts.last().x.px(), pts.last().y.px(), pts[0].x.px(), pts[0].y.px(), size, tip, c))
        return dirty
    }

    /** A puff of the spray can: [count] random pixels within [radius] (a seeded [rng] keeps tests repeatable). */
    fun spray(x: Int, y: Int, radius: Int, count: Int, c: Int, rng: Random): IRect {
        repeat(count) {
            val a = rng.nextDouble() * 2 * PI
            val d = sqrt(rng.nextDouble()) * radius
            set(x + (cos(a) * d).roundToInt(), y + (sin(a) * d).roundToInt(), c)
        }
        return IRect(x - radius, y - radius, x + radius + 1, y + radius + 1).clip(w, h)
    }

    // ---- Paint bucket ----

    /**
     * Fills the area of one colour around (x, y), out to wherever the colour changes, with [c]
     * (or the [fabric] pattern). [tolerance] (0..255 per channel) lets it spread over near colours.
     * It never crosses pixels that are [walls] (a locked garment outline); tapping right on one fills beside it.
     */
    fun flood(x: Int, y: Int, c: Int, tolerance: Int = 0, fabric: FabricInk? = null, walls: ((Int) -> Boolean)? = null): IRect {
        if (x !in 0 until w || y !in 0 until h) return IRect.EMPTY
        if (walls != null && walls(y * w + x)) {
            val (nx, ny) = beside(x, y, walls) ?: return IRect.EMPTY
            return flood(nx, ny, c, tolerance, fabric, walls)
        }
        val target = px[y * w + x]
        if (fabric == null && target == c && tolerance == 0) return IRect.EMPTY
        val mask = BooleanArray(w * h)
        fun match(i: Int) = !mask[i] && near(px[i], target, tolerance) && (walls == null || !walls(i))
        var minX = x; var maxX = x; var minY = y; var maxY = y
        var stack = IntArray(1024)
        var sp = 0
        fun push(v: Int) {
            if (sp == stack.size) stack = stack.copyOf(stack.size * 2)
            stack[sp++] = v
        }
        push(y * w + x)
        while (sp > 0) {
            val i = stack[--sp]
            if (!match(i)) continue
            val row = i / w
            var l = i % w
            var r = l
            while (l > 0 && match(row * w + l - 1)) l--
            while (r < w - 1 && match(row * w + r + 1)) r++
            for (cx in l..r) mask[row * w + cx] = true
            minX = min(minX, l); maxX = max(maxX, r); minY = min(minY, row); maxY = max(maxY, row)
            for (ny in intArrayOf(row - 1, row + 1)) {
                if (ny !in 0 until h) continue
                var cx = l
                while (cx <= r) {
                    if (match(ny * w + cx)) {
                        push(ny * w + cx)
                        while (cx <= r && match(ny * w + cx)) cx++
                    }
                    cx++
                }
            }
        }
        for (yy in minY..maxY) for (xx in minX..maxX) {
            val i = yy * w + xx
            if (mask[i]) px[i] = fabric?.at(xx, yy) ?: c
        }
        return IRect(minX, minY, maxX + 1, maxY + 1)
    }

    /** The nearest pixel to (x, y) that isn't a wall, within a line's width or so. */
    private fun beside(x: Int, y: Int, walls: (Int) -> Boolean): Pair<Int, Int>? {
        for (d in 1..4) for (dy in -d..d) for (dx in -d..d) {
            if (max(abs(dx), abs(dy)) != d) continue
            val nx = x + dx
            val ny = y + dy
            if (nx in 0 until w && ny in 0 until h && !walls(ny * w + nx)) return nx to ny
        }
        return null
    }

    // ---- Shapes ----

    /** Draws a shape dragged from [a] to [b]. [bend] is a curve's pull point; [points] are a polygon's corners. */
    fun shape(
        kind: PaintShape, a: PPt, b: PPt, size: Int, outline: Int, fill: Int, style: ShapeStyle,
        bend: PPt? = null, points: List<PPt> = emptyList(),
    ): IRect {
        val pts = PaintGeometry.outline(kind, a, b, bend, points)
        if (pts.isEmpty()) return IRect.EMPTY
        val closed = kind != PaintShape.LINE && kind != PaintShape.CURVE
        var dirty = IRect.EMPTY
        if (closed && style != ShapeStyle.OUTLINE) dirty = dirty.union(fillPolygon(pts, if (style == ShapeStyle.FILLED) outline else fill))
        if (!closed || style != ShapeStyle.FILLED) dirty = dirty.union(polyline(pts, size, Tip.ROUND, outline, closed))
        return dirty
    }

    /** Fills a polygon (even-odd, pixel centres), like Paint's filled shapes. */
    fun fillPolygon(pts: List<PPt>, c: Int): IRect {
        val mask = PaintGeometry.polygonMask(pts, w, h) ?: return IRect.EMPTY
        for (y in mask.rect.t until mask.rect.b) for (x in mask.rect.l until mask.rect.r) {
            if (mask.has(x, y)) px[y * w + x] = c
        }
        return mask.rect
    }

    // ---- Selection ----

    /** Copies [rect] (only the pixels inside [mask] when given) into a patch. */
    fun lift(rect: IRect, mask: Mask? = null): Patch {
        val r = rect.clip(w, h)
        val p = Patch(max(1, r.w), max(1, r.h))
        for (y in r.t until r.b) for (x in r.l until r.r) {
            if (mask == null || mask.has(x, y)) p.px[(y - r.t) * p.w + (x - r.l)] = px[y * w + x]
        }
        return p
    }

    /** Paints over [rect] (or just [mask]'s pixels) with [c], e.g. where a selection was lifted from. */
    fun clear(rect: IRect, c: Int, mask: Mask? = null): IRect {
        val r = rect.clip(w, h)
        for (y in r.t until r.b) for (x in r.l until r.r) if (mask == null || mask.has(x, y)) px[y * w + x] = c
        return r
    }

    /** Stamps [p] with its top-left at (x, y); see-through pixels leave the canvas showing. */
    fun stamp(p: Patch, x: Int, y: Int): IRect {
        for (py in 0 until p.h) {
            val cy = y + py
            if (cy !in 0 until h) continue
            for (pxl in 0 until p.w) {
                val cx = x + pxl
                if (cx !in 0 until w) continue
                val v = p.px[py * p.w + pxl]
                if ((v ushr 24) != 0) px[cy * w + cx] = v
            }
        }
        return IRect(x, y, x + p.w, y + p.h).clip(w, h)
    }

    /** Puts [p] back exactly, see-through pixels included (undo). */
    fun put(p: Patch, x: Int, y: Int) {
        for (py in 0 until p.h) System.arraycopy(p.px, py * p.w, px, (y + py) * w + x, p.w)
    }

    /** A new canvas [nw] × [nh] with this one at the top-left and [bg] around it. */
    fun resized(nw: Int, nh: Int, bg: Int): Raster {
        val out = Raster(nw, nh, IntArray(nw * nh) { bg })
        val cw = min(w, nw)
        for (y in 0 until min(h, nh)) System.arraycopy(px, y * w, out.px, y * nw, cw)
        return out
    }

    private fun Float.px() = floor(this).toInt()

    companion object {
        fun near(a: Int, b: Int, tol: Int): Boolean {
            if (a == b) return true
            if (tol <= 0) return false
            for (s in intArrayOf(24, 16, 8, 0)) if (abs(((a shr s) and 255) - ((b shr s) and 255)) > tol) return false
            return true
        }
    }
}

/** Which pixels of a rectangle are picked (a freeform selection or a filled shape). */
class Mask(val rect: IRect, private val bits: BooleanArray) {
    fun has(x: Int, y: Int) = rect.contains(x, y) && bits[(y - rect.t) * rect.w + (x - rect.l)]
    val count get() = bits.count { it }
}

object PaintGeometry {
    /** The outline of a shape as points (closed shapes don't repeat the first point). */
    fun outline(kind: PaintShape, a: PPt, b: PPt, bend: PPt? = null, points: List<PPt> = emptyList()): List<PPt> {
        val l = min(a.x, b.x); val r = max(a.x, b.x); val t = min(a.y, b.y); val btm = max(a.y, b.y)
        return when (kind) {
            PaintShape.LINE -> listOf(a, b)
            PaintShape.CURVE -> {
                val c = bend ?: return listOf(a, b)
                (0..32).map { i ->
                    val s = i / 32f
                    val u = 1 - s
                    PPt(u * u * a.x + 2 * u * s * c.x + s * s * b.x, u * u * a.y + 2 * u * s * c.y + s * s * b.y)
                }
            }
            PaintShape.BOX -> listOf(PPt(l, t), PPt(r, t), PPt(r, btm), PPt(l, btm))
            PaintShape.TRIANGLE -> listOf(PPt((l + r) / 2, t), PPt(r, btm), PPt(l, btm))
            PaintShape.OVAL -> {
                val cx = (l + r) / 2; val cy = (t + btm) / 2
                val rx = (r - l) / 2; val ry = (btm - t) / 2
                val n = (max(rx, ry) / 2).roundToInt().coerceIn(24, 180)
                (0 until n).map { i -> val q = 2 * PI * i / n; PPt(cx + rx * cos(q).toFloat(), cy + ry * sin(q).toFloat()) }
            }
            PaintShape.ROUNDED -> {
                val rad = min(r - l, btm - t) * 0.22f
                val out = ArrayList<PPt>()
                fun arc(cx: Float, cy: Float, from: Double) {
                    for (i in 0..8) { val q = from + (PI / 2) * i / 8; out += PPt(cx + rad * cos(q).toFloat(), cy + rad * sin(q).toFloat()) }
                }
                arc(r - rad, t + rad, -PI / 2)
                arc(r - rad, btm - rad, 0.0)
                arc(l + rad, btm - rad, PI / 2)
                arc(l + rad, t + rad, PI)
                out
            }
            PaintShape.POLYGON -> points
        }
    }

    /**
     * Snaps a line's end so it runs at a multiple of [stepDeg] degrees from [a] (0 = free). For a
     * box or oval with [square], makes it a perfect square or circle.
     */
    fun constrain(kind: PaintShape, a: PPt, b: PPt, stepDeg: Int, square: Boolean): PPt {
        if (kind == PaintShape.LINE || kind == PaintShape.CURVE || kind == PaintShape.POLYGON) {
            if (stepDeg <= 0) return b
            val len = hypot(b.x - a.x, b.y - a.y)
            val ang = atan2(b.y - a.y, b.x - a.x)
            val step = Math.toRadians(stepDeg.toDouble())
            val snapped = (Math.round(ang / step) * step)
            return PPt(a.x + len * cos(snapped).toFloat(), a.y + len * sin(snapped).toFloat())
        }
        if (!square) return b
        val d = max(abs(b.x - a.x), abs(b.y - a.y))
        return PPt(a.x + if (b.x >= a.x) d else -d, a.y + if (b.y >= a.y) d else -d)
    }

    /** The pixels whose centres lie inside [pts] (even-odd), clipped to the canvas; null if none. */
    fun polygonMask(pts: List<PPt>, w: Int, h: Int): Mask? {
        if (pts.size < 3) return null
        val rect = IRect(
            floor(pts.minOf { it.x }).toInt(), floor(pts.minOf { it.y }).toInt(),
            floor(pts.maxOf { it.x }).toInt() + 2, floor(pts.maxOf { it.y }).toInt() + 2,
        ).clip(w, h)
        if (rect.isEmpty) return null
        val bits = BooleanArray(rect.w * rect.h)
        val xs = FloatArray(pts.size)
        for (y in rect.t until rect.b) {
            val cy = y + 0.5f
            var n = 0
            for (i in pts.indices) {
                val p = pts[i]; val q = pts[(i + 1) % pts.size]
                if ((p.y <= cy && q.y > cy) || (q.y <= cy && p.y > cy)) xs[n++] = p.x + (cy - p.y) / (q.y - p.y) * (q.x - p.x)
            }
            xs.sort(0, n)
            var k = 0
            while (k + 1 < n) {
                val from = max(rect.l, kotlin.math.ceil(xs[k] - 0.5f).toInt())
                val to = min(rect.r - 1, floor(xs[k + 1] - 0.5f).toInt())
                for (x in from..to) bits[(y - rect.t) * rect.w + (x - rect.l)] = true
                k += 2
            }
        }
        return Mask(rect, bits)
    }
}

/**
 * Undo and redo for the canvas. [begin] notes the canvas before a change; [end] keeps only the part
 * that changed (before and after), so long histories stay small. Size changes keep whole canvases.
 */
class PaintHistory(private val maxPixels: Int = 12_000_000, private val maxSteps: Int = 60) {
    private class Step(val beforeW: Int, val beforeH: Int, val afterW: Int, val afterH: Int, val rect: IRect, val before: Patch, val after: Patch) {
        val pixels get() = before.px.size + after.px.size
    }

    private val undos = ArrayDeque<Step>()
    private val redos = ArrayDeque<Step>()
    private var pending: Raster? = null

    val canUndo get() = undos.isNotEmpty()
    val canRedo get() = redos.isNotEmpty()

    fun begin(r: Raster) { pending = r.copy() }

    /** Throws away the change in progress, putting [r] back how it was at [begin]. */
    fun cancel(r: Raster): IRect? {
        val before = pending ?: return null
        pending = null
        if (before.w != r.w || before.h != r.h) return null
        System.arraycopy(before.px, 0, r.px, 0, r.px.size)
        return r.full
    }

    /** Whether a change has begun and not yet ended. */
    val isPending get() = pending != null

    /** Puts back [rect] as it was at [begin], to redraw a live preview (a shape being dragged). */
    fun revert(r: Raster, rect: IRect) {
        val before = pending ?: return
        if (before.w != r.w || before.h != r.h) return
        val c = rect.clip(r.w, r.h)
        if (c.isEmpty) return
        for (y in c.t until c.b) System.arraycopy(before.px, y * r.w + c.l, r.px, y * r.w + c.l, c.w)
    }

    /** Records the change since [begin] in [dirty]. */
    fun end(r: Raster, dirty: IRect?) {
        val before = pending ?: return
        pending = null
        val d = dirty?.clip(r.w, r.h) ?: return
        if (d.isEmpty) return
        push(Step(before.w, before.h, r.w, r.h, d, before.lift(d), r.lift(d)))
    }

    /** Records a size change (or anything that replaces the whole canvas). */
    fun replaced(before: Raster, after: Raster) {
        pending = null
        push(Step(before.w, before.h, after.w, after.h, before.full, before.lift(before.full), after.lift(after.full)))
    }

    /** Steps back; returns the canvas to show (a new one if the size changed) and what changed. */
    fun undo(r: Raster): Pair<Raster, IRect>? {
        val s = undos.removeLastOrNull() ?: return null
        redos.addLast(s)
        return apply(r, s.beforeW, s.beforeH, s.rect, s.before)
    }

    fun redo(r: Raster): Pair<Raster, IRect>? {
        val s = redos.removeLastOrNull() ?: return null
        undos.addLast(s)
        val rect = if (s.beforeW != s.afterW || s.beforeH != s.afterH) IRect(0, 0, s.afterW, s.afterH) else s.rect
        return apply(r, s.afterW, s.afterH, rect, s.after)
    }

    fun clear() { undos.clear(); redos.clear(); pending = null }

    private fun apply(r: Raster, w: Int, h: Int, rect: IRect, p: Patch): Pair<Raster, IRect> {
        val target = if (r.w == w && r.h == h) r else Raster(w, h)
        target.put(p, rect.l, rect.t)
        return target to target.full.let { if (target === r) rect else it }
    }

    private fun push(s: Step) {
        undos.addLast(s)
        redos.clear()
        var total = undos.sumOf { it.pixels }
        while ((undos.size > maxSteps || total > maxPixels) && undos.size > 1) total -= undos.removeFirst().pixels
    }
}
