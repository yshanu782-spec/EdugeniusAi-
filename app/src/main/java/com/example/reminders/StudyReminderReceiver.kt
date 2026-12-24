package com.example.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class StudyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val message = intent.getStringExtra(StudyReminderScheduler.EXTRA_MESSAGE)
            ?: "Time for your daily EduGenius AI revision!"
        StudyReminderScheduler.showNotification(context, message)
    }
}
