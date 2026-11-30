package com.skinai.app.ml

import android.graphics.Bitmap

/** What is wrong with a photo, if anything. */
enum class PhotoIssue { TOO_DARK, TOO_BRIGHT, GLARE, BLURRY }

/**
 * Simple, fast photo checks used both on the live camera preview and on a chosen photo.
 * Thresholds are starting values; tune them on real phone photos.
 */
object PhotoQuality {

    /** Mean brightness (0..255) below this is too dark for the models. */
    const val MIN_BRIGHTNESS = 45f
    /** Mean brightness above this is washed out (flash glare, direct sun). */
    const val MAX_BRIGHTNESS = 235f
    /** Variance of the Laplacian on a 256 px grey image below this is too blurry. */
    const val MIN_SHARPNESS = 25f
    /** Share of pixels in the middle of the photo that are almost pure white (shine from flash or oily skin). */
    const val MAX_GLARE = 0.08f
    /** A pixel this bright (0..255) is counted as glare. */
    private const val GLARE_LEVEL = 250f

    data class Report(val brightness: Float, val sharpness: Float, val glare: Float = 0f) {
        val issues: List<PhotoIssue>
            get() = buildList {
                if (brightness < MIN_BRIGHTNESS) add(PhotoIssue.TOO_DARK)
                if (brightness > MAX_BRIGHTNESS) add(PhotoIssue.TOO_BRIGHT)
                else if (glare > MAX_GLARE) add(PhotoIssue.GLARE)
                if (sharpness < MIN_SHARPNESS) add(PhotoIssue.BLURRY)
            }
        val isGood get() = issues.isEmpty()
        val lightOk get() = brightness in MIN_BRIGHTNESS..MAX_BRIGHTNESS && glare <= MAX_GLARE
        val hasGlare get() = brightness <= MAX_BRIGHTNESS && glare > MAX_GLARE
        val focusOk get() = sharpness >= MIN_SHARPNESS
    }

    fun check(bitmap: Bitmap): Report {
        val side = 256
        val small = Bitmap.createScaledBitmap(bitmap, side, side, true)
        val px = IntArray(side * side)
        small.getPixels(px, 0, side, 0, 0, side, side)
        if (small !== bitmap) small.recycle()
        val grey = FloatArray(px.size) { i ->
            val p = px[i]
            0.299f * (p shr 16 and 0xFF) + 0.587f * (p shr 8 and 0xFF) + 0.114f * (p and 0xFF)
        }
        return Report(grey.average().toFloat(), laplacianVariance(grey, side, side), glareShare(grey, side, side))
    }

    /** Same checks on a camera frame's luminance (Y) plane, already downsampled to [w] x [h]. */
    fun checkLuma(luma: FloatArray, w: Int, h: Int): Report =
        Report(luma.average().toFloat(), laplacianVariance(luma, w, h), glareShare(luma, w, h))

    /** Share of near-white pixels in the middle half of the image, where the spot is. */
    private fun glareShare(g: FloatArray, w: Int, h: Int): Float {
        var bright = 0
        var n = 0
        for (y in h / 4 until h * 3 / 4) for (x in w / 4 until w * 3 / 4) {
            if (g[y * w + x] >= GLARE_LEVEL) bright++
            n++
        }
        return if (n == 0) 0f else bright.toFloat() / n
    }

    private fun laplacianVariance(g: FloatArray, w: Int, h: Int): Float {
        var sum = 0.0
        var sumSq = 0.0
        var n = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val lap = (g[i - w] + g[i + w] + g[i - 1] + g[i + 1] - 4 * g[i]).toDouble()
            sum += lap
            sumSq += lap * lap
            n++
        }
        if (n == 0) return 0f
        val mean = sum / n
        return (sumSq / n - mean * mean).toFloat()
    }
}
