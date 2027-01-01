package com.creamini.core.data.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.creamini.core.data.R
import com.creamini.core.data.db.CalendarEventEntity
import com.creamini.core.data.db.CreaminiDatabase
import com.creamini.core.data.db.ReminderEntity
import com.creamini.core.lunar.RecurrenceCalculator
import com.creamini.core.model.RecurrenceRule
import com.creamini.core.model.ReminderTargetType
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class ReminderHealthStatus(
    val notificationsGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val deviceManufacturer: String,
    val batteryManuallyConfirmed: Boolean = false
) {
    val isHonorOrHuaweiRom: Boolean
        get() {
            val m = deviceManufacturer.lowercase()
            return m.contains("honor") || m.contains("huawei") || m.contains("hihonor")
        }

    /**
     * Effective battery whitelist state: true if Android PowerManager reports Doze exemption,
     * OR on Honor/Huawei ROMs where the OEM Phone Manager App Launch toggle does not always flip
     * AOSP PowerManager.isIgnoringBatteryOptimizations(), the user explicitly confirmed it.
     */
    val isBatteryEffectivelyAllowed: Boolean
        get() = ignoringBatteryOptimizations || (isHonorOrHuaweiRom && batteryManuallyConfirmed)
}

/**
 * Pure calendar event reminder trigger calculation shared by [CalendarRepository],
 * [ReminderScheduler.rescheduleAllPending], and recurring event follow-up scheduling.
 */
object EventReminderCalculator {
    const val RECENTLY_DUE_WINDOW_MS = 10 * 60_000L
    private const val MAX_ADVANCE_STEPS = 2000

    /**
     * Computes the next trigger timestamp (epoch millis) for [event] with optional [recurrence].
     *
     * - All-day events are anchored at **09:00 local time** on their start date (instead of 00:00),
     *   matching [computeReminderAtMillis] so today's all-day events fire at a sensible hour.
     * - Recurring events automatically advance past expired occurrences until a trigger at or after
     *   `nowMillis - recentlyDueWindowMs` (and strictly after `afterTriggerMillis`, when provided) is found.
     * - Returns `null` when reminders are disabled, the event is deleted, or no future occurrence exists.
     */
    fun computeNextTriggerMillis(
        event: CalendarEventEntity,
        recurrence: RecurrenceRule?,
        nowMillis: Long,
        afterTriggerMillis: Long? = null,
        recentlyDueWindowMs: Long = RECENTLY_DUE_WINDOW_MS
    ): Long? {
        val offset = event.reminderOffsetMinutes ?: return null
        if (event.deletedAt != null) return null

        val zone = runCatching { ZoneId.of(event.timezoneId) }.getOrElse { ZoneId.systemDefault() }
        val offsetMs = offset.coerceAtLeast(0) * 60_000L
        var occurrenceAnchor = if (event.isAllDay) {
            val startDate = Instant.ofEpochMilli(event.startAtMillis).atZone(zone).toLocalDate()
            startDate.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        } else {
            event.startAtMillis
        }

        var trigger = occurrenceAnchor - offsetMs
        val minAllowedTrigger = if (afterTriggerMillis != null) {
            maxOf(afterTriggerMillis + 1L, nowMillis)
        } else {
            nowMillis - recentlyDueWindowMs
        }

        if (recurrence == null) {
            return if (trigger >= minAllowedTrigger) trigger else null
        }

        var steps = 0
        while (trigger < minAllowedTrigger && steps < MAX_ADVANCE_STEPS) {
            val nextAnchor = RecurrenceCalculator.nextOccurrenceMillis(occurrenceAnchor, recurrence, zone)
                ?: return null
            if (nextAnchor <= occurrenceAnchor) return null
            occurrenceAnchor = nextAnchor
            trigger = occurrenceAnchor - offsetMs
            steps++
        }
        return if (trigger >= minAllowedTrigger) trigger else null
    }
}

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannels() {
        // Remove legacy v1 channels so users never see stale low-importance duplicates in Settings
        LEGACY_CHANNELS.forEach { oldId ->
            runCatching { notificationManager.deleteNotificationChannel(oldId) }
        }

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val specs = listOf(
            Triple(CHANNEL_EVENT, "日程提醒 · Calendar Events", "Scheduled calendar event alerts"),
            Triple(CHANNEL_TODO, "待办提醒 · Todo Reminders", "Scheduled todo task alerts"),
            Triple(CHANNEL_MEMO, "备忘录提醒 · Memo Reminders", "Scheduled memo alerts")
        )
        specs.forEach { (id, name, desc) ->
            val ch = NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply {
                description = desc
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 220L, 120L, 220L)
                enableLights(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
                setSound(soundUri, audioAttrs)
            }
            notificationManager.createNotificationChannel(ch)
        }
    }

    fun schedule(reminder: ReminderEntity) {
        if (reminder.isDismissed || reminder.isFired) return
        val now = System.currentTimeMillis()
        if (reminder.triggerAtMillis < now - EventReminderCalculator.RECENTLY_DUE_WINDOW_MS) {
            return
        }

        ensureChannels()

        val effectiveTrigger = if (reminder.triggerAtMillis <= now) {
            now + 1_000L
        } else {
            reminder.triggerAtMillis
        }

        val alarmPi = PendingIntent.getBroadcast(
            context,
            reminder.id.hashCode(),
            buildAlarmIntent(reminder),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_TYPE, reminder.targetType)
            putExtra(EXTRA_TARGET_ID, reminder.targetId)
        }
        val showPi = showIntent?.let {
            PendingIntent.getActivity(
                context,
                reminder.id.hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            // setAlarmClock() wakes deep Doze & aggressive OEM power managers (Honor MagicOS, Xiaomi, Huawei, etc.)
            val scheduledClock = runCatching {
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(effectiveTrigger, showPi),
                    alarmPi
                )
            }.isSuccess
            if (!scheduledClock) {
                val scheduledExact = runCatching {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, effectiveTrigger, alarmPi)
                }.isSuccess
                if (!scheduledExact) {
                    runCatching {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, effectiveTrigger, alarmPi)
                    }
                }
            }
        } else {
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, effectiveTrigger, alarmPi)
            }
        }

        // Enqueue WorkManager backup worker (+12s grace) so if an OEM kills the broadcast alarm,
        // WorkManager still delivers the reminder idempotently once.
        enqueueFallbackWork(reminder.id, (effectiveTrigger - now).coerceAtLeast(0L) + FALLBACK_WORK_GRACE_MS)
    }

    fun cancel(reminderId: String) {
        val uniqueIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            data = reminderUri(reminderId)
        }
        PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            uniqueIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let { pi ->
            alarmManager.cancel(pi)
            pi.cancel()
        }

        // Also clean up any legacy PendingIntent created before v0.1.3 (no action/data)
        val legacyIntent = Intent(context, ReminderAlarmReceiver::class.java)
        PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            legacyIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let { pi ->
            alarmManager.cancel(pi)
            pi.cancel()
        }

        cancelFallbackWork(reminderId)
        notificationManager.cancel(reminderId.hashCode())
    }

    fun cancelFallbackWork(reminderId: String) {
        runCatching {
            WorkManager.getInstance(context).cancelUniqueWork(fallbackWorkName(reminderId))
        }
    }

    /**
     * Re-arms every pending reminder in [db] and heals recurring calendar events whose previous
     * occurrence already fired or expired while the device was off.
     */
    suspend fun rescheduleAllPending(db: CreaminiDatabase) {
        ensureChannels()
        val now = System.currentTimeMillis()
        val pending = db.reminderDao().getPendingReminders()
        val scheduledIds = HashSet<String>(pending.size)
        pending.forEach { reminder ->
            schedule(reminder)
            scheduledIds.add(reminder.id)
        }

        // Self-heal active recurring calendar events so their next future occurrence is always armed
        val events = db.calendarEventDao().getAllActive()
        for (event in events) {
            val offset = event.reminderOffsetMinutes ?: continue
            val recJson = event.recurrenceJson ?: continue
            val remId = "rem_event_${event.id}"
            if (remId in scheduledIds) continue
            val existing = db.reminderDao().getById(remId)
            if (existing != null && !existing.isFired && !existing.isDismissed &&
                existing.triggerAtMillis >= now - EventReminderCalculator.RECENTLY_DUE_WINDOW_MS
            ) {
                continue
            }
            val rule = runCatching { fallbackJson.decodeFromString<RecurrenceRule>(recJson) }.getOrNull() ?: continue
            val nextTrigger = EventReminderCalculator.computeNextTriggerMillis(
                event = event,
                recurrence = rule,
                nowMillis = now,
                afterTriggerMillis = existing?.triggerAtMillis
            ) ?: continue
            val refreshed = ReminderEntity(
                id = remId,
                targetType = ReminderTargetType.EVENT.name,
                targetId = event.id,
                title = event.title,
                body = event.location.ifBlank { event.description.take(100) },
                triggerAtMillis = nextTrigger,
                offsetMinutes = offset,
                isFired = false,
                isDismissed = false,
                createdAt = existing?.createdAt ?: event.createdAt,
                updatedAt = now
            )
            db.reminderDao().upsert(refreshed)
            schedule(refreshed)
        }
    }

    fun checkHealth(batteryManuallyConfirmed: Boolean = false): ReminderHealthStatus {
        val permissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val appNotificationsEnabled = runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(true)
        val notifOk = permissionOk && appNotificationsEnabled
        val exactOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryOk = runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
        val manufacturer = listOfNotNull(Build.MANUFACTURER, Build.BRAND)
            .distinctBy { it.lowercase() }
            .joinToString(" / ")
            .ifBlank { "Android" }
        return ReminderHealthStatus(
            notificationsGranted = notifOk,
            exactAlarmGranted = exactOk,
            ignoringBatteryOptimizations = batteryOk,
            deviceManufacturer = manufacturer,
            batteryManuallyConfirmed = batteryManuallyConfirmed
        )
    }

    /**
     * Direct 1-tap system dialog asking Android (including Honor MagicOS) to add Creamini to
     * AOSP Doze battery optimization whitelist so PowerManager.isIgnoringBatteryOptimizations()
     * flips immediately to true. Falls back gracefully to the battery optimization list.
     */
    fun buildBatteryOptimizationRequestIntent(): Intent {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        return if (direct.resolveActivity(context.packageManager) != null) {
            direct
        } else {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        }
    }

    /**
     * Opens Honor/Huawei App Launch Management (应用启动管理) when present, otherwise opens
     * this app's system details page.
     */
    fun buildOemBackgroundLaunchIntent(): Intent {
        val candidates = listOf(
            ComponentName("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.hihonor.systemmanager", "com.hihonor.systemmanager.optimize.bootstart.BootStartActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
        )
        for (cn in candidates) {
            val intent = Intent().setComponent(cn)
            if (intent.resolveActivity(context.packageManager) != null) return intent
        }
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    fun buildExactAlarmSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
    }

    private fun buildAlarmIntent(reminder: ReminderEntity): Intent =
        Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            data = reminderUri(reminder.id)
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_TARGET_TYPE, reminder.targetType)
            putExtra(EXTRA_TARGET_ID, reminder.targetId)
            putExtra(EXTRA_TITLE, reminder.title)
            putExtra(EXTRA_BODY, reminder.body)
        }

    private fun enqueueFallbackWork(reminderId: String, delayMillis: Long) {
        runCatching {
            val request = OneTimeWorkRequestBuilder<ReminderFallbackWorker>()
                .setInitialDelay(delayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(EXTRA_REMINDER_ID to reminderId))
                .addTag(WORK_TAG_REMINDER_FALLBACK)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                fallbackWorkName(reminderId),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    companion object {
        const val CHANNEL_EVENT = "creamini_channel_event_v2"
        const val CHANNEL_TODO = "creamini_channel_todo_v2"
        const val CHANNEL_MEMO = "creamini_channel_memo_v2"
        private val LEGACY_CHANNELS = listOf(
            "creamini_channel_event",
            "creamini_channel_todo",
            "creamini_channel_memo"
        )

        const val ACTION_FIRE_REMINDER = "com.creamini.reminder.ACTION_FIRE"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_TARGET_TYPE = "target_type"
        const val EXTRA_TARGET_ID = "target_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
        const val ACTION_DONE = "com.creamini.reminder.ACTION_DONE"
        const val ACTION_SNOOZE_10M = "com.creamini.reminder.ACTION_SNOOZE_10M"
        const val ACTION_SNOOZE_1H = "com.creamini.reminder.ACTION_SNOOZE_1H"

        private const val WORK_TAG_REMINDER_FALLBACK = "creamini_reminder_fallback"
        private const val FALLBACK_WORK_GRACE_MS = 12_000L

        internal val fallbackJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        internal fun reminderUri(reminderId: String): Uri =
            Uri.parse("creamini://reminder/$reminderId")

        internal fun fallbackWorkName(reminderId: String): String =
            "reminder_fallback_$reminderId"
    }
}

/**
 * Shared, idempotent notification delivery engine used by both [ReminderAlarmReceiver]
 * and [ReminderFallbackWorker]. Uses an atomic Room update (`markFiredIfPending`) so each
 * reminder fires reliably once and never duplicates.
 */
internal object ReminderNotificationPoster {
    suspend fun postReminderIfPending(
        context: Context,
        database: CreaminiDatabase,
        scheduler: ReminderScheduler,
        reminderId: String,
        fallbackTargetType: String? = null,
        fallbackTargetId: String? = null,
        fallbackTitle: String? = null,
        fallbackBody: String? = null
    ): Boolean {
        val now = System.currentTimeMillis()
        val dbReminder = database.reminderDao().getById(reminderId) ?: return false
        if (dbReminder.isFired || dbReminder.isDismissed) return false

        // Guard against stale alarms/workers when the user snoozed/edited this reminder to a later time
        if (dbReminder.triggerAtMillis > now + 60_000L) return false

        // Atomic idempotency gate: exactly one path (Alarm OR FallbackWorker) wins
        val claimed = database.reminderDao().markFiredIfPending(reminderId, now) > 0
        if (!claimed) return false

        scheduler.cancelFallbackWork(reminderId)

        val targetType = dbReminder.targetType.ifBlank { fallbackTargetType ?: ReminderTargetType.MEMO.name }
        val targetId = dbReminder.targetId.ifBlank { fallbackTargetId.orEmpty() }
        val title = dbReminder.title.ifBlank { fallbackTitle ?: "Creamini" }
        val body = dbReminder.body.ifBlank { fallbackBody.orEmpty() }

        postSystemNotification(
            context = context,
            scheduler = scheduler,
            reminderId = reminderId,
            targetType = targetType,
            targetId = targetId,
            title = title,
            body = body
        )

        // If this was a recurring Calendar Event, immediately arm the next future occurrence!
        if (targetType == ReminderTargetType.EVENT.name && targetId.isNotBlank()) {
            scheduleNextRecurringEventOccurrence(
                database = database,
                scheduler = scheduler,
                eventId = targetId,
                firedTriggerMillis = dbReminder.triggerAtMillis,
                nowMillis = now
            )
        }
        return true
    }

    private fun postSystemNotification(
        context: Context,
        scheduler: ReminderScheduler,
        reminderId: String,
        targetType: String,
        targetId: String,
        title: String,
        body: String
    ) {
        scheduler.ensureChannels()
        val channelId = when (targetType) {
            ReminderTargetType.EVENT.name -> ReminderScheduler.CHANNEL_EVENT
            ReminderTargetType.TODO.name -> ReminderScheduler.CHANNEL_TODO
            else -> ReminderScheduler.CHANNEL_MEMO
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderScheduler.EXTRA_TARGET_TYPE, targetType)
            putExtra(ReminderScheduler.EXTRA_TARGET_ID, targetId)
        }
        val contentPi = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                reminderId.hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun buildActionPi(action: String, codeOffset: Int): PendingIntent {
            val actionIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                this.action = action
                data = Uri.parse("creamini://reminder-action/$reminderId/$codeOffset")
                putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                putExtra(ReminderScheduler.EXTRA_TARGET_TYPE, targetType)
                putExtra(ReminderScheduler.EXTRA_TARGET_ID, targetId)
            }
            return PendingIntent.getBroadcast(
                context,
                reminderId.hashCode() + codeOffset,
                actionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val fallbackText = when (targetType) {
            ReminderTargetType.EVENT.name -> "日程提醒 · Calendar Event"
            ReminderTargetType.TODO.name -> "待办提醒 · Todo Reminder"
            else -> "备忘录提醒 · Memo Reminder"
        }
        val contentText = body.ifBlank { fallbackText }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_creamini_notification)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setContentIntent(contentPi)
            .addAction(0, "完成 / Done", buildActionPi(ReminderScheduler.ACTION_DONE, 1))
            .addAction(0, "+10m", buildActionPi(ReminderScheduler.ACTION_SNOOZE_10M, 2))
            .addAction(0, "+1h", buildActionPi(ReminderScheduler.ACTION_SNOOZE_1H, 3))
            .build()

        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(reminderId.hashCode(), notification)
        }
    }

    private suspend fun scheduleNextRecurringEventOccurrence(
        database: CreaminiDatabase,
        scheduler: ReminderScheduler,
        eventId: String,
        firedTriggerMillis: Long,
        nowMillis: Long
    ) {
        val event = database.calendarEventDao().getById(eventId) ?: return
        val offset = event.reminderOffsetMinutes ?: return
        val recJson = event.recurrenceJson ?: return
        if (event.deletedAt != null) return
        val rule = runCatching {
            ReminderScheduler.fallbackJson.decodeFromString<RecurrenceRule>(recJson)
        }.getOrNull() ?: return

        val nextTrigger = EventReminderCalculator.computeNextTriggerMillis(
            event = event,
            recurrence = rule,
            nowMillis = nowMillis,
            afterTriggerMillis = firedTriggerMillis
        ) ?: return

        val nextEntity = ReminderEntity(
            id = "rem_event_${event.id}",
            targetType = ReminderTargetType.EVENT.name,
            targetId = event.id,
            title = event.title,
            body = event.location.ifBlank { event.description.take(100) },
            triggerAtMillis = nextTrigger,
            offsetMinutes = offset,
            isFired = false,
            isDismissed = false,
            createdAt = event.createdAt,
            updatedAt = nowMillis
        )
        database.reminderDao().upsert(nextEntity)
        scheduler.schedule(nextEntity)
    }
}

@AndroidEntryPoint
class ReminderAlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var database: CreaminiDatabase
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val targetType = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_TYPE)
        val targetId = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_ID)
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE)
        val body = intent.getStringExtra(ReminderScheduler.EXTRA_BODY)

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = runCatching {
            pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Creamini:ReminderAlarm")?.apply {
                setReferenceCounted(false)
                acquire(10_000L)
            }
        }.getOrNull()

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                ReminderNotificationPoster.postReminderIfPending(
                    context = context.applicationContext,
                    database = database,
                    scheduler = scheduler,
                    reminderId = reminderId,
                    fallbackTargetType = targetType,
                    fallbackTargetId = targetId,
                    fallbackTitle = title,
                    fallbackBody = body
                )
            } finally {
                runCatching {
                    if (wakeLock?.isHeld == true) wakeLock.release()
                }
                pending.finish()
            }
        }
    }
}

@HiltWorker
class ReminderFallbackWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val database: CreaminiDatabase,
    private val scheduler: ReminderScheduler
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getString(ReminderScheduler.EXTRA_REMINDER_ID) ?: return Result.success()
        val reminder = database.reminderDao().getById(reminderId) ?: return Result.success()
        if (reminder.isFired || reminder.isDismissed) return Result.success()
        val now = System.currentTimeMillis()
        if (reminder.triggerAtMillis > now + 30_000L) return Result.success()

        runCatching {
            ReminderNotificationPoster.postReminderIfPending(
                context = applicationContext,
                database = database,
                scheduler = scheduler,
                reminderId = reminderId
            )
        }
        return Result.success()
    }
}

@AndroidEntryPoint
class ReminderActionReceiver : BroadcastReceiver() {
    @Inject lateinit var database: CreaminiDatabase
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val targetType = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_TYPE)
        val targetId = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_ID)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(reminderId.hashCode())

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                when (intent.action) {
                    ReminderScheduler.ACTION_DONE -> {
                        database.reminderDao().markDismissed(reminderId, now)
                        scheduler.cancelFallbackWork(reminderId)
                        if (targetType == ReminderTargetType.TODO.name && !targetId.isNullOrBlank()) {
                            val todo = database.todoDao().getById(targetId)
                            if (todo != null && !todo.isCompleted) {
                                database.todoDao().upsertTodo(
                                    todo.copy(isCompleted = true, completedAtMillis = now, updatedAt = now)
                                )
                            }
                        }
                    }
                    ReminderScheduler.ACTION_SNOOZE_10M -> {
                        val next = now + 10 * 60_000L
                        database.reminderDao().snooze(reminderId, next, now)
                        database.reminderDao().getById(reminderId)?.let { scheduler.schedule(it) }
                    }
                    ReminderScheduler.ACTION_SNOOZE_1H -> {
                        val next = now + 60 * 60_000L
                        database.reminderDao().snooze(reminderId, next, now)
                        database.reminderDao().getById(reminderId)?.let { scheduler.schedule(it) }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

@AndroidEntryPoint
class ReminderBootReceiver : BroadcastReceiver() {
    @Inject lateinit var database: CreaminiDatabase
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                runCatching {
                    scheduler.rescheduleAllPending(database)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
