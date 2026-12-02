package com.bankflow.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.bankflow.app.data.db.BankFlowDatabase
import com.bankflow.app.data.entity.CategoryEntity
import com.bankflow.app.data.prefs.UserPreferencesRepository
import com.bankflow.app.data.prefs.UserPrefs
import com.bankflow.app.sms.SmsProcessingWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class BankFlowViewModel(application: Application) : AndroidViewModel(application) {
    private val db = BankFlowDatabase.getInstance(application)
    private val prefsRepo = UserPreferencesRepository(application)

    val transactions = db.transactionDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories = db.categoryDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bankAccounts = db.bankAccountDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences = prefsRepo.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPrefs())

    fun confirmTransaction(id: Long, categoryId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            db.transactionDao().confirmWithCategory(id, categoryId)
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.transactionDao().deleteById(id)
        }
    }

    fun saveCategory(category: CategoryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.categoryDao().upsert(category)
        }
    }

    fun simulateTestSms() {
        val now = System.currentTimeMillis()
        val data = Data.Builder()
            .putString(SmsProcessingWorker.KEY_SENDER, "AD-SBIINB")
            .putString(
                SmsProcessingWorker.KEY_BODY,
                "Dear UPI user A/C X9034 debited by Rs 485.50 transfer to ZOMATO zomato@hdfcbank Ref No TEST$now. Avl Bal Rs 67934.50 -SBI"
            )
            .putLong(SmsProcessingWorker.KEY_TIMESTAMP, now)
            .build()
        val req = OneTimeWorkRequestBuilder<SmsProcessingWorker>().setInputData(data).build()
        WorkManager.getInstance(getApplication()).enqueue(req)
    }

    fun toggleNotifications(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setConfirmationNotificationsEnabled(enabled) }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDarkTheme(enabled) }
    }

    fun clearAllLocalData() {
        viewModelScope.launch(Dispatchers.IO) {
            db.transactionDao().clearAll()
            db.bankAccountDao().clearAll()
            db.smsRecordDao().clearAll()
        }
    }
}
