package com.skinai.app.data.model

/**
 * Where on the body a tracked spot is. [x] and [y] place its dot on the body map
 * (0..1 across a front-facing figure); left/right are the person's own left and right.
 */
enum class BodyArea(val x: Float, val y: Float) {
    FACE(0.50f, 0.07f),
    NECK(0.50f, 0.15f),
    CHEST(0.50f, 0.24f),
    STOMACH(0.50f, 0.38f),
    UPPER_BACK(0.56f, 0.27f),
    LOWER_BACK(0.56f, 0.40f),
    LEFT_ARM(0.80f, 0.33f),
    RIGHT_ARM(0.20f, 0.33f),
    LEFT_HAND(0.86f, 0.52f),
    RIGHT_HAND(0.14f, 0.52f),
    LEFT_LEG(0.60f, 0.72f),
    RIGHT_LEG(0.40f, 0.72f),
    FOOT(0.45f, 0.96f),
    OTHER(0.50f, 0.50f)
}

/** A spot the user has chosen to re-check over time. */
data class Spot(
    val id: Long = 0,
    val bodyArea: BodyArea,
    /** Optional note from the user, e.g. "near the elbow". */
    val note: String = "",
    val category: ScanCategory,
    val reminderWeeks: Int,
    val nextCheckAt: Long,
    val createdAt: Long = System.currentTimeMillis()
)

/** A spot together with its checks, newest first. */
data class SpotWithScans(
    val spot: Spot,
    val scans: List<ScanResult>
) {
    val latest: ScanResult? get() = scans.firstOrNull()
    val first: ScanResult? get() = scans.lastOrNull()
    fun isDue(now: Long = System.currentTimeMillis()) = now >= spot.nextCheckAt
    fun daysUntilDue(now: Long = System.currentTimeMillis()): Long =
        ((spot.nextCheckAt - now) / (24L * 60 * 60 * 1000)).coerceAtLeast(0)
}
