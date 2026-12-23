package com.example.nodepay

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Calendar

object NotificationHelper {

    const val CHANNEL_ID = "nodepay_reminders_v2"
    private const val CHANNEL_NAME = "Напоминания об оплате VPS"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH)
            channel.description = "Уведомления о сроках оплаты серверов NodePay"
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun scheduleServerReminders(context: Context, server: ServerItem) {
        createChannel(context)
        cancelServerReminders(context, server.id)

        val prefs = PrefsHelper(context)
        val usd = prefs.getUsdRate()
        val eur = prefs.getEurRate()
        val dateStr = UiHelper.formatDate(server.nextPaymentDate)
        val stages = linkedSetOf(0, 1, 3, 5)
        if (server.remindDaysBefore > 5) stages.add(server.remindDaysBefore)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()

        for (daysBefore in stages) {
            if (daysBefore != 0 && daysBefore > server.remindDaysBefore) continue

            val fireCal = Calendar.getInstance().apply {
                timeInMillis = server.nextPaymentDate
                add(Calendar.DAY_OF_YEAR, -daysBefore)
                set(Calendar.HOUR_OF_DAY, 10)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (fireCal.timeInMillis <= now) continue

            val price = CurrencyHelper.formatPrice(server.price, server.currency)
            val alt = CurrencyHelper.formatReverseHint(server.price, server.currency, usd, eur)
            val priceLine = if (alt.isNotEmpty()) "$price ($alt)" else price
            val location = server.location.ifBlank { "Без локации" }

            val title = when (daysBefore) {
                0 -> "Сегодня оплата · ${server.folder}"
                1 -> "Завтра оплата · ${server.folder}"
                else -> "Через $daysBefore дн. · ${server.folder}"
            }
            val leftText = when (daysBefore) {
                0 -> "срок сегодня"
                1 -> "остался 1 день"
                else -> "осталось $daysBefore дн."
            }
            val ipLine = if (server.ipAddress.isNotBlank()) "IP: ${server.ipAddress}\n" else ""
            val bigText = "Хостинг: ${server.folder}\nЛокация: $location\nСумма: $priceLine\n${ipLine}Срок: $dateStr ($leftText)"

            val reqCode = makeRequestCode(server.id, daysBefore)
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra("notif_id", reqCode)
                putExtra("sub_text", server.folder)
                putExtra("title", title)
                putExtra("short_text", "$location · $price")
                putExtra("big_text", bigText)
            }
            val pending = PendingIntent.getBroadcast(
                context, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setAlarm(alarmManager, fireCal.timeInMillis, pending)
        }
    }

    fun cancelServerReminders(context: Context, serverId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (slot in listOf(0, 1, 3, 5, 7, 14)) {
            val reqCode = makeRequestCode(serverId, slot)
            val pending = PendingIntent.getBroadcast(
                context, reqCode, Intent(context, ReminderReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }
    }

    fun rescheduleAll(context: Context) {
        for (server in PrefsHelper(context).getServers()) {
            scheduleServerReminders(context, server)
        }
    }

    fun sendCustomTestNotification(context: Context, title: String, message: String, delaySeconds: Int) {
        createChannel(context)
        val reqCode = 900001 + ((System.currentTimeMillis() / 1000L) % 1000L).toInt()
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("notif_id", reqCode)
            putExtra("sub_text", "Тест уведомления")
            putExtra("title", title)
            putExtra("short_text", message)
            putExtra("big_text", message)
        }
        val pending = PendingIntent.getBroadcast(
            context, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        setAlarm(alarmManager, System.currentTimeMillis() + delaySeconds * 1000L, pending)
    }

    fun showNotification(
        context: Context,
        notifId: Int,
        subText: String,
        title: String,
        shortText: String,
        bigText: String
    ) {
        createChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context, notifId, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_nodepay)
            .setColor(Color.parseColor("#09090B"))
            .setSubText(subText)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()
        NotificationManagerCompat.from(context).notify(notifId, notif)
    }

    private fun setAlarm(alarmManager: AlarmManager, triggerAt: Long, pending: PendingIntent) {
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        try {
            if (canExact) alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            else alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    private fun makeRequestCode(serverId: String, daysBefore: Int): Int {
        return ((serverId.hashCode() and 0x03FFFFFF) * 20) + daysBefore
    }
}