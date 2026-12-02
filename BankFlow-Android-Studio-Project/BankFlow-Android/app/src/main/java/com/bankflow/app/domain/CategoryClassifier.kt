package com.bankflow.app.domain

import com.bankflow.app.data.entity.CategoryEntity
import com.bankflow.app.data.entity.MerchantRuleEntity
import java.util.Locale

data class SuggestionResult(
    val categoryId: String,
    val categoryName: String,
    val confidence: String
)

object CategoryClassifier {
    private val systemKeywords = mapOf(
        "SWIGGY" to "cat_food",
        "ZOMATO" to "cat_food",
        "AMAZON" to "cat_shopping",
        "FLIPKART" to "cat_shopping",
        "UBER" to "cat_travel",
        "OLA" to "cat_travel",
        "PETROL" to "cat_fuel",
        "HPCL" to "cat_fuel",
        "FUEL" to "cat_fuel",
        "BESCOM" to "cat_bills",
        "ELECTRICITY" to "cat_bills",
        "SALARY" to "cat_salary",
        "PAYROLL" to "cat_salary",
        "ATM CASH" to "cat_cash",
        "BLINKIT" to "cat_groceries",
        "BIGBASKET" to "cat_groceries",
        "ZERODHA" to "cat_investments",
        "NOBROKER" to "cat_rent",
        "EMI" to "cat_emi"
    )

    fun normalize(merchant: String): String =
        merchant.uppercase(Locale.US).replace(Regex("[^A-Z0-9\\s]"), " ").replace(Regex("\\s+"), " ").trim()

    fun suggest(
        merchantName: String,
        upiId: String?,
        type: String,
        paymentMethod: String,
        rules: List<MerchantRuleEntity>,
        categories: List<CategoryEntity>
    ): SuggestionResult {
        val catNames = categories.associate { it.id to it.name }
        val normalized = normalize(merchantName)

        // 1. User-learned local corrections take highest priority
        if (normalized.isNotBlank() && normalized != "UNKNOWN") {
            rules.firstOrNull {
                it.source == "USER_CORRECTION" &&
                    (normalized == it.normalizedMerchant || normalized.contains(it.normalizedMerchant))
            }?.let { rule ->
                return SuggestionResult(rule.categoryId, catNames[rule.categoryId] ?: "Other", "HIGH")
            }
        }

        // 2. Deterministic ATM withdrawal rule
        if (paymentMethod == "ATM") {
            return SuggestionResult("cat_cash", catNames["cat_cash"] ?: "Cash Withdrawal", "HIGH")
        }

        // 3. System keyword matching
        val haystack = normalize("$merchantName ${upiId.orEmpty()}")
        for ((keyword, catId) in systemKeywords) {
            if (catId == "cat_salary" && type != "CREDIT") continue
            if (haystack.contains(keyword)) {
                return SuggestionResult(catId, catNames[catId] ?: "Other", "HIGH")
            }
        }

        // 4. Safe fallback without false confidence
        return SuggestionResult("cat_other", catNames["cat_other"] ?: "Other", "LOW")
    }
}
