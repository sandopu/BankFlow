package com.bankflow.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bankflow.app.data.db.BankFlowDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CONFIRM) return
        val txnId = intent.getLongExtra(EXTRA_TXN_ID, -1L)
        val categoryId = intent.getStringExtra(EXTRA_CATEGORY_ID) ?: "cat_other"
        if (txnId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = BankFlowDatabase.getInstance(context)
                db.transactionDao().confirmWithCategory(txnId, categoryId)
                TransactionNotificationManager.cancel(context, txnId)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_CONFIRM = "com.bankflow.app.ACTION_CONFIRM_TXN"
        const val EXTRA_TXN_ID = "extra_txn_id"
        const val EXTRA_CATEGORY_ID = "extra_category_id"
    }
}
