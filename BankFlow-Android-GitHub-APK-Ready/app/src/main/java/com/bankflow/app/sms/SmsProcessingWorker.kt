package com.bankflow.app.sms

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.bankflow.app.data.db.BankFlowDatabase
import com.bankflow.app.data.entity.*
import com.bankflow.app.data.prefs.UserPreferencesRepository
import com.bankflow.app.domain.CategoryClassifier
import com.bankflow.app.notification.TransactionNotificationManager
import kotlinx.coroutines.flow.first

class SmsProcessingWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val sender = inputData.getString(KEY_SENDER).orEmpty()
        val body = inputData.getString(KEY_BODY).orEmpty()
        val timestamp = inputData.getLong(KEY_TIMESTAMP, System.currentTimeMillis())

        val db = BankFlowDatabase.getInstance(applicationContext)
        val prefs = UserPreferencesRepository(applicationContext).prefsFlow.first()

        // Ensure default categories exist on first run
        if (db.categoryDao().getAllNow().isEmpty()) {
            db.categoryDao().upsertAll(BankFlowDatabase.defaultCategories())
        }

        when (val outcome = BankSmsParser.parse(sender, body, timestamp)) {
            is SmsParseOutcome.Ignored -> {
                db.smsRecordDao().insert(
                    SmsProcessingRecordEntity(
                        smsSender = sender,
                        redactedSms = outcome.redactedSms,
                        receivedAt = timestamp,
                        outcome = outcome.code,
                        reason = outcome.reason
                    )
                )
            }
            is SmsParseOutcome.Parsed -> {
                val duplicate = outcome.referenceId?.let { db.transactionDao().findByReferenceId(it) }
                    ?: db.transactionDao().findByFingerprint(outcome.fingerprint)
                    ?: db.transactionDao().findFallbackDuplicate(
                        outcome.amount,
                        outcome.bankName,
                        outcome.maskedAccount,
                        timestamp
                    )

                if (duplicate != null) {
                    db.smsRecordDao().insert(
                        SmsProcessingRecordEntity(
                            smsSender = sender,
                            redactedSms = outcome.sanitizedSms,
                            receivedAt = timestamp,
                            outcome = "DUPLICATE_SKIPPED",
                            reason = "Duplicate SMS skipped"
                        )
                    )
                    return Result.success()
                }

                val rules = db.merchantRuleDao().getAllRules()
                val categories = db.categoryDao().getAllNow()
                val suggestion = CategoryClassifier.suggest(
                    merchantName = outcome.merchantName,
                    upiId = outcome.upiId,
                    type = outcome.type,
                    paymentMethod = outcome.paymentMethod,
                    rules = rules,
                    categories = categories
                )

                val txnEntity = TransactionEntity(
                    referenceId = outcome.referenceId,
                    fingerprint = outcome.fingerprint,
                    bankName = outcome.bankName,
                    maskedAccount = outcome.maskedAccount,
                    amount = outcome.amount,
                    timestamp = timestamp,
                    type = outcome.type,
                    paymentMethod = outcome.paymentMethod,
                    upiId = outcome.upiId,
                    senderName = outcome.senderName,
                    merchantName = outcome.merchantName,
                    availableBalance = outcome.availableBalance,
                    categoryId = suggestion.categoryId,
                    suggestedCategoryId = suggestion.categoryId,
                    suggestionConfidence = suggestion.confidence,
                    status = if (prefs.confirmationNotificationsEnabled) "PENDING" else "CONFIRMED",
                    rawSms = outcome.sanitizedSms,
                    smsSender = sender
                )

                val insertedId = db.transactionDao().insert(txnEntity)
                if (insertedId <= 0L) return Result.success()

                if (outcome.bankName != "Unknown") {
                    db.bankAccountDao().upsert(
                        BankAccountEntity(
                            bankName = outcome.bankName,
                            maskedAccount = outcome.maskedAccount,
                            lastKnownBalance = outcome.availableBalance,
                            updatedAt = timestamp
                        )
                    )
                }

                if (prefs.autoReconcileSelfTransfers) {
                    val partner = db.transactionDao().findMatchingSelfTransferCounterpart(
                        outcome.type, outcome.bankName, outcome.amount, timestamp
                    )
                    if (partner != null) {
                        db.transactionDao().markSelfTransfer(insertedId, partner.id)
                        db.transactionDao().markSelfTransfer(partner.id, insertedId)
                    }
                }

                db.smsRecordDao().insert(
                    SmsProcessingRecordEntity(
                        smsSender = sender,
                        redactedSms = outcome.sanitizedSms,
                        receivedAt = timestamp,
                        outcome = "PARSED",
                        transactionId = insertedId,
                        reason = "Saved transaction and suggested ${suggestion.categoryName}"
                    )
                )

                if (prefs.confirmationNotificationsEnabled) {
                    TransactionNotificationManager.showConfirmationNotification(
                        context = applicationContext,
                        transaction = txnEntity.copy(id = insertedId),
                        suggestedCategoryName = suggestion.categoryName
                    )
                }
            }
        }
        return Result.success()
    }

    companion object {
        const val KEY_SENDER = "sms_sender"
        const val KEY_BODY = "sms_body"
        const val KEY_TIMESTAMP = "sms_timestamp"
    }
}
