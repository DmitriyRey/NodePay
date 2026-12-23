package com.example.nodepay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// после перезагрузки или обновления приложения заново ставим напоминания
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            if (PrefsHelper(context).isLoggedIn()) {
                NotificationHelper.rescheduleAll(context)
            }
        }
    }
}