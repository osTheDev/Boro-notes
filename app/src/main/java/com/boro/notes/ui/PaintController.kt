package com.boro.notes.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.boro.notes.paint.FabricInk
import com.boro.notes.paint.IRect
import com.boro.notes.paint.Mask
import com.boro.notes.paint.OutlineMask
import com.boro.notes.paint.PPt
import com.boro.notes.paint.PaintOutline
import com.boro.notes.paint.PaintGeometry
import com.boro.notes.paint.PaintHistory
import com.boro.notes.paint.PaintShape
import com.boro.notes.paint.Patch
import com.boro.notes.paint.Raster
import com.boro.notes.paint.ShapeStyle
import com.boro.notes.paint.Tip
import com.boro.notes.sketch.Pt
import com.boro.notes.studio.FABRICS
import com.boro.notes.studio.Pad
import com.boro.notes.studio.PaintRef
import java.io.File
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

enum class PaintTool { PENCIL, BRUSH, SPRAY, ERASER, BUCKET, PICKER, SHAPE, TEXT, SELECT }

/** A piece of the picture lifted by Select (or new text), floating above the canvas until it's put down. */
class Floating(
    val patch: Patch,
    val x: Float,
    val y: Float,
    val w: Float = patch.w.toFloat(),
    val h: Float = patch.h.toFloat(),
    /** Where it was lifted from (and where copies were stamped), for undo. */
    val touched: IRect,
    cached: ImageBitmap? = null,
) {
    val image: ImageBitmap = cached ?: patchBitmap(patch).asImageBitmap()
    val ix get() = floor(x).toInt()
    val iy get() = floor(y).toInt()
    val iw get() = max(1, w.roundToInt())
    val ih get() = max(1, h.roundToInt())

    fun copy(patch: Patch = this.patch, x: Float = this.x, y: Float = this.y, w: Float = this.w, h: Float = this.h, touched: IRect = this.touched) =
        Floating(patch, x, y, w, h, touched, if (patch === this.patch) image else null)
}

private fun patchBitmap(p: Patch): Bitmap = Bitmap.createBitmap(p.px, p.w, p.h, Bitmap.Config.ARGB_8888)

/** One finger on the canvas, from down to up. Two fingers cancel it (to zoom instead). */
interface PaintSession {
    fun move(p: PPt) {}
    fun end() {}
    fun cancel() {}
}

/**
 * The Paint screen's state: the pixels (a [Raster] mirrored into an Android bitmap for drawing),
 * undo, the tool settings and the view. Plain state objects so the gesture loop always reads the
 * current values.
 */
class PaintController(
    initial: Raster,
    /** Canvas background: what the eraser paints and what grows into new canvas. */
    bg: Int,
    outline: PaintOutline? = null,
    private val onOutline: (PaintOutline) -> Unit = {},
    private val onChange: () -> Unit,
) {
    var raster: Raster by mutableStateOf(initial)
        private set
    /** The garment outline locked under the paint, or null for a plain canvas. It's never in [raster]. */
    var outline: PaintOutline? by mutableStateOf(outline)
        private set
    private var outlineMask: OutlineMask? = outline?.let { OutlineMask(it, initial.w, initial.h) }
    private var bitmap: Bitmap = freshBitmap()
    var image: ImageBitmap by mutableStateOf(bitmap.asImageBitmap())
        private set
    /** Bumped whenever pixels change, so the canvas redraws. */
    var version by mutableIntStateOf(0)
        private set
    val history = PaintHistory()
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    var bg by mutableStateOf(bg)
        private set

    /** Changes the background for the eraser and new canvas; what's already there keeps its colour. */
    fun changeBackground(argb: Int) {
        bg = argb
        // The outline shows through every background the canvas has had.
        val ground = argb.toLong() and 0xFFFFFFFFL
        outline?.let { o -> if (ground !in o.grounds) changeOutline { it.copy(grounds = it.grounds + ground) } }
    }

    fun changeOutline(change: (PaintOutline) -> PaintOutline) {
        val next = change(outline ?: return)
        if (next == outline) return
        outline = next
        outlineMask = OutlineMask(next, raster.w, raster.h)
        show(raster.full)
        onOutline(next)
    }

    /** The picture as it looks, outline and all, for sharing. */
    fun flattened(): IntArray = outlineMask?.compose(raster, raster.full) ?: raster.px.copyOf()

    // ---- Tools and their settings ----
    var tool by mutableStateOf(PaintTool.PENCIL)
    /** The tool to go back to after the colour picker. */
    var lastTool = PaintTool.PENCIL
    var primary by mutableStateOf(0xFF000000.toInt())
    var secondary by mutableStateOf(0xFFFFFFFF.toInt())
    var pencilSize by mutableIntStateOf(1)
    var brushSize by mutableIntStateOf(6)
    var brushTip by mutableStateOf(Tip.ROUND)
    var spraySize by mutableIntStateOf(16)
    var sprayDensity by mutableIntStateOf(24)
    var eraserSize by mutableIntStateOf(16)
    var shape by mutableStateOf(PaintShape.BOX)
    var shapeStyle by mutableStateOf(ShapeStyle.OUTLINE)
    var shapeSize by mutableIntStateOf(2)
    var snapDeg by mutableIntStateOf(15)
    var square by mutableStateOf(false)
    /** -1 fills with the main colour, else a fabric from [FABRICS]. */
    var fillFabric by mutableIntStateOf(-1)
    var tolerance by mutableIntStateOf(0)
    var selectFree by mutableStateOf(false)
    /** Selections leave the background colour see-through (Paint's transparent selection). */
    var selectClear by mutableStateOf(true)
    var textSize by mutableIntStateOf(32)
    var textBold by mutableStateOf(false)
    var mirror by mutableStateOf(false)
    var straighten by mutableStateOf(false)
    var pixelGrid by mutableStateOf(true)
    var guideGrid by mutableStateOf(false)

    // ---- Work in progress ----
    var floating by mutableStateOf<Floating?>(null)
        private set
    /** A box or freeform outline being dragged out by Select, in canvas px. */
    var selecting by mutableStateOf<List<PPt>>(emptyList())
        private set
    /** A curve drawn as a line, waiting for a drag to bend it. */
    var curve by mutableStateOf<Pair<PPt, PPt>?>(null)
        private set
    private var curveDirty: IRect = IRect.EMPTY
    /** A polygon's corners so far. */
    var polygon by mutableStateOf<List<PPt>>(emptyList())
        private set
    private var polygonDirty: IRect = IRect.EMPTY
    /** Where the Text tool was tapped, while its dialog is open. */
    var textAt by mutableStateOf<PPt?>(null)

    // ---- View: the canvas fitted to the box, then zoomed/panned by two fingers ----
    var viewW by mutableStateOf(0f)
    var viewH by mutableStateOf(0f)
    var zoom by mutableStateOf(1f)
    var pan by mutableStateOf(Offset.Zero)
    /** Screen px per dp, for finger-sized hit areas. */
    var density = 1f

    val fit: Float get() = if (viewW <= 0f) 1f else min((viewW - 24 * density) / raster.w, (viewH - 24 * density) / raster.h).coerceAtLeast(0.05f)
    val scale: Float get() = fit * zoom
    val origin: Offset get() = Offset((viewW - raster.w * fit) / 2, (viewH - raster.h * fit) / 2)

    fun toCanvas(p: Offset): PPt {
        val o = origin
        return PPt((p.x - o.x - pan.x) / scale, (p.y - o.y - pan.y) / scale)
    }

    fun zoomBy(centroid: Offset, k: Float, move: Offset) {
        val newZoom = (zoom * k).coerceIn(0.5f, 64f / fit.coerceAtLeast(0.01f))
        val kk = newZoom / zoom
        val anchor = centroid - origin
        pan = anchor - (anchor - pan) * kk + move
        zoom = newZoom
    }

    fun resetView() { zoom = 1f; pan = Offset.Zero }

    /** Zooms so one canvas pixel is [screenPx] screen pixels, keeping the centre in place. */
    fun zoomTo(screenPx: Float) {
        val c = Offset(viewW / 2, viewH / 2)
        zoomBy(c, (screenPx / fit) / zoom, Offset.Zero)
    }

    // ---- Pixels ----

    /** Copies [r] of the raster into the bitmap the canvas draws. */
    fun show(r: IRect?) {
        val c = (r ?: return).clip(raster.w, raster.h)
        if (c.isEmpty) return
        val mask = outlineMask
        if (mask == null) bitmap.setPixels(raster.px, c.t * raster.w + c.l, raster.w, c.l, c.t, c.w, c.h)
        else bitmap.setPixels(mask.compose(raster, c), 0, c.w, c.l, c.t, c.w, c.h)
        version++
    }

    private fun replaceRaster(next: Raster) {
        raster = next
        outlineMask = outline?.let { OutlineMask(it, next.w, next.h) }
        bitmap = freshBitmap()
        image = bitmap.asImageBitmap()
        version++
    }

    private fun freshBitmap(): Bitmap = Bitmap.createBitmap(raster.w, raster.h, Bitmap.Config.ARGB_8888).also {
        it.setPixels(flattened(), 0, raster.w, 0, 0, raster.w, raster.h)
    }

    private fun committed() {
        canUndo = history.canUndo
        canRedo = history.canRedo
        onChange()
    }

    fun undo() {
        if (cancelPending()) return
        val (r, rect) = history.undo(raster) ?: return
        if (r !== raster) replaceRaster(r) else show(rect)
        committed()
    }

    fun redo() {
        finishPending()
        val (r, rect) = history.redo(raster) ?: return
        if (r !== raster) replaceRaster(r) else show(rect)
        committed()
    }

    /** Puts down whatever is half done (a floating selection, a curve, a polygon), e.g. before switching tools. */
    fun finishPending() {
        floating?.let { commitFloating(); return }
        if (curve != null) { curve = null; history.end(raster, curveDirty); committed() }
        if (polygon.isNotEmpty()) closePolygon()
    }

    /** Throws away whatever is half done. Returns true if there was something. */
    fun cancelPending(): Boolean {
        if (floating == null && curve == null && polygon.isEmpty() && !history.isPending) return false
        floating = null
        curve = null
        polygon = emptyList()
        selecting = emptyList()
        history.cancel(raster)
        show(raster.full)
        return true
    }

    fun pick(t: PaintTool) {
        if (t == tool) return
        finishPending()
        if (t == PaintTool.PICKER && tool != PaintTool.PICKER) lastTool = tool
        tool = t
    }

    fun swapColours() { val p = primary; primary = secondary; secondary = p }

    fun clearCanvas() {
        finishPending()
        history.begin(raster)
        history.end(raster, raster.clear(raster.full, bg))
        show(raster.full)
        committed()
    }

    fun resize(w: Int, h: Int) {
        finishPending()
        if (w == raster.w && h == raster.h) return
        val before = raster
        val next = raster.resized(w, h, bg)
        history.replaced(before, next)
        replaceRaster(next)
        resetView()
        committed()
    }

    // ---- Gestures ----

    fun begin(p: PPt): PaintSession? = when (tool) {
        PaintTool.PENCIL -> PenSession(p, pencilSize, Tip.SQUARE, primary, straightenable = true)
        PaintTool.BRUSH -> PenSession(p, brushSize, brushTip, primary, straightenable = true)
        PaintTool.ERASER -> PenSession(p, eraserSize, Tip.SQUARE, bg, straightenable = false)
        PaintTool.SPRAY -> SpraySession(p)
        PaintTool.BUCKET -> object : PaintSession {
            override fun end() = fillAt(p)
        }
        PaintTool.PICKER -> object : PaintSession {
            override fun end() {
                val c = raster[floor(p.x).toInt(), floor(p.y).toInt()]
                if ((c ushr 24) != 0) primary = c
                tool = lastTool
            }
        }
        PaintTool.TEXT -> object : PaintSession {
            override fun end() { finishPending(); textAt = p }
        }
        PaintTool.SHAPE -> when {
            shape == PaintShape.CURVE && curve != null -> BendSession()
            shape == PaintShape.POLYGON -> PolygonSession(p)
            else -> ShapeSession(p)
        }
        PaintTool.SELECT -> selectSession(p)
    }

    /** Where Mirror folds: the garment's centre, or the middle of the canvas. */
    val mirrorX: Float get() = outline?.axis ?: (raster.w / 2f)

    private fun mirrored(p: PPt) = PPt(2 * mirrorX - p.x, p.y)

    private inner class PenSession(start: PPt, val size: Int, val tip: Tip, val colour: Int, val straightenable: Boolean) : PaintSession {
        private val pts = arrayListOf(start)
        private var dirty: IRect

        init {
            finishPending()
            history.begin(raster)
            dirty = seg(start, start)
            show(dirty)
        }

        private fun seg(a: PPt, b: PPt): IRect {
            var d = raster.line(a.x.ix(), a.y.ix(), b.x.ix(), b.y.ix(), size, tip, colour)
            if (mirror) {
                val ma = mirrored(a); val mb = mirrored(b)
                d = d.union(raster.line(ma.x.ix(), ma.y.ix(), mb.x.ix(), mb.y.ix(), size, tip, colour))
            }
            return d
        }

        override fun move(p: PPt) {
            val d = seg(pts.last(), p)
            pts += p
            dirty = dirty.union(d)
            show(d)
        }

        override fun end() {
            if (straightenable && straighten && pts.size > 2) {
                // Run it through the sketch engine (in pad units) and redraw what comes back.
                val w = raster.w.toFloat()
                val clean = Pad.stroke(pts.map { Pt(it.x / w, it.y / w) }, 0L, 1f, straighten = true, levelDeg = if (snapDeg > 0) snapDeg else 0)
                if (clean != null && !clean.smooth) {
                    history.revert(raster, dirty)
                    val out = clean.pts().map { PPt(it.x * w, it.y * w) }
                    var d = raster.polyline(out, size, tip, colour, clean.closed)
                    if (mirror) d = d.union(raster.polyline(out.map(::mirrored), size, tip, colour, clean.closed))
                    show(dirty)
                    dirty = dirty.union(d)
                    show(d)
                }
            }
            history.end(raster, dirty)
            committed()
        }

        override fun cancel() { history.cancel(raster); show(dirty) }
    }

    private inner class SpraySession(start: PPt) : PaintSession {
        private val rng = Random(System.nanoTime())
        private var dirty: IRect

        init {
            finishPending()
            history.begin(raster)
            dirty = puff(start)
        }

        private fun puff(p: PPt): IRect {
            var d = raster.spray(p.x.ix(), p.y.ix(), spraySize, sprayDensity, primary, rng)
            if (mirror) { val m = mirrored(p); d = d.union(raster.spray(m.x.ix(), m.y.ix(), spraySize, sprayDensity, primary, rng)) }
            show(d)
            return d
        }

        override fun move(p: PPt) { dirty = dirty.union(puff(p)) }
        override fun end() { history.end(raster, dirty); committed() }
        override fun cancel() { history.cancel(raster); show(dirty) }
    }

    private fun fillAt(p: PPt) {
        finishPending()
        history.begin(raster)
        val fabric = FABRICS.getOrNull(fillFabric)?.let { f -> FabricInk(f.base.toInt(), f.stripe?.toInt()) }
        val d = raster.flood(p.x.ix(), p.y.ix(), primary, tolerance, fabric, outlineMask?.walls)
        history.end(raster, d)
        show(d)
        if (!d.isEmpty) committed()
    }

    private fun drawShape(kind: PaintShape, a: PPt, b: PPt, bend: PPt? = null, points: List<PPt> = emptyList()): IRect =
        raster.shape(kind, a, b, shapeSize, primary, secondary, shapeStyle, bend, points)

    private inner class ShapeSession(val a: PPt) : PaintSession {
        private var b = a
        private var dirty = IRect.EMPTY

        init { finishPending(); history.begin(raster) }

        override fun move(p: PPt) {
            b = PaintGeometry.constrain(shape, a, p, snapDeg, square)
            history.revert(raster, dirty)
            val before = dirty
            dirty = drawShape(shape, a, b)
            show(before.union(dirty))
        }

        override fun end() {
            if (hypot(b.x - a.x, b.y - a.y) < 1.5f) { cancel(); return }
            if (shape == PaintShape.CURVE) {
                // Now drag anywhere to bend it.
                curve = a to b
                curveDirty = dirty
                return
            }
            history.end(raster, dirty)
            committed()
        }

        override fun cancel() { history.cancel(raster); show(dirty) }
    }

    private inner class BendSession : PaintSession {
        private val line = curve!!
        private var dirty = curveDirty

        override fun move(p: PPt) {
            history.revert(raster, dirty)
            val before = dirty
            dirty = drawShape(PaintShape.CURVE, line.first, line.second, bend = p)
            show(before.union(dirty))
        }

        override fun end() {
            curve = null
            history.end(raster, dirty.union(curveDirty))
            committed()
        }

        override fun cancel() {
            history.revert(raster, dirty)
            dirty = drawShape(PaintShape.LINE, line.first, line.second)
            show(dirty.union(curveDirty))
        }
    }

    /** Each tap adds a corner; tapping the first corner again (or Done) closes it. */
    private inner class PolygonSession(p: PPt) : PaintSession {
        private val closing: Boolean
        private var at = p

        init {
            if (polygon.isEmpty()) { finishPending(); history.begin(raster) }
            val first = polygon.firstOrNull()
            closing = first != null && polygon.size >= 3 && hypot(first.x - p.x, first.y - p.y) * scale < 28 * density
            if (!closing) { polygon = polygon + PPt(p.x, p.y); preview() }
        }

        private fun preview() {
            history.revert(raster, polygonDirty)
            val before = polygonDirty
            polygonDirty = raster.polyline(polygon, shapeSize, Tip.ROUND, primary)
            show(before.union(polygonDirty))
        }

        override fun move(p: PPt) {
            if (closing) return
            at = PaintGeometry.constrain(PaintShape.LINE, polygon.getOrElse(polygon.size - 2) { p }, p, snapDeg, false)
            polygon = polygon.dropLast(1) + at
            preview()
        }

        override fun end() { if (closing) closePolygon() }

        override fun cancel() {
            if (closing) return
            polygon = polygon.dropLast(1)
            if (polygon.isEmpty()) { history.cancel(raster); show(polygonDirty); polygonDirty = IRect.EMPTY } else preview()
        }
    }

    /** Draws the polygon as a closed shape in the shape style. */
    fun closePolygon() {
        val pts = polygon
        polygon = emptyList()
        history.revert(raster, polygonDirty)
        val d = if (pts.size >= 3) drawShape(PaintShape.POLYGON, pts[0], pts[0], points = pts)
        else raster.polyline(pts, shapeSize, Tip.ROUND, primary)
        val all = d.union(polygonDirty)
        polygonDirty = IRect.EMPTY
        show(all)
        history.end(raster, all)
        committed()
    }

    // ---- Select ----

    private fun selectSession(p: PPt): PaintSession? {
        val f = floating
        if (f != null) {
            val handle = 28 * density / scale
            if (abs(p.x - (f.x + f.w)) < handle && abs(p.y - (f.y + f.h)) < handle) return StretchSession(f, p)
            if (p.x >= f.x && p.x <= f.x + f.w && p.y >= f.y && p.y <= f.y + f.h) return MoveSession(f, p)
            commitFloating()
        } else {
            finishPending()
        }
        return MarqueeSession(p)
    }

    private inner class MarqueeSession(val a: PPt) : PaintSession {
        private val pts = arrayListOf(a)

        override fun move(p: PPt) {
            pts += p
            selecting = if (selectFree) pts.toList() else box(a, p)
        }

        override fun end() {
            val outline = selecting
            selecting = emptyList()
            if (outline.size < 3) return
            val mask = if (selectFree) PaintGeometry.polygonMask(outline, raster.w, raster.h) ?: return else null
            val rect = mask?.rect ?: IRect(
                floor(outline.minOf { it.x }).toInt(), floor(outline.minOf { it.y }).toInt(),
                floor(outline.maxOf { it.x }).toInt() + 1, floor(outline.maxOf { it.y }).toInt() + 1,
            ).clip(raster.w, raster.h)
            if (rect.w < 2 || rect.h < 2) return
            lift(rect, mask)
        }

        override fun cancel() { selecting = emptyList() }
    }

    private fun box(a: PPt, b: PPt) = listOf(a, PPt(b.x, a.y), b, PPt(a.x, b.y))

    private fun lift(rect: IRect, mask: Mask?) {
        history.begin(raster)
        var patch = raster.lift(rect, mask)
        // Outside a freeform outline is already see-through.
        if (selectClear) patch = patch.without(bg)
        raster.clear(rect, bg, mask)
        show(rect)
        floating = Floating(patch, rect.l.toFloat(), rect.t.toFloat(), touched = rect)
    }

    fun selectAll() {
        finishPending()
        tool = PaintTool.SELECT
        lift(raster.full, null)
    }

    private inner class MoveSession(val f: Floating, val start: PPt) : PaintSession {
        override fun move(p: PPt) { floating = f.copy(x = f.x + p.x - start.x, y = f.y + p.y - start.y) }
        override fun cancel() { floating = f }
    }

    private inner class StretchSession(val f: Floating, val start: PPt) : PaintSession {
        override fun move(p: PPt) {
            var w = (f.w + p.x - start.x).coerceAtLeast(2f)
            var h = (f.h + p.y - start.y).coerceAtLeast(2f)
            if (square) {
                // Keep its shape.
                val k = max(w / f.w, h / f.h)
                w = f.w * k; h = f.h * k
            }
            floating = f.copy(w = w, h = h)
        }
        override fun cancel() { floating = f }
    }

    private fun stampFloating(f: Floating): IRect = raster.stamp(f.patch.scaled(f.iw, f.ih), f.ix, f.iy)

    fun commitFloating() {
        val f = floating ?: return
        floating = null
        val d = stampFloating(f)
        show(d)
        history.end(raster, d.union(f.touched))
        committed()
    }

    fun flipFloating(horizontal: Boolean) {
        val f = floating ?: return
        floating = f.copy(patch = if (horizontal) f.patch.flippedH() else f.patch.flippedV())
    }

    fun turnFloating() {
        val f = floating ?: return
        val cx = f.x + f.w / 2; val cy = f.y + f.h / 2
        floating = f.copy(patch = f.patch.turned(), x = cx - f.h / 2, y = cy - f.w / 2, w = f.h, h = f.w)
    }

    /** Stamps a copy where it is and keeps the piece floating, nudged aside so the copy shows. */
    fun copyFloating() {
        val f = floating ?: return
        val d = stampFloating(f)
        show(d)
        val nudge = max(8f, 16 * density / scale)
        floating = f.copy(x = f.x + nudge, y = f.y + nudge, touched = f.touched.union(d))
    }

    fun deleteFloating() {
        val f = floating ?: return
        floating = null
        history.end(raster, f.touched)
        committed()
    }

    /** Text becomes a floating piece so it can be moved before it's put down. */
    fun placeText(patch: Patch, at: PPt) {
        textAt = null
        finishPending()
        history.begin(raster)
        floating = Floating(patch, at.x, at.y - patch.h / 2f, touched = IRect.EMPTY)
    }

    private fun Float.ix() = floor(this).toInt()

    companion object {
        fun load(file: File, w: Int, h: Int, bg: Int): Raster {
            val decoded = if (file.exists()) runCatching {
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888; inScaled = false })
            }.getOrNull() else null
            if (decoded == null) return Raster(w, h, IntArray(w * h) { bg })
            val px = IntArray(decoded.width * decoded.height)
            decoded.getPixels(px, 0, decoded.width, 0, 0, decoded.width, decoded.height)
            return Raster(decoded.width, decoded.height, px)
        }

        /** A saved picture as it looks, with its outline laid in, for thumbnails. */
        fun picture(context: Context, ref: PaintRef): ImageBitmap {
            val r = load(fileFor(context, ref.file), ref.w, ref.h, ref.bg.toInt())
            val px = ref.outline?.let { OutlineMask(it, r.w, r.h).compose(r, r.full) } ?: r.px
            return Bitmap.createBitmap(px, r.w, r.h, Bitmap.Config.ARGB_8888).asImageBitmap()
        }

        /** Writes [px] as a PNG, via a temporary file so a half-written picture never replaces a good one. */
        fun save(file: File, px: IntArray, w: Int, h: Int): Boolean = runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            val bmp = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
            tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            tmp.renameTo(file) || run { tmp.copyTo(file, overwrite = true); tmp.delete() }
        }.getOrDefault(false)

        fun fileFor(context: Context, name: String) = File(File(context.filesDir, "images"), name)
    }
}
