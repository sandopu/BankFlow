package com.bankflow.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.bankflow.app.data.dao.*
import com.bankflow.app.data.entity.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        TransactionEntity::class,
        BankAccountEntity::class,
        CategoryEntity::class,
        MerchantRuleEntity::class,
        SmsProcessingRecordEntity::class,
        UserPreferenceEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BankFlowDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun bankAccountDao(): BankAccountDao
    abstract fun smsRecordDao(): SmsRecordDao

    companion object {
        @Volatile private var INSTANCE: BankFlowDatabase? = null

        fun getInstance(context: Context): BankFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    BankFlowDatabase::class.java,
                    "bankflow_local.db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.categoryDao()?.upsertAll(defaultCategories())
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        fun defaultCategories(): List<CategoryEntity> = listOf(
            CategoryEntity("cat_food", "Food", "Utensils", "#D97706", true, "EXPENSE"),
            CategoryEntity("cat_shopping", "Shopping", "ShoppingBag", "#0284C7", true, "EXPENSE"),
            CategoryEntity("cat_travel", "Travel", "Car", "#0F766E", true, "EXPENSE"),
            CategoryEntity("cat_fuel", "Fuel", "Fuel", "#EA580C", true, "EXPENSE"),
            CategoryEntity("cat_rent", "Rent", "Home", "#4F46E5", true, "EXPENSE"),
            CategoryEntity("cat_bills", "Bills", "Zap", "#CA8A04", true, "EXPENSE"),
            CategoryEntity("cat_entertainment", "Entertainment", "Film", "#DB2777", true, "EXPENSE"),
            CategoryEntity("cat_healthcare", "Healthcare", "HeartPulse", "#DC2626", true, "EXPENSE"),
            CategoryEntity("cat_education", "Education", "GraduationCap", "#2563EB", true, "EXPENSE"),
            CategoryEntity("cat_groceries", "Groceries", "ShoppingCart", "#16A34A", true, "EXPENSE"),
            CategoryEntity("cat_salary", "Salary", "Briefcase", "#15803D", true, "INCOME"),
            CategoryEntity("cat_business", "Business Income", "TrendingUp", "#059669", true, "INCOME"),
            CategoryEntity("cat_transfer", "Bank Transfer", "ArrowLeftRight", "#0369A1", true, "TRANSFER"),
            CategoryEntity("cat_cash", "Cash Withdrawal", "Banknote", "#7C3AED", true, "EXPENSE"),
            CategoryEntity("cat_investments", "Investments", "Landmark", "#0D9488", true, "BOTH"),
            CategoryEntity("cat_emi", "EMI", "CalendarClock", "#B91C1C", true, "EXPENSE"),
            CategoryEntity("cat_personal", "Personal", "User", "#475569", true, "BOTH"),
            CategoryEntity("cat_other", "Other", "Tag", "#64748B", true, "BOTH")
        )
    }
}
