package com.cadence.tasks.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.cadence.tasks.CadenceApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action in SUPPORTED_ACTIONS) {
            val pendingResult = goAsync()
            val app = context.applicationContext as CadenceApplication
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    app.container.repository.rescheduleAllActiveReminders()
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        )
    }
}
