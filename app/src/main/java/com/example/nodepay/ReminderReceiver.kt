package com.example.nodepay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val shortText = intent.getStringExtra("short_text") ?: ""
        NotificationHelper.showNotification(
            context = context,
            notifId = intent.getIntExtra("notif_id", 1001),
            subText = intent.getStringExtra("sub_text") ?: "NodePay",
            title = intent.getStringExtra("title") ?: "Напоминание об оплате",
            shortText = shortText,
            bigText = intent.getStringExtra("big_text") ?: shortText
        )
    }
}