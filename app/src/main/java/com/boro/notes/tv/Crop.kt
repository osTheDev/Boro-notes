package com.boro.notes.tv

import kotlin.math.min

/** The TV is a 4:3 CRT, so every slideshow photo is cropped to 4:3. */
const val TV_ASPECT = 4f / 3f

/** Largest size sent to the Pi (it makes its own thumb/big copies). */
const val TV_MAX_W = 1600
const val TV_MAX_H = 1200

/** A part of an image, in its pixels. */
data class CropRect(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * Where the 4:3 frame sits on a photo: [cx], [cy] its centre as fractions of the photo, [zoom] 1 =
 * the biggest 4:3 that fits, larger = closer in. Plain Kotlin so it's tested without Android.
 */
data class Crop4x3(val cx: Float = 0.5f, val cy: Float = 0.5f, val zoom: Float = 1f) {

    /** The frame in the photo's pixels, kept inside the photo. */
    fun rect(imgW: Int, imgH: Int): CropRect {
        val (w, h) = frameSize(imgW, imgH, zoom)
        val left = (cx * imgW - w / 2f).coerceIn(0f, (imgW - w).toFloat())
        val top = (cy * imgH - h / 2f).coerceIn(0f, (imgH - h).toFloat())
        return CropRect(left.toInt(), top.toInt(), w, h)
    }

    /**
     * Drag the photo under the frame by ([dx], [dy]) screen pixels while the frame is [viewW] wide on
     * screen, and pinch by [scale] (1 = none). The photo follows the finger, so the frame moves the
     * other way.
     */
    fun moved(imgW: Int, imgH: Int, viewW: Float, dx: Float, dy: Float, scale: Float = 1f): Crop4x3 {
        val z = (zoom * scale).coerceIn(1f, MAX_ZOOM)
        val (w, _) = frameSize(imgW, imgH, z)
        val pxPerView = w / viewW // photo pixels per screen pixel
        return copy(cx = cx - dx * pxPerView / imgW, cy = cy - dy * pxPerView / imgH, zoom = z).clamped(imgW, imgH)
    }

    /** Pulls the centre back so the frame stays on the photo. */
    fun clamped(imgW: Int, imgH: Int): Crop4x3 {
        val r = rect(imgW, imgH)
        return copy(cx = (r.left + r.width / 2f) / imgW, cy = (r.top + r.height / 2f) / imgH)
    }

    companion object {
        const val MAX_ZOOM = 6f

        fun frameSize(imgW: Int, imgH: Int, zoom: Float): Pair<Int, Int> {
            val baseW = min(imgW.toFloat(), imgH * TV_ASPECT)
            val w = (baseW / zoom.coerceAtLeast(1f)).coerceAtLeast(4f)
            return w.toInt() to (w / TV_ASPECT).toInt()
        }

        /** Output size for a crop: never upscaled, never past [TV_MAX_W] × [TV_MAX_H]. */
        fun outputSize(r: CropRect): Pair<Int, Int> {
            val w = min(r.width, TV_MAX_W)
            return w to (w / TV_ASPECT).toInt()
        }
    }
}
