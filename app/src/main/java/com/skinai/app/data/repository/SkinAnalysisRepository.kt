package com.skinai.app.data.repository

import com.skinai.app.data.model.ConditionInfo


import com.skinai.app.ml.RiskRule
import com.skinai.app.data.model.UrgencyLevel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.skinai.app.data.model.AnalysisSource
import com.skinai.app.data.model.ScanCategory
import com.skinai.app.data.model.ScanResult
import com.skinai.app.data.offline.OfflineContentRepository
import com.skinai.app.ml.GradCam
import com.skinai.app.ml.PhotoIssue
import com.skinai.app.ml.PhotoQuality
import com.skinai.app.ml.SkinToneAnalyzer
import com.skinai.app.ml.TFLiteClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class AnalysisOutcome {
    /** A result ready to save; [result] has no id or stored photo yet. */
    data class Success(val result: ScanResult) : AnalysisOutcome()
    /** The photo itself is the problem (too dark, washed out, blurry): ask for a retake. */
    data class PoorPhoto(val issues: List<PhotoIssue>) : AnalysisOutcome()
    data class Error(val message: String) : AnalysisOutcome()
}

/**
 * Runs a scan: checks the photo, then uses the on-device model. Photos never leave the phone.
 */
class SkinAnalysisRepository(private val context: Context) {
    // Guarded by `this` so two scans started at once can't load the same model twice.
    private val classifierCache = mutableMapOf<ScanCategory, TFLiteClassifier>()
    private val gradCamCache = mutableMapOf<ScanCategory, GradCam?>()

    @Synchronized
    private fun getClassifier(category: ScanCategory): TFLiteClassifier {
        return classifierCache.getOrPut(category) {
            TFLiteClassifier(
                context = context,
                modelAssetName = category.modelAsset,
                defaultInputSize = category.inputSize,
                defaultOutputIsSoftmax = category.outputIsSoftmax,
                defaultPreprocessing = category.preprocessing
            )
        }
    }

    @Synchronized
    private fun getGradCam(category: ScanCategory): GradCam? =
        gradCamCache.getOrPut(category) { GradCam.load(context, category.modelAsset) }

    suspend fun analyze(bitmap: Bitmap, category: ScanCategory): AnalysisOutcome = withContext(Dispatchers.Default) {
        val quality = PhotoQuality.check(bitmap)
        if (!quality.isGood) return@withContext AnalysisOutcome.PoorPhoto(quality.issues)

        runOffline(bitmap, category)
    }

    private fun runOffline(bitmap: Bitmap, category: ScanCategory): AnalysisOutcome {
        return try {
            val scores = getClassifier(category).classify(bitmap).probabilities

            val maxIndex = scores.indices.maxByOrNull { scores[it] } ?: 0
            val predictedLabel = category.labels.getOrElse(maxIndex) { category.labels.first() }
            val confidence = scores.getOrElse(maxIndex) { 0f }
            val allScores = category.labels.zip(scores.toList()).toMap()

            // "See a doctor" rule: cancer + pre-cancer classes together above the threshold
            // raise the advice, even when a harmless class is the top answer (see RiskRule).
            var info = OfflineContentRepository.get(category, predictedLabel)
            val raised = RiskRule.forCategory(context, category)?.isRaised(allScores) == true
            if (raised && info.urgency.ordinal < UrgencyLevel.SEE_SOON.ordinal) {
                info = info.copy(urgency = UrgencyLevel.SEE_SOON)
            }

            // Better no answer than a wrong one: below the model's minimum, or for a class the model
            // often gets wrong (ScanCategory.strictLabels) below its own limit, the name is hidden
            // everywhere (result, history, report) and shown as "unclear". The doctor advice stays.
            val unclear = confidence < category.minConfidence ||
                confidence < (category.strictLabels[predictedLabel] ?: 0f)
            if (unclear) {
                info = unclearInfo(category, if (raised) UrgencyLevel.SEE_SOON else UrgencyLevel.MONITOR)
            }

            AnalysisOutcome.Success(
                ScanResult(
                    category = category,
                    imagePath = "",
                    predictedLabel = predictedLabel,
                    confidence = confidence,
                    allScores = allScores,
                    conditionInfo = info,
                    source = AnalysisSource.OFFLINE_MODEL,
                    skinTone = SkinToneAnalyzer.analyze(bitmap),
                    // A raised result is never hidden as "unclear": the doctor advice must show
                    isInconclusive = unclear
                )
            )
        } catch (e: Exception) {
            AnalysisOutcome.Error("Analysis failed: ${e.message}")
        }
    }

    /** True when this category's model was exported with a feature map and its head file is bundled. */
    fun heatmapAvailable(category: ScanCategory): Boolean =
        runCatching { getClassifier(category).hasFeatureMap && getGradCam(category) != null }.getOrDefault(false)

    /**
     * Grad-CAM overlay for a saved on-device result: re-runs the model on the stored photo
     * and paints where it looked for the predicted class. Null if unavailable.
     */
    suspend fun heatmap(scan: ScanResult): Bitmap? = withContext(Dispatchers.Default) {
        try {
            val gradCam = getGradCam(scan.category) ?: return@withContext null
            val photo = loadBitmap(Uri.parse(scan.imagePath)) ?: return@withContext null
            val output = getClassifier(scan.category).classify(photo)
            val features = output.features ?: return@withContext null
            val classIndex = scan.category.labels.indexOf(scan.predictedLabel).takeIf { it >= 0 }
                ?: return@withContext null
            val heat = gradCam.heat(features, classIndex) ?: return@withContext null
            GradCam.overlay(photo, heat, features.height, features.width)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Loads a gallery photo upright as a software bitmap (needed for getPixels), cut to its centre
     * square like a camera photo. The models were trained and tested on centre squares; squeezing a
     * whole oblong photo into a square instead lowered General accuracy from 67.3% to 65.6% on its test set.
     */
    fun loadBitmap(uri: Uri): Bitmap? = try {
        val full = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
        centreSquare(full)
    } catch (e: Exception) {
        null
    }

    /** Centre square of the photo, at most 1024 px a side (the same as the camera path). */
    private fun centreSquare(bitmap: Bitmap): Bitmap {
        val side = minOf(bitmap.width, bitmap.height)
        val square = if (bitmap.width == bitmap.height) bitmap
        else Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
        return if (side > 1024) Bitmap.createScaledBitmap(square, 1024, 1024, true) else square
    }

    @Synchronized
    fun release() {
        classifierCache.values.forEach { it.close() }
        classifierCache.clear()
    }

    /** What an unclear result shows instead of a condition name (in the app's current language). */
    private fun unclearInfo(category: ScanCategory, urgency: UrgencyLevel) =
        com.skinai.app.data.offline.unclearInfo(context, category, urgency)
}

/** Stored as the condition label when a result is shown as unclear. */
const val UNCLEAR_LABEL = "unclear"
