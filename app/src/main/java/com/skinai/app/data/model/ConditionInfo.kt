package com.skinai.app.data.model

import kotlinx.serialization.Serializable

enum class UrgencyLevel(val label: String, val colorHex: Long) {
    LOW("Low Concern", 0xFF4CAF50),
    MONITOR("Monitor", 0xFFFFC107),
    SEE_SOON("See a Doctor Soon", 0xFFFF9800),
    URGENT("Urgent: See a Doctor", 0xFFF44336)
}

/**
 * Structured recommendation content shown on the Results screen and in Learn.
 * Serializable so results from online analysis can be stored in scan history as they were shown.
 */
@Serializable
data class ConditionInfo(
    val label: String,             // raw model label
    val displayName: String,       // human-friendly name
    val category: ScanCategory,
    val overview: String,
    val symptoms: List<String>,
    val warningSigns: List<String>,
    val precautions: List<String>,
    val careTips: List<String>,
    val lifestyleAdvice: List<String>,
    val whenToSeeDoctor: String,
    val urgency: UrgencyLevel,
    /** Answers to the quick questions after a scan (RecommendationRules.Question name -> answer). */
    val answers: Map<String, String> = emptyMap(),
    /** Urgency before the answers raised it, so changing an answer can lower it back. */
    val baseUrgency: UrgencyLevel? = null
)

/**
 * A completed scan result, combining the model prediction with its recommendation content.
 */
data class ScanResult(
    val id: Long = 0,
    val category: ScanCategory,
    /** content:// URI of the photo saved inside the app (survives restarts). */
    val imagePath: String,
    val predictedLabel: String,
    val confidence: Float,
    val allScores: Map<String, Float>,
    val conditionInfo: ConditionInfo,
    val source: AnalysisSource,
    val skinTone: FitzpatrickType,
    /** True when the model wasn't confident enough to trust the top prediction. */
    val isInconclusive: Boolean = false,
    /** The tracked spot this scan belongs to, if any. */
    val spotId: Long? = null,
    val timestamp: Long = System.currentTimeMillis()
)

/** Where a result came from. Only the on-device model now (the online option was removed). */
enum class AnalysisSource { OFFLINE_MODEL }
