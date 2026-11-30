package com.skinai.app.data.offline

import android.content.Context
import com.skinai.app.R
import com.skinai.app.data.model.ConditionInfo
import com.skinai.app.data.model.ScanCategory
import com.skinai.app.data.model.ScanResult
import com.skinai.app.data.model.UrgencyLevel
import com.skinai.app.data.repository.UNCLEAR_LABEL
import com.skinai.app.util.AppLanguage
import com.skinai.app.util.LanguageManager
import android.content.res.Configuration
import java.util.Locale

/** The generic text shown when a result is unclear: no condition name, only what to do next. */
fun unclearInfo(context: Context, category: ScanCategory, urgency: UrgencyLevel) = ConditionInfo(
    label = UNCLEAR_LABEL,
    displayName = context.getString(R.string.result_unclear_name),
    category = category,
    overview = context.getString(R.string.result_unclear_overview),
    symptoms = emptyList(),
    warningSigns = emptyList(),
    precautions = emptyList(),
    careTips = listOf(
        context.getString(R.string.unclear_tip_light),
        context.getString(R.string.unclear_tip_distance),
        context.getString(R.string.unclear_tip_one_spot)
    ),
    lifestyleAdvice = emptyList(),
    whenToSeeDoctor = context.getString(R.string.unclear_doctor_note),
    urgency = urgency
)

/**
 * The condition text to show for a saved scan, in the language picked in Settings now
 * (not the language it was scanned in). Urgency and answers stay as saved.
 */
fun ScanResult.displayInfo(
    context: Context,
    language: AppLanguage = LanguageManager.getCurrentLanguage()
): ConditionInfo {
    if (conditionInfo.label == UNCLEAR_LABEL) {
        return unclearInfo(context, category, conditionInfo.urgency)
            .copy(answers = conditionInfo.answers, baseUrgency = conditionInfo.baseUrgency)
    }
    return OfflineContentRepository.localize(conditionInfo, language)
}

/** A context whose strings are always English, for the doctor-facing PDF report. */
fun englishContext(context: Context): Context =
    context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) })
