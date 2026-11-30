package com.skinai.app.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import org.json.JSONObject
import kotlin.math.max

/**
 * Grad-CAM for the on-device models, computed without any gradients from TFLite.
 *
 * All three models end in: conv features -> global average pooling -> a small head
 * (an optional per-channel affine for BatchNorm, then dense layers with ReLU between them).
 * Because the head is tiny, the gradient of a class score with respect to the pooled
 * features is worked out here by hand. Grad-CAM's channel weights are exactly that gradient
 * (times a constant 1/(H*W) that the normalisation removes).
 *
 * The head comes from the asset "<model>_head.json", written by the export cell in the
 * Kaggle notebooks. Without it, or without a feature-map output, there is no heatmap.
 */
class GradCam private constructor(private val layers: List<Layer>) {

    private sealed class Layer {
        class Affine(val scale: FloatArray, val shift: FloatArray) : Layer()
        /** weight is out x in, row-major. */
        class Dense(val inSize: Int, val outSize: Int, val weight: FloatArray, val bias: FloatArray, val relu: Boolean) : Layer()
    }

    /** Heat values in 0..1, one per feature-map cell (height x width, row-major). */
    fun heat(features: FeatureMap, classIndex: Int): FloatArray? {
        val pooled = features.pooled()
        val weights = channelWeights(pooled, classIndex) ?: return null
        if (weights.size != features.channels) return null

        val cells = features.height * features.width
        val cam = FloatArray(cells)
        var maxValue = 0f
        for (i in 0 until cells) {
            var sum = 0f
            val base = i * features.channels
            for (c in 0 until features.channels) sum += weights[c] * features.values[base + c]
            val v = max(sum, 0f) // ReLU: keep only evidence for the class
            cam[i] = v
            if (v > maxValue) maxValue = v
        }
        if (maxValue <= 0f) return null
        for (i in 0 until cells) cam[i] /= maxValue
        return cam
    }

    /** d(score of classIndex) / d(pooled features), by a forward pass and a manual backward pass. */
    private fun channelWeights(pooled: FloatArray, classIndex: Int): FloatArray? {
        // Forward, remembering which ReLUs were active
        val masks = ArrayList<BooleanArray?>()
        var x = pooled
        for (layer in layers) {
            when (layer) {
                is Layer.Affine -> {
                    if (layer.scale.size != x.size) return null
                    x = FloatArray(x.size) { x[it] * layer.scale[it] + layer.shift[it] }
                    masks.add(null)
                }
                is Layer.Dense -> {
                    if (layer.inSize != x.size) return null
                    val out = FloatArray(layer.outSize)
                    for (o in 0 until layer.outSize) {
                        var s = layer.bias[o]
                        val row = o * layer.inSize
                        for (i in 0 until layer.inSize) s += layer.weight[row + i] * x[i]
                        out[o] = s
                    }
                    if (layer.relu) {
                        val mask = BooleanArray(out.size) { out[it] > 0f }
                        for (o in out.indices) if (!mask[o]) out[o] = 0f
                        masks.add(mask)
                    } else {
                        masks.add(null)
                    }
                    x = out
                }
            }
        }
        if (classIndex !in x.indices) return null

        // Backward from the chosen class score
        var g = FloatArray(x.size).also { it[classIndex] = 1f }
        for (li in layers.indices.reversed()) {
            when (val layer = layers[li]) {
                is Layer.Affine -> g = FloatArray(g.size) { g[it] * layer.scale[it] }
                is Layer.Dense -> {
                    val mask = masks[li]
                    if (mask != null) for (o in g.indices) if (!mask[o]) g[o] = 0f
                    val gin = FloatArray(layer.inSize)
                    for (o in 0 until layer.outSize) {
                        val go = g[o]
                        if (go == 0f) continue
                        val row = o * layer.inSize
                        for (i in 0 until layer.inSize) gin[i] += layer.weight[row + i] * go
                    }
                    g = gin
                }
            }
        }
        return g
    }

    companion object {
        /** Loads "<model>_head.json" from assets, or returns null if it isn't there yet. */
        fun load(context: Context, modelAssetName: String): GradCam? = try {
            val name = modelAssetName.removeSuffix(".tflite") + "_head.json"
            val root = JSONObject(context.assets.open(name).bufferedReader().use { it.readText() })
            val arr = root.getJSONArray("layers")
            val layers = (0 until arr.length()).map { i ->
                val l = arr.getJSONObject(i)
                when (l.getString("type")) {
                    "affine" -> Layer.Affine(l.getJSONArray("scale").toFloats(), l.getJSONArray("shift").toFloats())
                    "dense" -> Layer.Dense(
                        inSize = l.getInt("in"),
                        outSize = l.getInt("out"),
                        weight = l.getJSONArray("weight").toFloats(),
                        bias = l.getJSONArray("bias").toFloats(),
                        relu = l.optBoolean("relu", false)
                    )
                    else -> error("Unknown head layer type")
                }
            }
            GradCam(layers)
        } catch (e: Exception) {
            null
        }

        private fun org.json.JSONArray.toFloats() = FloatArray(length()) { getDouble(it).toFloat() }

        /**
         * Paints the heat over the photo: transparent where cold, yellow to red where warm.
         * The small feature-map grid is smoothed up to the photo size.
         */
        fun overlay(photo: Bitmap, heat: FloatArray, gridHeight: Int, gridWidth: Int): Bitmap {
            val grid = Bitmap.createBitmap(gridWidth, gridHeight, Bitmap.Config.ARGB_8888)
            for (y in 0 until gridHeight) for (x in 0 until gridWidth) {
                grid.setPixel(x, y, heatColor(heat[y * gridWidth + x]))
            }
            val size = 512
            val smooth = Bitmap.createScaledBitmap(grid, size, size, true)
            grid.recycle()

            val base = Bitmap.createScaledBitmap(photo, size, size, true)
            val result = base.copy(Bitmap.Config.ARGB_8888, true)
            if (base !== photo) base.recycle()
            val canvas = android.graphics.Canvas(result)
            canvas.drawARGB(46, 18, 40, 45) // dim the photo slightly so the colours read
            canvas.drawBitmap(smooth, 0f, 0f, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
            smooth.recycle()
            return result
        }

        private fun heatColor(v: Float): Int {
            val t = v.coerceIn(0f, 1f)
            if (t < 0.2f) return Color.TRANSPARENT
            // yellow (245,215,110) -> orange (242,165,65) -> red (228,87,46)
            val (r, g, b) = if (t < 0.6f) {
                val k = (t - 0.2f) / 0.4f
                Triple(245 + (242 - 245) * k, 215 + (165 - 215) * k, 110 + (65 - 110) * k)
            } else {
                val k = (t - 0.6f) / 0.4f
                Triple(242 + (228 - 242) * k, 165 + (87 - 165) * k, 65 + (46 - 65) * k)
            }
            val alpha = (90 + 120 * t).toInt().coerceAtMost(210)
            return Color.argb(alpha, r.toInt(), g.toInt(), b.toInt())
        }
    }
}
