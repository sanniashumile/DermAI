package com.skinai.app.data.recommendation

import com.skinai.app.R
import com.skinai.app.data.model.ScanCategory
import com.skinai.app.data.model.UrgencyLevel

/**
 * Context-aware "what to do next" rules. The model's result gives a starting urgency; the user's
 * answers to a few quick questions and their age can only RAISE it, never lower it, and every raise
 * comes with a plain-language reason. Everything here is fixed, reviewed text: no AI writes advice.
 *
 * Why these rules (standard dermatology warning signs, e.g. NHS / American Academy of Dermatology):
 * - A spot that bleeds, or has changed in size, shape or colour, should be seen by a doctor.
 * - A new mole after about age 40 is less common and worth a doctor's check.
 * - Spots on the palm, the sole of the foot or under a nail are where melanoma is most often missed,
 *   especially on darker skin.
 * - A rash that hasn't settled after about a month should be seen, so it can be confirmed and treated.
 * - Itching or pain alone is not a warning sign, but the spot should be watched.
 */
object RecommendationRules {

    /** The questions, in display order. */
    enum class Question { BLEEDS, CHANGED, HAND_FOOT_NAIL, ITCH_PAIN, DURATION }

    /** Answers to the duration question. */
    const val DURATION_WEEKS = "weeks"     // less than a month
    const val DURATION_MONTHS = "months"   // 1 to 12 months
    const val DURATION_YEARS = "years"     // more than a year
    const val YES = "yes"
    const val NO = "no"

    /** Which questions to ask for a scan type. Cosmetic checks get none. */
    fun questionsFor(category: ScanCategory): List<Question> = when (category) {
        ScanCategory.MOLE_CHECK -> listOf(Question.BLEEDS, Question.CHANGED, Question.HAND_FOOT_NAIL, Question.ITCH_PAIN, Question.DURATION)
        ScanCategory.GENERAL_CHECK -> listOf(Question.BLEEDS, Question.CHANGED, Question.ITCH_PAIN, Question.DURATION)
        ScanCategory.COSMETIC_CHECK -> emptyList()
    }

    /** One reason the advice was raised: the string resource to show and the urgency it requires. */
    data class Reason(val textRes: Int, val urgency: UrgencyLevel)

    /** All reasons that apply to these answers (keys are Question names). */
    fun reasons(category: ScanCategory, answers: Map<String, String>, age: Int?): List<Reason> {
        if (category == ScanCategory.COSMETIC_CHECK) return emptyList()
        fun yes(q: Question) = answers[q.name] == YES
        val duration = answers[Question.DURATION.name]
        val out = mutableListOf<Reason>()
        if (yes(Question.BLEEDS)) out += Reason(R.string.reco_reason_bleeds, UrgencyLevel.SEE_SOON)
        if (yes(Question.CHANGED)) out += Reason(R.string.reco_reason_changed, UrgencyLevel.SEE_SOON)
        if (category == ScanCategory.MOLE_CHECK) {
            if (yes(Question.HAND_FOOT_NAIL)) out += Reason(R.string.reco_reason_hand_foot_nail, UrgencyLevel.SEE_SOON)
            val isNew = duration == DURATION_WEEKS || duration == DURATION_MONTHS
            if (isNew && age != null && age >= 40) out += Reason(R.string.reco_reason_new_after_40, UrgencyLevel.SEE_SOON)
        }
        if (category == ScanCategory.GENERAL_CHECK && (duration == DURATION_MONTHS || duration == DURATION_YEARS)) {
            out += Reason(R.string.reco_reason_long_lasting, UrgencyLevel.SEE_SOON)
        }
        if (yes(Question.ITCH_PAIN)) out += Reason(R.string.reco_reason_itch_pain, UrgencyLevel.MONITOR)
        return out
    }

    /** The urgency to show: the model's (base) urgency, raised by the reasons, never lowered. */
    fun urgency(base: UrgencyLevel, reasons: List<Reason>): UrgencyLevel =
        (reasons.map { it.urgency } + base).maxBy { it.ordinal }
}
