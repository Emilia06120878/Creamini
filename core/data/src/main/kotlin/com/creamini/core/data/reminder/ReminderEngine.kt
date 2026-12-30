package com.creamini.core.data.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.creamini.core.data.db.CreaminiDatabase
import com.creamini.core.data.db.ReminderEntity
import com.creamini.core.model.ReminderTargetType
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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
     * Effective battery whitelist state: true if either Android PowerManager reports Doze
     * exemption OR the user explicitly confirmed they allowed background launch in their
     * Honor/Huawei/Chinese OEM Phone Manager (whose separate App Launch toggle does not
     * always update AOSP PowerManager.isIgnoringBatteryOptimizations).
     */
    val isBatteryEffectivelyAllowed: Boolean
        get() = ignoringBatteryOptimizations || batteryManuallyConfirmed
}

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannels() {
        val channels = listOf(
            NotificationChannel(CHANNEL_EVENT, "Calendar Events · 日程提醒", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_TODO, "Todo Reminders · 待办提醒", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_MEMO, "Memo Reminders · 备忘录提醒", NotificationManager.IMPORTANCE_DEFAULT)
        )
        channels.forEach { ch ->
            ch.enableVibration(true)
            notificationManager.createNotificationChannel(ch)
        }
    }

    fun schedule(reminder: ReminderEntity) {
        if (reminder.isDismissed || reminder.triggerAtMillis <= System.currentTimeMillis() - 60_000L) return
        ensureChannels()
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_TARGET_TYPE, reminder.targetType)
            putExtra(EXTRA_TARGET_ID, reminder.targetId)
            putExtra(EXTRA_TITLE, reminder.title)
            putExtra(EXTRA_BODY, reminder.body)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reminder.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtMillis, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtMillis, pi)
        }
    }

    fun cancel(reminderId: String) {
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
        notificationManager.cancel(reminderId.hashCode())
    }

    fun checkHealth(batteryManuallyConfirmed: Boolean = false): ReminderHealthStatus {
        val notifOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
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

    companion object {
        const val CHANNEL_EVENT = "creamini_channel_event"
        const val CHANNEL_TODO = "creamini_channel_todo"
        const val CHANNEL_MEMO = "creamini_channel_memo"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_TARGET_TYPE = "target_type"
        const val EXTRA_TARGET_ID = "target_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
        const val ACTION_DONE = "com.creamini.reminder.ACTION_DONE"
        const val ACTION_SNOOZE_10M = "com.creamini.reminder.ACTION_SNOOZE_10M"
        const val ACTION_SNOOZE_1H = "com.creamini.reminder.ACTION_SNOOZE_1H"
    }
}

@AndroidEntryPoint
class ReminderAlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var database: CreaminiDatabase
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val targetType = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_TYPE) ?: ReminderTargetType.MEMO.name
        val targetId = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_ID) ?: ""
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "Creamini"
        val body = intent.getStringExtra(ReminderScheduler.EXTRA_BODY) ?: ""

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

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(body.ifBlank { "Creamini Reminder" })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .addAction(0, "完成 / Done", buildActionPi(ReminderScheduler.ACTION_DONE, 1))
            .addAction(0, "+10m", buildActionPi(ReminderScheduler.ACTION_SNOOZE_10M, 2))
            .addAction(0, "+1h", buildActionPi(ReminderScheduler.ACTION_SNOOZE_1H, 3))
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(reminderId.hashCode(), notification)

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                database.reminderDao().markFired(reminderId, System.currentTimeMillis())
            } finally {
                pending.finish()
            }
        }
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
                val reminders = database.reminderDao().getPendingReminders()
                reminders.forEach { scheduler.schedule(it) }
            } finally {
                pending.finish()
            }
        }
    }
}
