package com.skinai.app.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.skinai.app.MainActivity
import com.skinai.app.R
import com.skinai.app.SkinAIApplication
import com.skinai.app.data.model.BodyArea
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Local reminders (no server): one per tracked spot when its re-check is due, and an optional
 * morning sunscreen reminder.
 */
object Reminders {
    private const val CHANNEL_ID = "reminders"
    private const val SUN_WORK = "sun_reminder"
    private fun spotWork(spotId: Long) = "spot_reminder_$spotId"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, context.getString(R.string.reminder_channel_name), NotificationManager.IMPORTANCE_DEFAULT
            )
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Schedules (or moves) the reminder for a spot to fire at [atMillis]. */
    fun scheduleSpot(context: Context, spotId: Long, area: BodyArea, atMillis: Long) {
        val delay = (atMillis - System.currentTimeMillis()).coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<SpotReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("spotId" to spotId, "area" to area.name))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(spotWork(spotId), ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelSpot(context: Context, spotId: Long) =
        WorkManager.getInstance(context).cancelUniqueWork(spotWork(spotId))

    /** Daily at about 9 am. */
    fun setSunReminder(context: Context, on: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!on) {
            wm.cancelUniqueWork(SUN_WORK)
            return
        }
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_MONTH, 1)
        }
        val request = PeriodicWorkRequestBuilder<SunReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(next.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork(SUN_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancelAll(context: Context) = WorkManager.getInstance(context).cancelAllWork()

    internal fun show(context: Context, id: Int, title: String, text: String) {
        if (!canNotify(context)) return
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_splash_icon)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // permission was withdrawn; nothing to show
        }
    }
}

class SpotReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val spotId = inputData.getLong("spotId", -1L)
        if (spotId < 0) return Result.success()
        val app = applicationContext as SkinAIApplication
        // The spot may have been deleted, or checked again since this was scheduled
        val spot = app.historyRepository.getSpotWithScans(spotId)?.spot ?: return Result.success()
        if (spot.nextCheckAt > System.currentTimeMillis() + TimeUnit.HOURS.toMillis(1)) return Result.success()
        Reminders.show(
            applicationContext, spotId.toInt(),
            applicationContext.getString(R.string.reminder_spot_title),
            applicationContext.getString(R.string.reminder_spot_text, bodyAreaName(applicationContext, spot.bodyArea))
        )
        return Result.success()
    }
}

class SunReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Reminders.show(
            applicationContext, 1,
            applicationContext.getString(R.string.reminder_sun_title),
            applicationContext.getString(R.string.reminder_sun_text)
        )
        return Result.success()
    }
}

/** Localised name of a body area, for notifications and lists. */
fun bodyAreaName(context: Context, area: BodyArea): String = context.getString(
    when (area) {
        BodyArea.FACE -> R.string.area_face
        BodyArea.NECK -> R.string.area_neck
        BodyArea.CHEST -> R.string.area_chest
        BodyArea.STOMACH -> R.string.area_stomach
        BodyArea.UPPER_BACK -> R.string.area_upper_back
        BodyArea.LOWER_BACK -> R.string.area_lower_back
        BodyArea.LEFT_ARM -> R.string.area_left_arm
        BodyArea.RIGHT_ARM -> R.string.area_right_arm
        BodyArea.LEFT_HAND -> R.string.area_left_hand
        BodyArea.RIGHT_HAND -> R.string.area_right_hand
        BodyArea.LEFT_LEG -> R.string.area_left_leg
        BodyArea.RIGHT_LEG -> R.string.area_right_leg
        BodyArea.FOOT -> R.string.area_foot
        BodyArea.OTHER -> R.string.area_other
    }
)
