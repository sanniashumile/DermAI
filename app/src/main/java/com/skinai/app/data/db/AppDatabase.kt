package com.skinai.app.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * One scan as stored on the phone. Lists, condition text, answers and urgency are kept as JSON.
 */
@Entity(tableName = "scans", indices = [Index("spotId"), Index("timestamp")])
data class ScanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val imagePath: String,
    val predictedLabel: String,
    val confidence: Float,
    val scoresJson: String,
    val conditionJson: String,
    val source: String,
    val skinTone: String,
    val inconclusive: Boolean,
    val spotId: Long?,
    val timestamp: Long
)

@Entity(tableName = "spots")
data class SpotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bodyArea: String,
    val note: String,
    val category: String,
    val reminderWeeks: Int,
    val nextCheckAt: Long,
    val createdAt: Long
)

@Dao
interface ScanDao {
    @Query("SELECT * FROM scans ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ScanEntity>>

    @Query("SELECT * FROM scans WHERE id = :id")
    fun observeById(id: Long): Flow<ScanEntity?>

    @Query("SELECT * FROM scans WHERE id = :id")
    suspend fun getById(id: Long): ScanEntity?

    @Query("SELECT * FROM scans WHERE spotId = :spotId ORDER BY timestamp DESC")
    suspend fun getForSpot(spotId: Long): List<ScanEntity>

    @Insert
    suspend fun insert(scan: ScanEntity): Long

    @Query("UPDATE scans SET spotId = :spotId WHERE id = :scanId")
    suspend fun attachToSpot(scanId: Long, spotId: Long)

    @Query("UPDATE scans SET spotId = NULL WHERE spotId = :spotId")
    suspend fun detachFromSpot(spotId: Long)

    @Query("UPDATE scans SET conditionJson = :conditionJson WHERE id = :scanId")
    suspend fun updateCondition(scanId: Long, conditionJson: String)

    @Query("DELETE FROM scans WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM scans")
    suspend fun deleteAll()
}

@Dao
interface SpotDao {
    @Query("SELECT * FROM spots ORDER BY nextCheckAt ASC")
    fun observeAll(): Flow<List<SpotEntity>>

    @Query("SELECT * FROM spots WHERE id = :id")
    suspend fun getById(id: Long): SpotEntity?

    @Query("SELECT * FROM spots")
    suspend fun getAll(): List<SpotEntity>

    @Insert
    suspend fun insert(spot: SpotEntity): Long

    @Update
    suspend fun update(spot: SpotEntity)

    @Query("DELETE FROM spots WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM spots")
    suspend fun deleteAll()
}

@Database(entities = [ScanEntity::class, SpotEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scanDao(): ScanDao
    abstract fun spotDao(): SpotDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "dermai.db").build()
    }
}
