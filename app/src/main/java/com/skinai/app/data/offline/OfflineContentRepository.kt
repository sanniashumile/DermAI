package com.skinai.app.data.offline

import com.skinai.app.data.model.ConditionInfo
import com.skinai.app.data.model.ScanCategory
import com.skinai.app.util.AppLanguage
import com.skinai.app.util.LanguageManager

/**
 * Single access point for all bundled offline recommendation content.
 * Used for offline-mode analysis results AND for the always-offline Glossary screen.
 */
object OfflineContentRepository {

    private val byCategory: Map<ScanCategory, Map<String, ConditionInfo>> = mapOf(
        ScanCategory.MOLE_CHECK to MoleCheckContent.items,
        ScanCategory.GENERAL_CHECK to GeneralCheckContent.items,
        ScanCategory.COSMETIC_CHECK to CosmeticCheckContent.items
    )

    /** The bundled text in the language picked in Settings (Urdu only if the user chose Urdu). */
    fun get(category: ScanCategory, label: String): ConditionInfo {
        val base = byCategory[category]?.get(label) ?: return fallback(category, label)
        return inLanguage(base, LanguageManager.getCurrentLanguage())
    }

    /** Always the English text, e.g. for the PDF report a doctor reads. */
    fun english(category: ScanCategory, label: String): ConditionInfo? = byCategory[category]?.get(label)

    /**
     * Re-reads a stored offline result's text in [language], keeping the result's own urgency,
     * answers and base urgency. A result saved in one language then shows in the current one.
     */
    fun localize(info: ConditionInfo, language: AppLanguage = LanguageManager.getCurrentLanguage()): ConditionInfo {
        val base = byCategory[info.category]?.get(info.label) ?: return info
        return inLanguage(base, language).copy(urgency = info.urgency, answers = info.answers, baseUrgency = info.baseUrgency)
    }

    private fun inLanguage(base: ConditionInfo, language: AppLanguage): ConditionInfo {
        if (language != AppLanguage.URDU) return base
        val ur = UrduContent.of(base.category, base.label) ?: return base
        return base.copy(
            displayName = ur.displayName,
            overview = ur.overview,
            symptoms = ur.symptoms,
            warningSigns = ur.warningSigns,
            precautions = ur.precautions,
            careTips = ur.careTips,
            lifestyleAdvice = ur.lifestyleAdvice,
            whenToSeeDoctor = ur.whenToSeeDoctor
        )
    }

    /** All entries for a category, in the model's original label order, used by the Glossary screen. */
    fun allForCategory(category: ScanCategory): List<ConditionInfo> {
        val map = byCategory[category] ?: return emptyList()
        val language = LanguageManager.getCurrentLanguage()
        return category.labels.mapNotNull { map[it] }.map { inLanguage(it, language) }
    }

    /** Every entry across all 3 categories, for the full glossary list/search. */
    fun allEntries(): List<ConditionInfo> {
        return ScanCategory.entries.flatMap { allForCategory(it) }
    }

    private fun fallback(category: ScanCategory, label: String) = ConditionInfo(
        label = label,
        displayName = label,
        category = category,
        overview = "No detailed offline information is available for this result yet.",
        symptoms = emptyList(),
        warningSigns = emptyList(),
        precautions = listOf("When in doubt, have any unusual or changing skin finding checked by a professional."),
        careTips = emptyList(),
        lifestyleAdvice = emptyList(),
        whenToSeeDoctor = "Please consult a dermatologist for a proper evaluation of this finding.",
        urgency = com.skinai.app.data.model.UrgencyLevel.MONITOR
    )
}
