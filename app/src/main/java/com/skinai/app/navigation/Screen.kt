package com.skinai.app.navigation

import android.net.Uri

/** Navigation routes. Tabs show the bottom bar; everything else is a full screen on top. */
object Routes {
    const val INTRO = "intro"
    const val HOME = "home"
    const val SPOTS = "spots"
    const val LEARN = "learn"
    const val ME = "me"
    val TABS = setOf(HOME, SPOTS, LEARN, ME)

    const val SCAN = "scan/{category}?spotId={spotId}"
    fun scan(category: String, spotId: Long? = null) = "scan/$category?spotId=${spotId ?: -1L}"

    const val RESULT = "result/{scanId}"
    fun result(scanId: Long) = "result/$scanId"

    const val HEATMAP = "heatmap/{scanId}"
    fun heatmap(scanId: Long) = "heatmap/$scanId"


    const val DOCTOR = "doctor?scanId={scanId}"
    fun doctor(scanId: Long? = null) = "doctor?scanId=${scanId ?: -1L}"

    const val SPOT = "spot/{spotId}"
    fun spot(spotId: Long) = "spot/$spotId"

    const val FAQ = "faq"

    const val LEARN_DETAIL = "learn/{category}/{label}"
    fun learnDetail(category: String, label: String) = "learn/$category/${Uri.encode(label)}"
}
