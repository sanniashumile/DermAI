package com.skinai.app.ml

import android.graphics.Bitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Finds the spot in the middle of a photo and measures it. Used for:
 *  - the live distance check on the camera (is the spot too small or too big in the frame?)
 *  - comparing the first and latest photo of a tracked spot (size, shape, colour).
 *
 * Method: blur a small grey copy, pick a threshold that splits the centre of the photo into
 * darker and lighter pixels (Otsu), take the dark region nearest the centre, fill its holes,
 * then measure it. This is a simple image method, not a model. It works for a mole or dark
 * spot on lighter skin, and returns null when there is no clear spot (for example a rash, or
 * a photo of something else).
 *
 * All thresholds below are starting values; tune them on real phone photos.
 */
object SpotMeasure {

    /** Live check: the spot's width as a share of the photo's width. Below this, move closer. */
    const val MIN_DIAMETER = 0.05f
    /** Above this, move back. */
    const val MAX_DIAMETER = 0.80f

    /** Comparison: size ratio outside 1 +/- this counts as a change. */
    const val SIZE_CHANGE = 0.25f
    /** Comparison: change in outline score (relative) or asymmetry that counts as a change. */
    const val SHAPE_IRREGULARITY_CHANGE = 0.20f
    const val SHAPE_ASYMMETRY_CHANGE = 0.12f
    /** Comparison: colour difference (CIE Lab, relative to the skin around it) that counts as a change. */
    const val COLOUR_CHANGE = 8f
    const val COLOUR_LIGHTNESS_CHANGE = 5f

    /** Darker and lighter pixels must differ by at least this (0..255) to call it a spot. */
    private const val MIN_CONTRAST = 18f
    /** Ignore dark bits smaller than this share of the analysed circle. */
    private const val MIN_AREA = 0.0015f

    data class Spot(
        /** Spot area as a share of the analysed square. */
        val area: Float,
        /** Width of a circle with the same area, as a share of the square's side. */
        val diameter: Float,
        /** Perimeter² / (4π·area): higher means a more ragged outline. Compare between photos only. */
        val irregularity: Float,
        /** 0 = the shape matches itself turned 180°, higher = more lopsided. */
        val asymmetry: Float,
        /** The spot runs off the edge of the analysed circle (too close, or not centred). */
        val touchesEdge: Boolean,
        /** Spot colour minus surrounding skin colour, in CIE Lab (L, a, b). Null for grey input. */
        val colourContrast: FloatArray?
    )

    enum class Distance { OK, MOVE_CLOSER, MOVE_BACK, NO_SPOT }

    enum class Change { SAME, LARGER, SMALLER, DIFFERENT, DARKER, LIGHTER, UNKNOWN }

    data class Comparison(val size: Change, val shape: Change, val colour: Change, val sizeRatio: Float?)

    // ---- Public API ---------------------------------------------------------------------

    /** Live distance advice from a camera frame's centre square of luminance values. */
    fun distance(luma: FloatArray, side: Int): Distance {
        val spot = find(luma, null, side) ?: return Distance.NO_SPOT
        return when {
            spot.touchesEdge || spot.diameter > MAX_DIAMETER -> Distance.MOVE_BACK
            spot.diameter < MIN_DIAMETER -> Distance.MOVE_CLOSER
            else -> Distance.OK
        }
    }

    /** Measures the spot in the centre square of [bitmap]. */
    fun measure(bitmap: Bitmap, side: Int = 192): Spot? {
        val s = min(bitmap.width, bitmap.height)
        val crop = Bitmap.createBitmap(bitmap, (bitmap.width - s) / 2, (bitmap.height - s) / 2, s, s)
        val small = Bitmap.createScaledBitmap(crop, side, side, true)
        val px = IntArray(side * side)
        small.getPixels(px, 0, side, 0, 0, side, side)
        if (small !== crop) small.recycle()
        if (crop !== bitmap) crop.recycle()
        val grey = FloatArray(px.size) { i ->
            val p = px[i]
            0.299f * (p shr 16 and 0xFF) + 0.587f * (p shr 8 and 0xFF) + 0.114f * (p and 0xFF)
        }
        return find(grey, px, side)
    }

    /** Compares an older and a newer measurement of the same spot. */
    fun compare(old: Spot?, new: Spot?): Comparison {
        if (old == null || new == null) return Comparison(Change.UNKNOWN, Change.UNKNOWN, Change.UNKNOWN, null)

        val ratio = new.area / old.area
        val size = when {
            ratio > 1 + SIZE_CHANGE -> Change.LARGER
            ratio < 1 / (1 + SIZE_CHANGE) -> Change.SMALLER
            else -> Change.SAME
        }

        val irregChange = abs(new.irregularity - old.irregularity) / ((new.irregularity + old.irregularity) / 2)
        val asymChange = abs(new.asymmetry - old.asymmetry)
        val shape = if (irregChange > SHAPE_IRREGULARITY_CHANGE || asymChange > SHAPE_ASYMMETRY_CHANGE) Change.DIFFERENT else Change.SAME

        val colour = run {
            val a = old.colourContrast ?: return@run Change.UNKNOWN
            val b = new.colourContrast ?: return@run Change.UNKNOWN
            val dL = b[0] - a[0]
            val dE = sqrt((b[0] - a[0]).pow(2) + (b[1] - a[1]).pow(2) + (b[2] - a[2]).pow(2))
            when {
                dE <= COLOUR_CHANGE -> Change.SAME
                dL < -COLOUR_LIGHTNESS_CHANGE -> Change.DARKER
                dL > COLOUR_LIGHTNESS_CHANGE -> Change.LIGHTER
                else -> Change.DIFFERENT
            }
        }
        return Comparison(size, shape, colour, ratio)
    }

    // ---- Segmentation -------------------------------------------------------------------

    /**
     * [grey] is a [side] x [side] square. [rgb] (same size, ARGB ints) is optional and only
     * used for colour. Returns null when no clear spot is found.
     */
    internal fun find(grey: FloatArray, rgb: IntArray?, side: Int): Spot? {
        val n = side * side
        val g = blur(blur(grey, side), side)

        // Analyse a centred circle; the corners often hold background, shadow or vignetting.
        val c = (side - 1) / 2f
        val radius = side * 0.48f
        val inDisk = BooleanArray(n)
        var diskCount = 0
        for (y in 0 until side) for (x in 0 until side) {
            val dx = x - c; val dy = y - c
            if (dx * dx + dy * dy <= radius * radius) { inDisk[y * side + x] = true; diskCount++ }
        }
        if (diskCount == 0) return null

        val (threshold, contrast) = otsu(g, inDisk)
        if (contrast < MIN_CONTRAST) return null

        val dark = BooleanArray(n) { inDisk[it] && g[it] < threshold }

        // Connected dark regions; keep the one that best covers the centre.
        val label = IntArray(n)
        var bestLabel = 0
        var bestScore = 0.0
        var next = 1
        val queue = IntArray(n)
        val minArea = (MIN_AREA * diskCount).toInt().coerceAtLeast(4)
        for (start in 0 until n) {
            if (!dark[start] || label[start] != 0) continue
            var head = 0; var tail = 0
            queue[tail++] = start; label[start] = next
            var area = 0; var sx = 0.0; var sy = 0.0
            while (head < tail) {
                val i = queue[head++]
                area++
                val x = i % side; val y = i / side
                sx += x; sy += y
                if (x > 0) { val j = i - 1; if (dark[j] && label[j] == 0) { label[j] = next; queue[tail++] = j } }
                if (x < side - 1) { val j = i + 1; if (dark[j] && label[j] == 0) { label[j] = next; queue[tail++] = j } }
                if (y > 0) { val j = i - side; if (dark[j] && label[j] == 0) { label[j] = next; queue[tail++] = j } }
                if (y < side - 1) { val j = i + side; if (dark[j] && label[j] == 0) { label[j] = next; queue[tail++] = j } }
            }
            if (area >= minArea) {
                val dist = sqrt((sx / area - c).pow(2) + (sy / area - c).pow(2)) / radius
                if (dist < 0.6) {
                    // Prefer big regions near the centre
                    val score = area * (1.0 - dist)
                    if (score > bestScore) { bestScore = score; bestLabel = next }
                }
            }
            next++
        }
        if (bestLabel == 0) return null

        // The spot, with holes filled (anything not reachable from the border counts as spot).
        val mask = BooleanArray(n) { label[it] == bestLabel }
        val outside = BooleanArray(n)
        var head = 0; var tail = 0
        for (i in 0 until n) {
            val x = i % side; val y = i / side
            if ((x == 0 || y == 0 || x == side - 1 || y == side - 1) && !mask[i]) { outside[i] = true; queue[tail++] = i }
        }
        while (head < tail) {
            val i = queue[head++]
            val x = i % side; val y = i / side
            if (x > 0) { val j = i - 1; if (!mask[j] && !outside[j]) { outside[j] = true; queue[tail++] = j } }
            if (x < side - 1) { val j = i + 1; if (!mask[j] && !outside[j]) { outside[j] = true; queue[tail++] = j } }
            if (y > 0) { val j = i - side; if (!mask[j] && !outside[j]) { outside[j] = true; queue[tail++] = j } }
            if (y < side - 1) { val j = i + side; if (!mask[j] && !outside[j]) { outside[j] = true; queue[tail++] = j } }
        }
        for (i in 0 until n) if (!outside[i]) mask[i] = true

        // Area, perimeter, centroid, edge contact
        var area = 0; var perimeter = 0; var edge = 0
        var sx = 0.0; var sy = 0.0
        val edgeRadius = radius - 1.5f
        for (y in 0 until side) for (x in 0 until side) {
            val i = y * side + x
            if (!mask[i]) continue
            area++; sx += x; sy += y
            val border = x == 0 || y == 0 || x == side - 1 || y == side - 1 ||
                !mask[i - 1] || !mask[i + 1] || !mask[i - side] || !mask[i + side]
            if (border) {
                perimeter++
                val dx = x - c; val dy = y - c
                if (dx * dx + dy * dy >= edgeRadius * edgeRadius) edge++
            }
        }
        if (area == 0) return null
        val cx = sx / area; val cy = sy / area

        // Asymmetry: how much of the shape doesn't overlap its own 180° turn about the centroid
        var overlap = 0
        for (y in 0 until side) for (x in 0 until side) {
            if (!mask[y * side + x]) continue
            val rx = (2 * cx - x).roundToInt(); val ry = (2 * cy - y).roundToInt()
            if (rx in 0 until side && ry in 0 until side && mask[ry * side + rx]) overlap++
        }

        val colour = rgb?.let { colourContrast(it, mask, inDisk, dark) }

        return Spot(
            area = area.toFloat() / n,
            diameter = (2 * sqrt(area / PI) / side).toFloat(),
            irregularity = (perimeter.toDouble().pow(2) / (4 * PI * area)).toFloat(),
            asymmetry = 1f - overlap.toFloat() / area,
            touchesEdge = perimeter > 0 && edge.toFloat() / perimeter > 0.15f,
            colourContrast = colour
        )
    }

    /** Mean Lab of the spot minus mean Lab of the lighter skin around it. */
    private fun colourContrast(rgb: IntArray, mask: BooleanArray, inDisk: BooleanArray, dark: BooleanArray): FloatArray? {
        val spot = DoubleArray(3); var ns = 0
        val skin = DoubleArray(3); var nk = 0
        for (i in rgb.indices) {
            val isSpot = mask[i]
            val isSkin = inDisk[i] && !mask[i] && !dark[i]
            if (!isSpot && !isSkin) continue
            val lab = rgbToLab(rgb[i])
            if (isSpot) { for (k in 0..2) spot[k] += lab[k]; ns++ } else { for (k in 0..2) skin[k] += lab[k]; nk++ }
        }
        if (ns == 0 || nk == 0) return null
        return FloatArray(3) { k -> (spot[k] / ns - skin[k] / nk).toFloat() }
    }

    private fun otsu(g: FloatArray, inDisk: BooleanArray): Pair<Float, Float> {
        val hist = IntArray(256)
        var total = 0
        for (i in g.indices) if (inDisk[i]) { hist[g[i].toInt().coerceIn(0, 255)]++; total++ }
        var sumAll = 0.0
        for (v in 0..255) sumAll += v * hist[v].toDouble()
        var wB = 0; var sumB = 0.0
        var best = -1.0; var bestT = 128; var bestContrast = 0f
        for (t in 0..255) {
            wB += hist[t]
            if (wB == 0) continue
            val wF = total - wB
            if (wF == 0) break
            sumB += t * hist[t].toDouble()
            val mB = sumB / wB
            val mF = (sumAll - sumB) / wF
            val between = wB.toDouble() * wF * (mB - mF) * (mB - mF)
            if (between > best) { best = between; bestT = t + 1; bestContrast = (mF - mB).toFloat() }
        }
        return bestT.toFloat() to bestContrast
    }

    private fun blur(g: FloatArray, side: Int): FloatArray {
        val out = FloatArray(g.size)
        for (y in 0 until side) for (x in 0 until side) {
            var s = 0f; var k = 0
            for (dy in -1..1) for (dx in -1..1) {
                val xx = x + dx; val yy = y + dy
                if (xx in 0 until side && yy in 0 until side) { s += g[yy * side + xx]; k++ }
            }
            out[y * side + x] = s / k
        }
        return out
    }

    private fun rgbToLab(p: Int): DoubleArray {
        fun lin(v: Int): Double { val c = v / 255.0; return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4) }
        val r = lin(p shr 16 and 0xFF); val g = lin(p shr 8 and 0xFF); val b = lin(p and 0xFF)
        val x = (r * 0.4124 + g * 0.3576 + b * 0.1805) / 0.95047
        val y = r * 0.2126 + g * 0.7152 + b * 0.0722
        val z = (r * 0.0193 + g * 0.1192 + b * 0.9505) / 1.08883
        fun f(t: Double) = if (t > 0.008856) t.pow(1.0 / 3.0) else 7.787 * t + 16.0 / 116.0
        val fx = f(x); val fy = f(y); val fz = f(z)
        return doubleArrayOf(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
    }
}
