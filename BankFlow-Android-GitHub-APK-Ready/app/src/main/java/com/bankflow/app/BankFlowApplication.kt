package com.bankflow.app

import android.app.Application
import com.bankflow.app.notification.TransactionNotificationManager

class BankFlowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        TransactionNotificationManager.ensureChannel(this)
    }
}
