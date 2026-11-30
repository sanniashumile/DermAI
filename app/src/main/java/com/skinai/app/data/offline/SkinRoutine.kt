package com.skinai.app.data.offline

import androidx.annotation.StringRes
import com.skinai.app.R

/**
 * A simple daily skin care checklist built from a Cosmetic scan result.
 * General care only: no product brands and no medicines (choosing a medicine is a doctor's job).
 */
object SkinRoutine {

    enum class Time { MORNING, NIGHT }

    data class Item(val id: String, @StringRes val text: Int, val time: Time)

    private val base = listOf(
        Item("m_wash", R.string.routine_m_wash, Time.MORNING),
        Item("m_moist", R.string.routine_m_moist, Time.MORNING),
        Item("m_spf", R.string.routine_m_spf, Time.MORNING),
        Item("n_wash", R.string.routine_n_wash, Time.NIGHT),
        Item("n_moist", R.string.routine_n_moist, Time.NIGHT)
    )

    private val extra = mapOf(
        "acne" to listOf(
            Item("x_oilfree", R.string.routine_x_oilfree, Time.MORNING),
            Item("x_nopick", R.string.routine_x_nopick, Time.NIGHT)
        ),
        "blackheades" to listOf(
            Item("x_oilfree", R.string.routine_x_oilfree, Time.MORNING),
            Item("x_nosqueeze", R.string.routine_x_nosqueeze, Time.NIGHT)
        ),
        "dark spots" to listOf(
            Item("x_reapply", R.string.routine_x_reapply, Time.MORNING),
            Item("x_shade", R.string.routine_x_shade, Time.MORNING)
        ),
        "pores" to listOf(
            Item("x_oilfree", R.string.routine_x_oilfree, Time.MORNING),
            Item("x_sweat", R.string.routine_x_sweat, Time.NIGHT)
        ),
        "wrinkles" to listOf(
            Item("x_reapply", R.string.routine_x_reapply, Time.MORNING),
            Item("x_shade", R.string.routine_x_shade, Time.MORNING)
        )
    )

    /** The cosmetic labels a routine exists for (the Cosmetic scan's own labels). */
    fun supports(label: String?) = label != null && label in extra

    fun itemsFor(label: String): List<Item> = base + (extra[label] ?: emptyList())
}
