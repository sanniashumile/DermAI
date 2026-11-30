package com.skinai.app.ml

import android.content.Context
import android.graphics.Bitmap
import com.skinai.app.data.model.Preprocessing
import org.json.JSONObject
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.exp
import kotlin.math.ln

/** What one inference returns. [features] is present only for models exported with a feature-map output. */
class ClassifierOutput(
    val probabilities: FloatArray,
    val features: FeatureMap?
)

/** The last convolutional feature map, height x width x channels, row-major (NHWC without the batch). */
class FeatureMap(val height: Int, val width: Int, val channels: Int, val values: FloatArray) {
    fun at(y: Int, x: Int, c: Int) = values[(y * width + x) * channels + c]

    /** Global average pooling: the vector the classifier head sees. */
    fun pooled(): FloatArray {
        val out = FloatArray(channels)
        val n = height * width
        for (i in 0 until n) for (c in 0 until channels) out[c] += values[i * channels + c]
        for (c in 0 until channels) out[c] /= n
        return out
    }
}

/**
 * Runs on-device inference for a single skin-scan category model.
 *
 * Handles preprocessing (resize + the normalization the model was trained with), softmax,
 * optional temperature calibration (asset "<model>_calibration.json"), and, for models
 * re-exported with two outputs, returns the feature map used for the Grad-CAM heatmap.
 */
class TFLiteClassifier(
    context: Context,
    modelAssetName: String,
    defaultInputSize: Int,
    defaultOutputIsSoftmax: Boolean,
    defaultPreprocessing: Preprocessing
) {
    // The mapped buffer stays valid after the file descriptor is closed.
    private val interpreter: Interpreter = context.assets.openFd(modelAssetName).use { afd ->
        FileInputStream(afd.fileDescriptor).use { stream ->
            val modelBuffer: ByteBuffer = stream.channel.map(
                FileChannel.MapMode.READ_ONLY, afd.startOffset, afd.declaredLength
            )
            Interpreter(modelBuffer, Interpreter.Options().apply { setNumThreads(4) })
        }
    }

    /**
     * "<model>_calibration.json", written by the export notebooks. Besides the temperature it can
     * describe the model, so a re-trained model with a different design needs no code change:
     *   "preprocessing": "imagenet" | "raw_0_255", "output": "logits" | "softmax", "input_size": 224
     * Missing keys keep the defaults from ScanCategory.
     */
    private val calibration: JSONObject? = readCalibration(context, modelAssetName)

    /** Softmax temperature from calibration on the validation set; 1 = uncalibrated. */
    private val temperature: Float =
        calibration?.optDouble("temperature", 1.0)?.toFloat()?.takeIf { it > 0f } ?: 1f

    private val inputSize: Int = calibration?.optInt("input_size", 0)?.takeIf { it > 0 } ?: defaultInputSize

    private val outputIsSoftmax: Boolean = when (calibration?.optString("output", "")?.lowercase()) {
        "logits" -> false
        "softmax" -> true
        else -> defaultOutputIsSoftmax
    }

    private val preprocessing: Preprocessing = when (calibration?.optString("preprocessing", "")?.lowercase()) {
        "imagenet" -> Preprocessing.IMAGENET
        "raw_0_255" -> Preprocessing.RAW_0_255
        else -> defaultPreprocessing
    }

    // Output tensors are found by shape: rank 2 = class scores, rank 4 = feature map.
    private val scoresIndex: Int
    private val featuresIndex: Int?

    init {
        var scores = 0
        var features: Int? = null
        for (i in 0 until interpreter.outputTensorCount) {
            val rank = interpreter.getOutputTensor(i).shape().size
            if (rank == 4) features = i else if (rank == 2) scores = i
        }
        scoresIndex = scores
        featuresIndex = features
    }

    val hasFeatureMap: Boolean get() = featuresIndex != null

    // Reused across calls; guarded by the class lock since Interpreter is not thread-safe.
    private val inputBuffer: ByteBuffer =
        ByteBuffer.allocateDirect(4 * inputSize * inputSize * 3).order(ByteOrder.nativeOrder())
    private val pixels = IntArray(inputSize * inputSize)

    @Synchronized
    fun classify(bitmap: Bitmap): ClassifierOutput {
        val resized = Bitmap.createScaledBitmap(bitmap, inputSize, inputSize, true)
        fillInputBuffer(resized)
        if (resized !== bitmap) resized.recycle()

        val outputs = HashMap<Int, Any>()
        val buffers = HashMap<Int, ByteBuffer>()
        for (i in 0 until interpreter.outputTensorCount) {
            val buffer = ByteBuffer.allocateDirect(interpreter.getOutputTensor(i).numBytes()).order(ByteOrder.nativeOrder())
            buffers[i] = buffer
            outputs[i] = buffer
        }
        interpreter.runForMultipleInputsOutputs(arrayOf<Any>(inputBuffer), outputs)

        val raw = buffers.getValue(scoresIndex).floats()
        val probabilities = calibrate(raw)

        val features = featuresIndex?.let { idx ->
            toFeatureMap(interpreter.getOutputTensor(idx).shape(), buffers.getValue(idx).floats())
        }
        return ClassifierOutput(probabilities, features)
    }

    /**
     * The feature map as H x W x C. onnx2tf can keep PyTorch's channels-first layout
     * ([1, C, H, W], e.g. [1, 1792, 12, 12]) instead of [1, H, W, C]; that is detected
     * (square map, channels much larger than the side) and transposed.
     */
    private fun toFeatureMap(shape: IntArray, v: FloatArray): FeatureMap {
        val channelsFirst = shape[2] == shape[3] && shape[1] > shape[3] * 4
        if (!channelsFirst) return FeatureMap(shape[1], shape[2], shape[3], v)
        val c = shape[1]; val h = shape[2]; val w = shape[3]
        val out = FloatArray(v.size)
        for (ch in 0 until c) for (y in 0 until h) for (x in 0 until w) {
            out[(y * w + x) * c + ch] = v[(ch * h + y) * w + x]
        }
        return FeatureMap(h, w, c, out)
    }

    private fun calibrate(raw: FloatArray): FloatArray {
        // Work in logit space: logits, or log-probabilities when the model already applies softmax.
        val logits = if (outputIsSoftmax) FloatArray(raw.size) { ln(raw[it].coerceAtLeast(1e-7f)) } else raw
        return softmax(FloatArray(logits.size) { logits[it] / temperature })
    }

    private fun fillInputBuffer(bitmap: Bitmap) {
        inputBuffer.rewind()
        bitmap.getPixels(pixels, 0, inputSize, 0, 0, inputSize, inputSize)

        for (pixel in pixels) {
            val r = (pixel shr 16 and 0xFF).toFloat()
            val g = (pixel shr 8 and 0xFF).toFloat()
            val b = (pixel and 0xFF).toFloat()
            when (preprocessing) {
                Preprocessing.IMAGENET -> {
                    inputBuffer.putFloat((r / 255f - MEAN_R) / STD_R)
                    inputBuffer.putFloat((g / 255f - MEAN_G) / STD_G)
                    inputBuffer.putFloat((b / 255f - MEAN_B) / STD_B)
                }
                Preprocessing.RAW_0_255 -> {
                    inputBuffer.putFloat(r)
                    inputBuffer.putFloat(g)
                    inputBuffer.putFloat(b)
                }
            }
        }
        inputBuffer.rewind()
    }

    private fun softmax(logits: FloatArray): FloatArray {
        val max = logits.maxOrNull() ?: 0f
        val exps = logits.map { exp((it - max).toDouble()).toFloat() }
        val sum = exps.sum()
        return exps.map { it / sum }.toFloatArray()
    }

    fun close() {
        interpreter.close()
    }

    private companion object {
        // ImageNet statistics used by both PyTorch training notebooks
        const val MEAN_R = 0.485f; const val MEAN_G = 0.456f; const val MEAN_B = 0.406f
        const val STD_R = 0.229f; const val STD_G = 0.224f; const val STD_B = 0.225f

        fun ByteBuffer.floats(): FloatArray {
            rewind()
            val out = FloatArray(capacity() / 4)
            asFloatBuffer().get(out)
            return out
        }

        fun readCalibration(context: Context, modelAssetName: String): JSONObject? = try {
            val name = modelAssetName.removeSuffix(".tflite") + "_calibration.json"
            JSONObject(context.assets.open(name).bufferedReader().use { it.readText() })
        } catch (e: Exception) {
            null // no calibration file yet: use the model's own scores and ScanCategory settings
        }
    }
}
