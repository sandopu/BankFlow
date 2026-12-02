package com.bankflow.app.data.dao

import androidx.room.*
import com.bankflow.app.data.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE referenceId = :refId LIMIT 1")
    suspend fun findByReferenceId(refId: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE fingerprint = :fingerprint LIMIT 1")
    suspend fun findByFingerprint(fingerprint: String): TransactionEntity?

    @Query("""
        SELECT * FROM transactions
        WHERE ABS(amount - :amount) < 0.01
          AND bankName = :bankName
          AND maskedAccount = :maskedAccount
          AND ABS(timestamp - :timestamp) <= :windowMs
        LIMIT 1
    """)
    suspend fun findFallbackDuplicate(
        amount: Double,
        bankName: String,
        maskedAccount: String,
        timestamp: Long,
        windowMs: Long = 600_000L
    ): TransactionEntity?

    @Query("""
        SELECT * FROM transactions
        WHERE isSelfTransfer = 0
          AND type != :type
          AND bankName != :bankName
          AND ABS(amount - :amount) < 0.01
          AND ABS(timestamp - :timestamp) <= 86400000
        LIMIT 1
    """)
    suspend fun findMatchingSelfTransferCounterpart(
        type: String,
        bankName: String,
        amount: Double,
        timestamp: Long
    ): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: TransactionEntity): Long

    @Update
    suspend fun update(entity: TransactionEntity)

    @Query("UPDATE transactions SET categoryId = :categoryId, status = 'CONFIRMED' WHERE id = :id")
    suspend fun confirmWithCategory(id: Long, categoryId: String)

    @Query("UPDATE transactions SET isSelfTransfer = 1, linkedTransferId = :partnerId, categoryId = 'cat_transfer' WHERE id = :id")
    suspend fun markSelfTransfer(id: Long, partnerId: Long)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun clearAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY isDefault DESC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY isDefault DESC, name ASC")
    suspend fun getAllNow(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id AND id != 'cat_other'")
    suspend fun deleteById(id: String)
}

@Dao
interface MerchantRuleDao {
    @Query("SELECT * FROM merchant_rules ORDER BY CASE WHEN source = 'USER_CORRECTION' THEN 0 ELSE 1 END, hitCount DESC")
    suspend fun getAllRules(): List<MerchantRuleEntity>

    @Query("SELECT * FROM merchant_rules WHERE normalizedMerchant = :merchant AND source = 'USER_CORRECTION' LIMIT 1")
    suspend fun findUserRule(merchant: String): MerchantRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: MerchantRuleEntity)
}

@Dao
interface BankAccountDao {
    @Query("SELECT * FROM bank_accounts ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<BankAccountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: BankAccountEntity)

    @Query("DELETE FROM bank_accounts")
    suspend fun clearAll()
}

@Dao
interface SmsRecordDao {
    @Query("SELECT * FROM sms_processing_records ORDER BY receivedAt DESC LIMIT 100")
    fun observeRecent(): Flow<List<SmsProcessingRecordEntity>>

    @Insert
    suspend fun insert(record: SmsProcessingRecordEntity)

    @Query("DELETE FROM sms_processing_records")
    suspend fun clearAll()
}
