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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object NotificationHelper {

    const val CHANNEL_ID = "nodepay_reminders_v2"
    private const val CHANNEL_NAME = "Напоминания об оплате VPS"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            )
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
        val dateStr = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
            .format(Date(server.nextPaymentDate))

        val stages = linkedSetOf(0, 1, 3, 5)
        if (server.remindDaysBefore > 5) stages.add(server.remindDaysBefore)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()

        for (daysBefore in stages) {
            if (daysBefore != 0 && daysBefore > server.remindDaysBefore) continue

            val fireCal = Calendar.getInstance()
            fireCal.timeInMillis = server.nextPaymentDate
            fireCal.add(Calendar.DAY_OF_YEAR, -daysBefore)
            fireCal.set(Calendar.HOUR_OF_DAY, 10)
            fireCal.set(Calendar.MINUTE, 0)
            fireCal.set(Calendar.SECOND, 0)
            fireCal.set(Calendar.MILLISECOND, 0)

            if (fireCal.timeInMillis <= now) continue

            val priceStr = CurrencyHelper.formatPrice(server.price, server.currency)
            val altHint = CurrencyHelper.formatReverseHint(server.price, server.currency, usd, eur)
            val fullPriceLine = if (altHint.isNotEmpty()) "$priceStr ($altHint)" else priceStr

            val whenTitle = when (daysBefore) {
                0 -> "Сегодня оплата · ${server.folder}"
                1 -> "Завтра оплата · ${server.folder}"
                else -> "Через $daysBefore дн. · ${server.folder}"
            }
            val whenText = when (daysBefore) {
                0 -> "срок сегодня"
                1 -> "остался 1 день"
                else -> "осталось $daysBefore дн."
            }
            val locationText = server.location.ifBlank { "Без локации" }
            val shortText = "$locationText · $priceStr"

            val bigText = buildString {
                append("Хостинг: ").append(server.folder).append('\n')
                append("Локация: ").append(locationText).append('\n')
                append("Сумма: ").append(fullPriceLine).append('\n')
                if (server.ipAddress.isNotBlank()) {
                    append("IP: ").append(server.ipAddress).append('\n')
                }
                append("Срок: ").append(dateStr).append(" (").append(whenText).append(")")
            }

            val reqCode = makeRequestCode(server.id, daysBefore)
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra("notif_id", reqCode)
                putExtra("sub_text", server.folder)
                putExtra("title", whenTitle)
                putExtra("short_text", shortText)
                putExtra("big_text", bigText)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            setAlarmSafe(alarmManager, fireCal.timeInMillis, pending)
        }
    }

    fun cancelServerReminders(context: Context, serverId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val slots = listOf(0, 1, 3, 5, 7, 14)
        for (slot in slots) {
            val reqCode = makeRequestCode(serverId, slot)
            val intent = Intent(context, ReminderReceiver::class.java)
            val pending = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }
    }

    fun rescheduleAll(context: Context) {
        val prefs = PrefsHelper(context)
        for (server in prefs.getServers()) {
            scheduleServerReminders(context, server)
        }
    }

    fun sendCustomTestNotification(
        context: Context,
        title: String,
        message: String,
        delaySeconds: Int
    ) {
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
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + delaySeconds * 1000L
        setAlarmSafe(alarmManager, triggerAt, pending)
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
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

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    private fun setAlarmSafe(
        alarmManager: AlarmManager,
        triggerAt: Long,
        pending: PendingIntent
    ) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    private fun makeRequestCode(serverId: String, daysBefore: Int): Int {
        return ((serverId.hashCode() and 0x03FFFFFF) * 20) + daysBefore
    }
}