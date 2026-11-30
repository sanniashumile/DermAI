package com.skinai.app.ml

import android.content.Context
import com.skinai.app.data.model.ScanCategory
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * "See a doctor" rule: when the probabilities of the cancer and pre-cancer classes add up to at
 * least [threshold], the result is raised to "see a doctor soon", even if a harmless class is the
 * single most likely answer.
 *
 * Why: the mole model often ranks a melanoma second (behind nevus). On the ISIC 2019 test set
 * (dermai_mole_v3), the top answer alone found 52% of melanomas; this rule at 0.23 found 82%
 * of melanomas and 89% of all cancers and pre-cancers, while sending 25% of benign spots to a doctor.
 *
 * Read from the model's "<model>_calibration.json":
 *   { "temperature": ..., "malignant_labels": [...], "malignant_threshold": 0.23 }
 * If those keys are missing (older export), there is no rule and nothing changes.
 */
class RiskRule(val labels: List<String>, val threshold: Float) {

    /** Sum of the probabilities of the rule's classes. */
    fun score(scores: Map<String, Float>): Float = labels.sumOf { (scores[it] ?: 0f).toDouble() }.toFloat()

    fun isRaised(scores: Map<String, Float>): Boolean = score(scores) >= threshold

    companion object {
        private val cache = ConcurrentHashMap<ScanCategory, Any>()   // RiskRule or NONE
        private val NONE = Any()

        fun forCategory(context: Context, category: ScanCategory): RiskRule? {
            val cached = cache.getOrPut(category) { load(context, category) ?: NONE }
            return cached as? RiskRule
        }

        private fun load(context: Context, category: ScanCategory): RiskRule? = try {
            val name = category.modelAsset.removeSuffix(".tflite") + "_calibration.json"
            val json = JSONObject(context.assets.open(name).bufferedReader().use { it.readText() })
            val arr = json.optJSONArray("malignant_labels")
            val threshold = json.optDouble("malignant_threshold", Double.NaN)
            if (arr == null || threshold.isNaN() || threshold <= 0.0 || threshold >= 1.0) null
            else {
                val labels = (0 until arr.length()).map { arr.getString(it) }.filter { it in category.labels }
                if (labels.isEmpty()) null else RiskRule(labels, threshold.toFloat())
            }
        } catch (e: Exception) {
            null // no calibration file yet, or an older one without the rule
        }
    }
}
