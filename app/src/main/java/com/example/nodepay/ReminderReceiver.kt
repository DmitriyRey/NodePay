package com.example.nodepay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val notifId = intent.getIntExtra("notif_id", 1001)
        val subText = intent.getStringExtra("sub_text") ?: "NodePay"
        val title = intent.getStringExtra("title") ?: "Напоминание об оплате"
        val shortText = intent.getStringExtra("short_text") ?: ""
        val bigText = intent.getStringExtra("big_text") ?: shortText

        NotificationHelper.showNotification(
            context = context,
            notifId = notifId,
            subText = subText,
            title = title,
            shortText = shortText,
            bigText = bigText
        )
    }
}