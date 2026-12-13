package com.hydrate.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class HydrationAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_NOTIF_DRINK -> {
                val prefs = context.getSharedPreferences(
                    HydrationWidgetProvider.PREFS_NAME,
                    Context.MODE_PRIVATE
                )
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val lastDate = prefs.getString(HydrationWidgetProvider.KEY_LAST_DATE, "")
                val currentMl = if (lastDate == today) {
                    prefs.getInt(HydrationWidgetProvider.KEY_DRUNK_ML, 0)
                } else {
                    0
                }
                val nextMl = (currentMl + 250).coerceAtMost(HydrationWidgetProvider.MAX_ML)

                prefs.edit()
                    .putInt(HydrationWidgetProvider.KEY_DRUNK_ML, nextMl)
                    .putString(HydrationWidgetProvider.KEY_LAST_DATE, today)
                    .apply()

                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(NOTIF_ID)

                HydrationWidgetProvider.updateAllWidgets(context)
                HydrationBarWidgetProvider.updateAllWidgets(context)
                context.sendBroadcast(
                    Intent(HydrationWidgetProvider.ACTION_HYDRATION_UPDATED)
                        .setPackage(context.packageName)
                )

                if (currentMl < HydrationWidgetProvider.GOAL_ML && nextMl >= HydrationWidgetProvider.GOAL_ML) {
                    showGoalCelebration(context, nextMl)
                }
            }

            ACTION_NOTIF_SNOOZE -> {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(NOTIF_ID)
                scheduleSnooze(context)
            }

            ACTION_SNOOZE_FIRE -> {
                showHydrationNotification(context)
            }

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                scheduleNextHourlyReminder(context)
                HydrationWidgetProvider.updateAllWidgets(context)
                HydrationBarWidgetProvider.updateAllWidgets(context)
            }

            ACTION_REMINDER -> {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                if (hour in 7..21) {
                    showHydrationNotification(context)
                }
                scheduleNextHourlyReminder(context)
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "daily_hydrate_reminders"
        private const val NOTIF_ID = 1001
        private const val GOAL_NOTIF_ID = 1002
        const val ACTION_REMINDER = "com.hydrate.app.ACTION_REMINDER"
        const val ACTION_NOTIF_DRINK = "com.hydrate.app.ACTION_NOTIF_DRINK"
        const val ACTION_NOTIF_SNOOZE = "com.hydrate.app.ACTION_NOTIF_SNOOZE"
        const val ACTION_SNOOZE_FIRE = "com.hydrate.app.ACTION_SNOOZE_FIRE"

        private fun ensureChannel(context: Context): NotificationManager {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Hydration Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Hourly 3D glass water reminders"
                }
                nm.createNotificationChannel(channel)
            }
            return nm
        }

        fun showHydrationNotification(context: Context) {
            val nm = ensureChannel(context)
            val ml = HydrationWidgetProvider.getTodayMl(context)
            val formattedMl = NumberFormat.getNumberInstance(Locale.US).format(ml)

            val customView = RemoteViews(context.packageName, R.layout.notification_hydrate_3d)
            customView.setTextViewText(R.id.notif_title, "Time to hydrate")
            customView.setTextViewText(
                R.id.notif_subtitle,
                "$formattedMl / 3,000 ml • Drink 250 ml"
            )
            customView.setProgressBar(
                R.id.notif_progress,
                HydrationWidgetProvider.GOAL_ML,
                ml.coerceAtMost(HydrationWidgetProvider.GOAL_ML),
                false
            )

            val drinkIntent = Intent(context, HydrationAlarmReceiver::class.java).apply {
                action = ACTION_NOTIF_DRINK
            }
            val drinkPending = PendingIntent.getBroadcast(
                context,
                301,
                drinkIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            customView.setOnClickPendingIntent(R.id.notif_btn_drink, drinkPending)

            val snoozeIntent = Intent(context, HydrationAlarmReceiver::class.java).apply {
                action = ACTION_NOTIF_SNOOZE
            }
            val snoozePending = PendingIntent.getBroadcast(
                context,
                302,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            customView.setOnClickPendingIntent(R.id.notif_btn_snooze, snoozePending)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                303,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher)
                .setCustomContentView(customView)
                .setCustomBigContentView(customView)
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setContentIntent(openPending)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()

            nm.notify(NOTIF_ID, notification)
        }

        private fun showGoalCelebration(context: Context, totalMl: Int) {
            val nm = ensureChannel(context)
            val formatted = NumberFormat.getNumberInstance(Locale.US).format(totalMl)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("Daily Goal Reached!")
                .setContentText("Awesome! You've reached $formatted ml today.")
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            nm.notify(GOAL_NOTIF_ID, notification)
        }

        fun scheduleNextHourlyReminder(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, HydrationAlarmReceiver::class.java).apply {
                action = ACTION_REMINDER
            }
            val pending = PendingIntent.getBroadcast(
                context,
                401,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val next = Calendar.getInstance().apply {
                add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
            }
        }

        private fun scheduleSnooze(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, HydrationAlarmReceiver::class.java).apply {
                action = ACTION_SNOOZE_FIRE
            }
            val pending = PendingIntent.getBroadcast(
                context,
                402,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAt = System.currentTimeMillis() + 15 * 60 * 1000L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        }
    }
}
