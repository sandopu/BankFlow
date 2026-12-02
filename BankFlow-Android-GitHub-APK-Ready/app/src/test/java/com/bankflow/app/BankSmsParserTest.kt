package com.bankflow.app

import com.bankflow.app.data.db.BankFlowDatabase
import com.bankflow.app.domain.CategoryClassifier
import com.bankflow.app.sms.BankSmsParser
import com.bankflow.app.sms.SmsParseOutcome
import org.junit.Assert.*
import org.junit.Test

class BankSmsParserTest {
    private val defaultCats = BankFlowDatabase.defaultCategories()

    @Test
    fun parsesSbiUpiDebitAndSuggestsFood() {
        val sms = "Dear UPI user A/C X9034 debited by Rs 485.50 on 01Dec26 transfer to ZOMATO zomato@hdfcbank Ref No 434510293847. Avl Bal Rs 67934.50 -SBI"
        val res = BankSmsParser.parse("AD-SBIINB", sms, 1733040000000L)
        assertTrue(res is SmsParseOutcome.Parsed)
        val parsed = res as SmsParseOutcome.Parsed
        assertEquals("State Bank of India", parsed.bankName)
        assertEquals("XXXX9034", parsed.maskedAccount)
        assertEquals(485.50, parsed.amount, 0.01)
        assertEquals("DEBIT", parsed.type)
        assertEquals("UPI", parsed.paymentMethod)
        assertEquals("434510293847", parsed.referenceId)

        val suggestion = CategoryClassifier.suggest(parsed.merchantName, parsed.upiId, parsed.type, parsed.paymentMethod, emptyList(), defaultCats)
        assertEquals("cat_food", suggestion.categoryId)
    }

    @Test
    fun ignoresOtpMessagesEvenWithCurrencyAmount() {
        val otp = "849201 is your One Time Password (OTP) for HDFC Bank transaction of Rs. 12,500.00. Do not share OTP with anyone."
        val res = BankSmsParser.parse("VK-HDFCBK", otp, 1733040000000L)
        assertTrue(res is SmsParseOutcome.Ignored)
        assertEquals("IGNORED_OTP", (res as SmsParseOutcome.Ignored).code)
    }

    @Test
    fun ignoresPromotionalOffers() {
        val promo = "Congratulations! Pre-approved ICICI Credit Card offer with Rs.5,000 cashback! Click here to apply now."
        val res = BankSmsParser.parse("AD-ICICIB", promo, 1733040000000L)
        assertTrue(res is SmsParseOutcome.Ignored)
        assertEquals("IGNORED_PROMO", (res as SmsParseOutcome.Ignored).code)
    }

    @Test
    fun parsesAxisAtmWithdrawal() {
        val sms = "INR 5,000.00 withdrawn at ATM using Axis Bank Debit Card ending 7750. Ref No AXISATM554433. Avl Bal: INR 14,410.00."
        val res = BankSmsParser.parse("AX-AXISBK", sms, 1733040000000L) as SmsParseOutcome.Parsed
        assertEquals("Axis Bank", res.bankName)
        assertEquals("ATM", res.paymentMethod)
        assertEquals(5000.0, res.amount, 0.01)
    }
}
