package com.bankflow.app.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

class SmsBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val sender = messages.first().originatingAddress.orEmpty()
        val fullBody = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
        val timestamp = messages.first().timestampMillis

        val workData = Data.Builder()
            .putString(SmsProcessingWorker.KEY_SENDER, sender)
            .putString(SmsProcessingWorker.KEY_BODY, fullBody)
            .putLong(SmsProcessingWorker.KEY_TIMESTAMP, timestamp)
            .build()

        val request = OneTimeWorkRequestBuilder<SmsProcessingWorker>()
            .setInputData(workData)
            .build()

        WorkManager.getInstance(context).enqueue(request)
    }
}
