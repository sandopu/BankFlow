package com.bankflow.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["referenceId"], unique = false),
        Index(value = ["fingerprint"], unique = true),
        Index(value = ["timestamp"]),
        Index(value = ["categoryId"]),
        Index(value = ["bankName"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val referenceId: String?,
    val fingerprint: String,
    val bankName: String,
    val maskedAccount: String,
    val amount: Double,
    val timestamp: Long,
    val type: String, // DEBIT | CREDIT
    val paymentMethod: String, // UPI | IMPS | NEFT | RTGS | ATM | DEBIT_CARD | CREDIT_CARD | AUTO_DEBIT | UNKNOWN
    val upiId: String?,
    val senderName: String,
    val merchantName: String,
    val availableBalance: Double?,
    val categoryId: String,
    val suggestedCategoryId: String,
    val suggestionConfidence: String, // HIGH | MEDIUM | LOW
    val status: String, // PENDING | CONFIRMED
    val isSelfTransfer: Boolean = false,
    val linkedTransferId: Long? = null,
    val rawSms: String, // Sanitized locally; OTPs/PINs/CVVs/full account numbers stripped
    val smsSender: String,
    val notes: String? = null
)

@Entity(
    tableName = "bank_accounts",
    indices = [Index(value = ["bankName", "maskedAccount"], unique = true)]
)
data class BankAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankName: String,
    val maskedAccount: String,
    val lastKnownBalance: Double?,
    val updatedAt: Long
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconKey: String,
    val colorHex: String,
    val isDefault: Boolean,
    val kind: String // EXPENSE | INCOME | TRANSFER | BOTH
)

@Entity(
    tableName = "merchant_rules",
    indices = [Index(value = ["normalizedMerchant", "source"], unique = true)]
)
data class MerchantRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val normalizedMerchant: String,
    val categoryId: String,
    val source: String, // SYSTEM | USER_CORRECTION
    val hitCount: Int = 1,
    val updatedAt: Long
)

@Entity(tableName = "sms_processing_records")
data class SmsProcessingRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val smsSender: String,
    val redactedSms: String,
    val receivedAt: Long,
    val outcome: String, // PARSED | IGNORED_OTP | IGNORED_PROMO | IGNORED_NON_FINANCIAL | DUPLICATE_SKIPPED
    val transactionId: Long? = null,
    val reason: String
)

@Entity(tableName = "user_preferences")
data class UserPreferenceEntity(
    @PrimaryKey val id: Int = 1,
    val darkThemeEnabled: Boolean = false,
    val confirmationNotificationsEnabled: Boolean = true,
    val autoReconcileSelfTransfers: Boolean = true
)
