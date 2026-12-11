package com.boro.notes.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.util.LruCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Cloth for the tarot mat. Textures are colour-free tiles (white and black at low alpha over the
 * cloth colour), so one tile serves every tone, a two-tone fade, and both orientations. Tiles are
 * seamless and made once per texture and screen density.
 */
internal object MatCloth {
    const val FELT = 0
    const val SASHIKO = 1
    const val PLAIN = 2
    const val TWILL = 3
    const val PAPER = 4
    const val VELVET = 5

    private val tiles = LruCache<String, ImageBitmap>(6)

    fun textured(pattern: Int) = pattern == FELT || pattern == TWILL || pattern == PAPER || pattern == VELVET

    /** A seamless texture tile for [pattern] at [density] px per dp, or null for untextured cloth. */
    fun tile(pattern: Int, density: Float): ImageBitmap? {
        if (!textured(pattern)) return null
        val key = "$pattern@$density"
        tiles.get(key)?.let { return it }
        val made = runCatching { make(pattern, density) }.getOrNull() ?: return null
        tiles.put(key, made)
        return made
    }

    private fun make(pattern: Int, d: Float): ImageBitmap {
        // Twill ribs need the tile to be a whole number of ribs across.
        val rib = (3.2f * d).roundToInt().coerceAtLeast(3)
        val size = (ceil(150f * d / rib) * rib).toInt().coerceIn(rib * 8, 1024)
        val v = FloatArray(size * size) // brightness shift per pixel, about -0.2..0.2
        val rnd = kotlin.random.Random(pattern * 7919 + 17)
        val mottle = Noise(size, cells = 5, seed = pattern * 31 + 1)
        val cloud = Noise(size, cells = 18, seed = pattern * 31 + 2)
        when (pattern) {
            TWILL -> {
                val ribs = size / rib
                val ribAmp = FloatArray(ribs) { 0.75f + rnd.nextFloat() * 0.5f }
                val weft = FloatArray(size) { rnd.nextFloat() }
                for (y in 0 until size) for (x in 0 until size) {
                    val t = ((x + y) % size).toFloat()
                    val r = (t / rib).toInt() % ribs
                    // A soft rounded rib: light on its crown, shadow in the groove.
                    val crown = sin(2f * PI.toFloat() * t / rib)
                    v[y * size + x] = 0.075f * crown * ribAmp[r] +
                        0.03f * (weft[y] - 0.5f) +
                        0.05f * (mottle.at(x, y) - 0.5f) +
                        0.035f * (rnd.nextFloat() - 0.5f)
                }
            }
            FELT -> {
                for (y in 0 until size) for (x in 0 until size) {
                    v[y * size + x] = 0.07f * (mottle.at(x, y) - 0.5f) + 0.05f * (cloud.at(x, y) - 0.5f) + 0.05f * (rnd.nextFloat() - 0.5f)
                }
            }
            PAPER -> {
                for (y in 0 until size) for (x in 0 until size) {
                    v[y * size + x] = 0.06f * (mottle.at(x, y) - 0.5f) + 0.04f * (cloud.at(x, y) - 0.5f) + 0.045f * (rnd.nextFloat() - 0.5f)
                }
            }
            VELVET -> {
                // Pile brushed one way: faint vertical streaks and a broad sheen.
                val nap = FloatArray(size) { rnd.nextFloat() }
                val napSmooth = FloatArray(size) { i -> (nap[i] + nap[(i + 1) % size] + nap[(i + size - 1) % size]) / 3f }
                for (y in 0 until size) for (x in 0 until size) {
                    v[y * size + x] = 0.10f * (mottle.at(x, y) - 0.5f) + 0.035f * (napSmooth[x] - 0.5f) + 0.02f * (rnd.nextFloat() - 0.5f)
                }
            }
        }
        val px = IntArray(size * size) { i -> shade(v[i]) }
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.setPixels(px, 0, size, 0, 0, size, size)
        val canvas = AndroidCanvas(bmp)
        when (pattern) {
            FELT -> fibres(canvas, size, rnd, count = (size * size / 160), len = 3f * d..9f * d, width = 0.55f * d, alpha = 14..30, curl = 0.9f)
            PAPER -> {
                fibres(canvas, size, rnd, count = size * size / 2200, len = 8f * d..26f * d, width = 0.45f * d, alpha = 10..22, curl = 0.25f)
                // A few flecks pressed into the sheet.
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                repeat(size * size / 9000) {
                    p.color = android.graphics.Color.argb(26 + rnd.nextInt(20), 0, 0, 0)
                    val x = rnd.nextFloat() * size
                    val y = rnd.nextFloat() * size
                    wrapped(size, x, y) { ox, oy -> canvas.drawCircle(x + ox, y + oy, (0.4f + rnd.nextFloat() * 0.5f) * d, p) }
                }
            }
        }
        return bmp.asImageBitmap()
    }

    /** White (lighter) or black (darker) at a low alpha. */
    private fun shade(v: Float): Int {
        val a = (kotlin.math.abs(v) * 255f * 1.6f).roundToInt().coerceIn(0, 110)
        return if (v >= 0) android.graphics.Color.argb(a, 255, 255, 255) else android.graphics.Color.argb(a, 0, 0, 0)
    }

    /** Short curved strokes, light and dark, wrapped around the tile edges so it stays seamless. */
    private fun fibres(canvas: AndroidCanvas, size: Int, rnd: kotlin.random.Random, count: Int, len: ClosedFloatingPointRange<Float>, width: Float, alpha: IntRange, curl: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND }
        val path = android.graphics.Path()
        repeat(count) {
            val light = rnd.nextFloat() < 0.55f
            val a = alpha.first + rnd.nextInt(alpha.last - alpha.first + 1)
            p.color = if (light) android.graphics.Color.argb(a, 255, 255, 255) else android.graphics.Color.argb(a, 0, 0, 0)
            val x = rnd.nextFloat() * size
            val y = rnd.nextFloat() * size
            val l = len.start + rnd.nextFloat() * (len.endInclusive - len.start)
            val ang = rnd.nextFloat() * 2f * PI.toFloat()
            val bend = (rnd.nextFloat() - 0.5f) * curl
            val ex = x + cos(ang) * l
            val ey = y + sin(ang) * l
            val cx = (x + ex) / 2 + cos(ang + PI.toFloat() / 2) * l * bend
            val cy = (y + ey) / 2 + sin(ang + PI.toFloat() / 2) * l * bend
            wrapped(size, x, y, reach = l) { ox, oy ->
                path.reset()
                path.moveTo(x + ox, y + oy)
                path.quadTo(cx + ox, cy + oy, ex + ox, ey + oy)
                canvas.drawPath(path, p)
            }
        }
    }

    /** Runs [draw] at each tile offset where something at [x], [y] within [reach] would show. */
    private inline fun wrapped(size: Int, x: Float, y: Float, reach: Float = 4f, draw: (Float, Float) -> Unit) {
        val s = size.toFloat()
        for (ox in -1..1) for (oy in -1..1) {
            val dx = ox * s
            val dy = oy * s
            if (x + dx + reach < 0 || x + dx - reach > s || y + dy + reach < 0 || y + dy - reach > s) continue
            draw(dx, dy)
        }
    }

    /** Smooth, tileable value noise in 0..1. */
    private class Noise(private val size: Int, private val cells: Int, seed: Int) {
        private val grid = kotlin.random.Random(seed).let { r -> FloatArray(cells * cells) { r.nextFloat() } }
        fun at(x: Int, y: Int): Float {
            val fx = x.toFloat() / size * cells
            val fy = y.toFloat() / size * cells
            val ix = floor(fx).toInt()
            val iy = floor(fy).toInt()
            val tx = smooth(fx - ix)
            val ty = smooth(fy - iy)
            fun g(i: Int, j: Int) = grid[(j.mod(cells)) * cells + i.mod(cells)]
            val a = g(ix, iy) + (g(ix + 1, iy) - g(ix, iy)) * tx
            val b = g(ix, iy + 1) + (g(ix + 1, iy + 1) - g(ix, iy + 1)) * tx
            return a + (b - a) * ty
        }
        private fun smooth(t: Float) = t * t * (3f - 2f * t)
    }
}

/**
 * Paints the whole mat cloth: [tone] (fading to [tone2] towards the edges if set), the texture tile,
 * sashiko crosses for that pattern, the light, and the edge finish.
 */
internal fun DrawScope.drawMatCloth(tone: Color, tone2: Color?, pattern: Int, tile: ImageBitmap?, light: Int, edge: Int, d: Float) {
    val centre = Offset(size.width / 2, size.height * 0.45f)
    val reach = maxOf(size.width, size.height) * 0.75f
    if (tone2 != null) {
        drawRect(Brush.radialGradient(listOf(tone, tone, tone2), center = centre, radius = reach))
    } else {
        drawRect(tone)
    }
    if (tile != null) drawRect(ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)))
    val lightCloth = tone.luminance() > 0.45f
    if (pattern == MatCloth.SASHIKO) {
        val thread = if (lightCloth) Color.Black.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.16f)
        val step = 34f * d
        val a = 5f * d
        var y = step / 2
        var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) step / 2 else step
            while (x < size.width) {
                drawLine(thread, Offset(x - a, y), Offset(x + a, y), strokeWidth = 1.6f * d)
                drawLine(thread, Offset(x, y - a), Offset(x, y + a), strokeWidth = 1.6f * d)
                x += step
            }
            y += step
            row++
        }
    }
    when (light) {
        1 -> {
            // Candlelight: a warm pool in the middle, the corners fall into shadow.
            drawRect(Brush.radialGradient(listOf(Color(0xFFFFB45A).copy(alpha = 0.13f), Color.Transparent), center = centre, radius = reach * 0.8f))
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.42f)), center = centre, radius = reach))
        }
        2 -> drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.12f)), center = centre, radius = reach))
        else -> drawRect(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent, Color.Black.copy(alpha = 0.28f)), center = centre, radius = reach),
        )
    }
    val thread = if (lightCloth) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.22f)
    fun stitch(inset: Float, colour: Color) = drawRoundRect(
        colour,
        topLeft = Offset(inset, inset),
        size = Size(size.width - 2 * inset, size.height - 2 * inset),
        cornerRadius = CornerRadius(maxOf(4f * d, 22f * d - inset)),
        style = Stroke(1.4f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f * d, 6f * d))),
    )
    when (edge) {
        0 -> stitch(9f * d, thread)
        1 -> {
            // A gold cord set just inside the edge, catching the light along its top.
            val inset = 8f * d
            val gold = Brush.linearGradient(
                listOf(Color(0xFFE9CD84), Color(0xFFB08A3C), Color(0xFF7A5A20), Color(0xFFC9A55A)),
                start = Offset.Zero, end = Offset(size.width, size.height),
            )
            drawRoundRect(
                Color.Black.copy(alpha = 0.35f), topLeft = Offset(inset, inset + 1.2f * d), size = Size(size.width - 2 * inset, size.height - 2 * inset),
                cornerRadius = CornerRadius(14f * d), style = Stroke(2.6f * d),
            )
            drawRoundRect(
                gold, topLeft = Offset(inset, inset), size = Size(size.width - 2 * inset, size.height - 2 * inset),
                cornerRadius = CornerRadius(14f * d), style = Stroke(2.4f * d),
            )
        }
        2 -> {
            stitch(8f * d, thread)
            stitch(14f * d, thread.copy(alpha = thread.alpha * 0.7f))
        }
    }
}
