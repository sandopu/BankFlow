package com.bankflow.app.sms

import java.util.Locale

sealed class SmsParseOutcome {
    data class Parsed(
        val referenceId: String?,
        val fingerprint: String,
        val bankName: String,
        val maskedAccount: String,
        val amount: Double,
        val type: String,
        val paymentMethod: String,
        val upiId: String?,
        val senderName: String,
        val merchantName: String,
        val availableBalance: Double?,
        val sanitizedSms: String
    ) : SmsParseOutcome()

    data class Ignored(val code: String, val reason: String, val redactedSms: String) : SmsParseOutcome()
}

object BankSmsParser {
    private val otpRegex = Regex(
        "\\b(otp|one[\\s-]?time[\\s-]?password|verification\\s+code|do\\s+not\\s+share|mpin|tpin|cvv)\\b",
        RegexOption.IGNORE_CASE
    )
    private val promoRegex = Regex(
        "\\b(pre[\\s-]?approved|apply\\s+now|click\\s+here|instant\\s+loan|cashback\\s+offer|congratulations|unsubscribe|t&c\\s+apply)\\b",
        RegexOption.IGNORE_CASE
    )
    private val debitRegex = Regex(
        "\\b(debited|spent|withdrawn|paid|sent|transferred|deducted|auto[\\s-]?debit|charged|amt\\s+sent)\\b",
        RegexOption.IGNORE_CASE
    )
    private val creditRegex = Regex(
        "\\b(credited|received|deposited|refund(?:ed)?|reversed)\\b",
        RegexOption.IGNORE_CASE
    )
    private val amountRegex = Regex("(?:rs\\.?|inr|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)
    private val balanceRegex = Regex(
        "\\b(?:avl\\.?\\s*bal(?:ance)?|avail\\.?\\s*bal(?:ance)?|avl\\.?\\s*limit|bal(?:ance)?)\\s*(?:is|:|-)?\\s*(?:rs\\.?|inr|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        RegexOption.IGNORE_CASE
    )
    private val accountRegex = Regex(
        "\\b(?:a/c|ac|acct|account|card)\\s*(?:no\\.?)?\\s*(?:xx+|x+|\\*+|ending\\s+)?(\\d{3,4})\\b",
        RegexOption.IGNORE_CASE
    )
    private val refRegex = Regex(
        "\\b(?:ref(?:\\s*no\\.?)?|utr(?:\\s*no\\.?)?|rrn|txn(?:\\s*id)?)[:.\\s#-]*([A-Z0-9]{6,22})\\b",
        RegexOption.IGNORE_CASE
    )
    private val upiRegex = Regex("\\b([a-zA-Z0-9._-]{2,}@[a-zA-Z]{3,})\\b")

    private val bankMap = listOf(
        "State Bank of India" to Regex("SBI|STATE\\s+BANK", RegexOption.IGNORE_CASE),
        "HDFC Bank" to Regex("HDFC", RegexOption.IGNORE_CASE),
        "ICICI Bank" to Regex("ICICI", RegexOption.IGNORE_CASE),
        "Axis Bank" to Regex("AXIS", RegexOption.IGNORE_CASE),
        "Canara Bank" to Regex("CANBNK|CANARA", RegexOption.IGNORE_CASE),
        "Kotak Mahindra Bank" to Regex("KOTAK", RegexOption.IGNORE_CASE),
        "Punjab National Bank" to Regex("PNB|PUNJAB\\s+NATIONAL", RegexOption.IGNORE_CASE),
        "IDFC FIRST Bank" to Regex("IDFC", RegexOption.IGNORE_CASE),
        "Yes Bank" to Regex("YESBNK|YES\\s+BANK", RegexOption.IGNORE_CASE),
        "IndusInd Bank" to Regex("INDUS", RegexOption.IGNORE_CASE)
    )

    fun parse(sender: String, body: String, timestampMs: Long): SmsParseOutcome {
        if (otpRegex.containsMatchIn(body)) {
            return SmsParseOutcome.Ignored(
                "IGNORED_OTP",
                "Filtered OTP / security verification SMS",
                "[REDACTED OTP MESSAGE]"
            )
        }
        if (promoRegex.containsMatchIn(body)) {
            return SmsParseOutcome.Ignored("IGNORED_PROMO", "Filtered promotional SMS", sanitize(body))
        }

        val hasDebit = debitRegex.containsMatchIn(body)
        val hasCredit = creditRegex.containsMatchIn(body)
        val balStart = balanceRegex.find(body)?.range?.first ?: body.length
        val primaryChunk = if (balStart > 10) body.substring(0, balStart) else body
        val amountStr = (amountRegex.find(primaryChunk) ?: amountRegex.find(body))?.groupValues?.get(1)
        val amount = amountStr?.replace(",", "")?.toDoubleOrNull()

        if ((!hasDebit && !hasCredit) || amount == null || amount <= 0.0) {
            return SmsParseOutcome.Ignored("IGNORED_NON_FINANCIAL", "Not a transaction SMS", sanitize(body))
        }

        val type = when {
            hasCredit && !hasDebit -> "CREDIT"
            hasDebit && !hasCredit -> "DEBIT"
            else -> if ((creditRegex.find(body)?.range?.first ?: Int.MAX_VALUE) < (debitRegex.find(body)?.range?.first ?: Int.MAX_VALUE)) "CREDIT" else "DEBIT"
        }

        val bankName = bankMap.firstOrNull { (_, rx) -> rx.containsMatchIn(sender) || rx.containsMatchIn(body) }?.first ?: "Unknown"
        val maskedAccount = accountRegex.find(body)?.groupValues?.get(1)?.let { "XXXX$it" } ?: "Unknown"
        val referenceId = refRegex.find(body)?.groupValues?.get(1)?.takeUnless { it.uppercase(Locale.US) in setOf("NO", "ID", "IS") }
        val upiId = upiRegex.find(body)?.groupValues?.get(1)?.lowercase(Locale.US)
        val availableBalance = balanceRegex.find(body)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
        val method = detectPaymentMethod(body, upiId)
        val merchantName = extractMerchant(body, type, method, upiId)
        val senderName = if (type == "CREDIT") merchantName else "$bankName $maskedAccount".trim()

        val dayBucket = timestampMs / 86_400_000L
        val fingerprint = "$type|%.2f|%s|%s|%s|%d".format(
            Locale.US,
            amount,
            bankName.lowercase(Locale.US),
            maskedAccount.lowercase(Locale.US),
            merchantName.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "").take(20),
            dayBucket
        )

        return SmsParseOutcome.Parsed(
            referenceId = referenceId,
            fingerprint = fingerprint,
            bankName = bankName,
            maskedAccount = maskedAccount,
            amount = amount,
            type = type,
            paymentMethod = method,
            upiId = upiId,
            senderName = senderName,
            merchantName = merchantName,
            availableBalance = availableBalance,
            sanitizedSms = sanitize(body)
        )
    }

    private fun detectPaymentMethod(body: String, upiId: String?): String = when {
        Regex("\\b(atm|cash\\s+withdr)", RegexOption.IGNORE_CASE).containsMatchIn(body) -> "ATM"
        Regex("\\bcredit\\s+card\\b", RegexOption.IGNORE_CASE).containsMatchIn(body) -> "CREDIT_CARD"
        Regex("\\bdebit\\s+card\\b", RegexOption.IGNORE_CASE).containsMatchIn(body) -> "DEBIT_CARD"
        Regex("\\bauto[\\s-]?debit|nach|mandate\\b", RegexOption.IGNORE_CASE).containsMatchIn(body) -> "AUTO_DEBIT"
        upiId != null || Regex("\\bupi\\b", RegexOption.IGNORE_CASE).containsMatchIn(body) -> "UPI"
        Regex("\\bimps\\b", RegexOption.IGNORE_CASE).containsMatchIn(body) -> "IMPS"
        Regex("\\bneft\\b", RegexOption.IGNORE_CASE).containsMatchIn(body) -> "NEFT"
        Regex("\\brtgs\\b", RegexOption.IGNORE_CASE).containsMatchIn(body) -> "RTGS"
        else -> "UNKNOWN"
    }

    private fun extractMerchant(body: String, type: String, method: String, upiId: String?): String {
        if (method == "ATM") return "ATM CASH WITHDRAWAL"
        val rx = if (type == "CREDIT") {
            Regex("\\b(?:from|by)\\s+([A-Za-z0-9][A-Za-z0-9\\s&.'/-]{2,40}?)(?=\\s+(?:via|ref|utr|on|avl|bal)|\\.|,|$)", RegexOption.IGNORE_CASE)
        } else {
            Regex("\\b(?:transfer\\s+to|paid\\s+to|to|at|towards)\\s+([A-Za-z0-9][A-Za-z0-9\\s&.'/-]{2,40}?)(?=\\s+(?:[a-z0-9._-]+@|via|ref|utr|on|avl|bal)|\\.|,|$)", RegexOption.IGNORE_CASE)
        }
        val match = rx.find(body)?.groupValues?.get(1)?.trim()
        if (!match.isNullOrBlank() && match.length >= 2) return match.take(48)
        if (!upiId.isNullOrBlank()) return upiId.substringBefore("@").replace(Regex("[._-]+"), " ").uppercase(Locale.US)
        return "Unknown"
    }

    fun sanitize(raw: String): String =
        raw.replace(Regex("\\b(cvv|pin|mpin|tpin)[:\\s-]*\\d{3,6}\\b", RegexOption.IGNORE_CASE), "$1: ***")
}
