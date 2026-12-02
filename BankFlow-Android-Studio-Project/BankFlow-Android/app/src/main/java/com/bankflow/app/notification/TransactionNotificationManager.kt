package com.bankflow.app.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.bankflow.app.R
import com.bankflow.app.data.entity.TransactionEntity
import com.bankflow.app.ui.QuickCategoryPickerActivity
import java.text.NumberFormat
import java.util.Locale

object TransactionNotificationManager {
    const val CHANNEL_ID = "bankflow_txn_confirm"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Transaction Confirmations",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Quickly confirm or categorize detected bank SMS transactions"
        }
        manager.createNotificationChannel(channel)
    }

    fun showConfirmationNotification(
        context: Context,
        transaction: TransactionEntity,
        suggestedCategoryName: String
    ) {
        ensureChannel(context)
        val notificationId = transaction.id.toInt()
        val inrFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        val direction = if (transaction.type == "CREDIT") "Credited" else "Debited"

        // Action 1: CONFIRM (Handled directly in background via BroadcastReceiver)
        val confirmIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_CONFIRM
            putExtra(NotificationActionReceiver.EXTRA_TXN_ID, transaction.id)
            putExtra(NotificationActionReceiver.EXTRA_CATEGORY_ID, transaction.suggestedCategoryId)
        }
        val confirmPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 1,
            confirmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 2: OTHER (Opens compact dialog-themed QuickCategoryPickerActivity)
        val otherIntent = Intent(context, QuickCategoryPickerActivity::class.java).apply {
            putExtra(NotificationActionReceiver.EXTRA_TXN_ID, transaction.id)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val otherPendingIntent = PendingIntent.getActivity(
            context,
            notificationId * 10 + 2,
            otherIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "${inrFormat.format(transaction.amount)} $direction · ${transaction.merchantName}"
        val body = "${transaction.bankName} (${transaction.maskedAccount}) · Suggested: $suggestedCategoryName"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bankflow_notif)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addAction(0, "CONFIRM", confirmPendingIntent)
            .addAction(0, "OTHER", otherPendingIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }

    fun cancel(context: Context, transactionId: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(transactionId.toInt())
    }
}
