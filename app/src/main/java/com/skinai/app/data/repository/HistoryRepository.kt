package com.skinai.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import com.skinai.app.data.db.AppDatabase
import com.skinai.app.data.db.ScanEntity
import com.skinai.app.data.db.SpotEntity
import com.skinai.app.data.model.AnalysisSource
import com.skinai.app.data.model.BodyArea
import com.skinai.app.data.model.ConditionInfo
import com.skinai.app.data.model.FitzpatrickType
import com.skinai.app.data.model.ScanCategory
import com.skinai.app.data.model.ScanResult
import com.skinai.app.data.model.Spot
import com.skinai.app.data.model.SpotWithScans
import com.skinai.app.util.PhotoProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.ByteArrayOutputStream

/**
 * Scan history and tracked spots, stored only on this phone (Room database + encrypted photos
 * in the app's private files folder, excluded from backups).
 */
class HistoryRepository(private val context: Context, private val db: AppDatabase) {

    private val json = Json { ignoreUnknownKeys = true }
    private val scanDao = db.scanDao()
    private val spotDao = db.spotDao()
    private val photoDir get() = PhotoProvider.photoDir(context)

    val scans: Flow<List<ScanResult>> = scanDao.observeAll().map { list -> list.mapNotNull { it.toModel() } }

    fun observeScan(id: Long): Flow<ScanResult?> = scanDao.observeById(id).map { it?.toModel() }

    suspend fun getScan(id: Long): ScanResult? = scanDao.getById(id)?.toModel()

    /** Saves a changed recommendation (answers to the quick questions and the urgency they give). */
    suspend fun updateCondition(scanId: Long, info: ConditionInfo) = withContext(Dispatchers.IO) {
        scanDao.updateCondition(scanId, json.encodeToString(info))
    }

    /** Every tracked spot with its scans (newest first), soonest re-check first. */
    val spots: Flow<List<SpotWithScans>> = combine(spotDao.observeAll(), scans) { spotRows, allScans ->
        spotRows.map { row ->
            SpotWithScans(row.toModel(), allScans.filter { it.spotId == row.id })
        }
    }

    suspend fun getSpotWithScans(spotId: Long): SpotWithScans? {
        val spot = spotDao.getById(spotId)?.toModel() ?: return null
        return SpotWithScans(spot, scanDao.getForSpot(spotId).mapNotNull { it.toModel() })
    }

    /**
     * Saves the photo inside the app (encrypted) and stores the result. Returns the result with
     * its new id and the photo's content:// URI, readable only inside DermAI.
     */
    suspend fun saveScan(result: ScanResult, photo: Bitmap): ScanResult = withContext(Dispatchers.IO) {
        val jpeg = ByteArrayOutputStream().use { out ->
            photo.compress(Bitmap.CompressFormat.JPEG, 90, out)
            out.toByteArray()
        }
        // Stored encrypted; the URI decrypts it on read for this app only (see PhotoProvider)
        val uri = PhotoProvider.save(context, "scan_${result.timestamp}", jpeg).toString()
        val stored = result.copy(imagePath = uri)
        val id = scanDao.insert(stored.toEntity())
        stored.copy(id = id)
    }

    /** Starts tracking a new spot from [scanId]; the next check is due in [reminderWeeks]. */
    suspend fun trackSpot(scanId: Long, area: BodyArea, note: String, reminderWeeks: Int): Spot {
        val scan = scanDao.getById(scanId) ?: error("Scan $scanId not found")
        val spot = Spot(
            bodyArea = area,
            note = note.trim(),
            category = ScanCategory.valueOf(scan.category),
            reminderWeeks = reminderWeeks,
            nextCheckAt = System.currentTimeMillis() + weeksToMillis(reminderWeeks)
        )
        val spotId = spotDao.insert(spot.toEntity())
        scanDao.attachToSpot(scanId, spotId)
        return spot.copy(id = spotId)
    }

    /** Adds a new check to an existing spot and moves its next reminder forward. */
    suspend fun addCheckToSpot(scanId: Long, spotId: Long): Spot? {
        val row = spotDao.getById(spotId) ?: return null
        scanDao.attachToSpot(scanId, spotId)
        val updated = row.copy(nextCheckAt = System.currentTimeMillis() + weeksToMillis(row.reminderWeeks))
        spotDao.update(updated)
        return updated.toModel()
    }

    suspend fun updateReminder(spotId: Long, reminderWeeks: Int): Spot? {
        val row = spotDao.getById(spotId) ?: return null
        val lastCheck = scanDao.getForSpot(spotId).firstOrNull()?.timestamp ?: row.createdAt
        val updated = row.copy(reminderWeeks = reminderWeeks, nextCheckAt = lastCheck + weeksToMillis(reminderWeeks))
        spotDao.update(updated)
        return updated.toModel()
    }

    suspend fun allSpots(): List<Spot> = spotDao.getAll().map { it.toModel() }

    /** Stops tracking; the scans stay in history. */
    suspend fun deleteSpot(spotId: Long) {
        scanDao.detachFromSpot(spotId)
        spotDao.delete(spotId)
    }

    /** Deletes every scan, spot and saved photo. */
    suspend fun deleteEverything() = withContext(Dispatchers.IO) {
        scanDao.deleteAll()
        spotDao.deleteAll()
        photoDir.deleteRecursively()
        File(context.cacheDir, "reports").deleteRecursively()
        File(context.cacheDir, "images").deleteRecursively()
    }

    // ---- Mapping ---------------------------------------------------------------------

    private fun ScanResult.toEntity() = ScanEntity(
        id = id,
        category = category.name,
        imagePath = imagePath,
        predictedLabel = predictedLabel,
        confidence = confidence,
        scoresJson = json.encodeToString(allScores),
        conditionJson = json.encodeToString(conditionInfo),
        source = source.name,
        skinTone = skinTone.name,
        inconclusive = isInconclusive,
        spotId = spotId,
        timestamp = timestamp
    )

    private fun ScanEntity.toModel(): ScanResult? = try {
        ScanResult(
            id = id,
            category = ScanCategory.valueOf(category),
            imagePath = imagePath,
            predictedLabel = predictedLabel,
            confidence = confidence,
            allScores = json.decodeFromString<Map<String, Float>>(scoresJson),
            conditionInfo = json.decodeFromString<ConditionInfo>(conditionJson),
            source = AnalysisSource.valueOf(source),
            skinTone = FitzpatrickType.valueOf(skinTone),
            isInconclusive = inconclusive,
            spotId = spotId,
            timestamp = timestamp
        )
    } catch (e: Exception) {
        null // a row written by an older app version shouldn't crash the list
    }

    private fun Spot.toEntity() = SpotEntity(
        id = id, bodyArea = bodyArea.name, note = note, category = category.name,
        reminderWeeks = reminderWeeks, nextCheckAt = nextCheckAt, createdAt = createdAt
    )

    private fun SpotEntity.toModel() = Spot(
        id = id,
        bodyArea = runCatching { BodyArea.valueOf(bodyArea) }.getOrDefault(BodyArea.OTHER),
        note = note,
        category = runCatching { ScanCategory.valueOf(category) }.getOrDefault(ScanCategory.MOLE_CHECK),
        reminderWeeks = reminderWeeks,
        nextCheckAt = nextCheckAt,
        createdAt = createdAt
    )

    companion object {
        fun weeksToMillis(weeks: Int) = weeks * 7L * 24 * 60 * 60 * 1000
    }
}
