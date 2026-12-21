package com.spendsense.poco

import com.spendsense.poco.domain.parser.PaymentMethod
import com.spendsense.poco.domain.parser.SmsExpenseParser
import com.spendsense.poco.domain.parser.TransactionType
import com.spendsense.poco.domain.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SmsExpenseParserTest {

    @Test
    fun parsesHdfcUpiDebitWithVpa() {
        val sms = "Sent Rs.450.00 From HDFC Bank A/C *1234 To sharmakirans@okaxis On 21/12/26 Ref 635512345678"
        val parsed = SmsExpenseParser.parse(sms, "VK-HDFCBK", 1_766_300_000_000L)
        assertNotNull(parsed)
        assertEquals(450.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.DEBIT, parsed.type)
        assertEquals("sharmakirans@okaxis", parsed.payeeAddress)
        assertEquals(PaymentMethod.UPI, parsed.paymentMethod)
        assertEquals("635512345678", parsed.referenceId)
        assertEquals("HDFC XX1234", parsed.accountHint)
    }

    @Test
    fun parsesHdfcCardSteamWithoutConfusingLimit() {
        val sms = "Alert: You've spent Rs.1,299.50 on HDFC Bank Card x4821 at STEAM GAMES on 21-12-2026 14:22:10. Avl limit Rs.45,000.00"
        val parsed = SmsExpenseParser.parse(sms, "AX-HDFCBK", 1_766_300_000_000L)
        assertNotNull(parsed)
        assertEquals(1299.50, parsed!!.amount, 0.001)
        assertEquals(TransactionType.DEBIT, parsed.type)
        assertEquals("Steam Games", parsed.merchant)
        assertEquals("steam games", parsed.payeeAddress)
        assertEquals("HDFC XX4821", parsed.accountHint)
    }

    @Test
    fun parsesHdfcAccountDebitAndExtractsBalance() {
        val sms = "Rs.1,250.50 debited from a/c **1234 on 21-12-26 to VPA swiggy@icici (UPI Ref No 635511223344). Avl Bal Rs.18,340.20"
        val parsed = SmsExpenseParser.parse(sms, "VK-HDFCBK", 1_766_300_000_000L)
        assertNotNull(parsed)
        assertEquals(1250.50, parsed!!.amount, 0.001)
        assertEquals("swiggy@icici", parsed.payeeAddress)
        assertEquals(18340.20, parsed.balanceAfter!!, 0.001)
        assertEquals(PaymentMethod.UPI, parsed.paymentMethod)
    }

    @Test
    fun parsesIciciUpiDebitWherePayeeIsCredited() {
        val sms = "ICICI Bank Acct XX567 debited for Rs 320.00 on 21-Dec-26; ZOMATO credited. UPI:635599887766."
        val parsed = SmsExpenseParser.parse(sms, "JD-ICICIB", 1_766_300_000_000L)
        assertNotNull(parsed)
        assertEquals(TransactionType.DEBIT, parsed!!.type)
        assertEquals(320.0, parsed.amount, 0.001)
        assertEquals("Zomato", parsed.merchant)
        assertEquals("635599887766", parsed.referenceId)
    }

    @Test
    fun parsesSbiUpiDebitWithoutCurrencySymbol() {
        val sms = "Dear UPI user A/C X8901 debited by 180.00 on date 21Dec26 trf to APOLLO PHARMACY Refno 635500112233. If not u? call 1800"
        val parsed = SmsExpenseParser.parse(sms, "VK-SBIUPI", 1_766_300_000_000L)
        assertNotNull(parsed)
        assertEquals(180.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.DEBIT, parsed.type)
        assertEquals("Apollo Pharmacy", parsed.merchant)
        assertEquals("635500112233", parsed.referenceId)
    }

    @Test
    fun parsesAtmWithdrawal() {
        val sms = "Your A/C XXXXX123456 is debited by Rs.2,500.00 on 21-12-26 by ATM WDL. Avl Bal Rs.12,400.00"
        val parsed = SmsExpenseParser.parse(sms, "VM-SBIBNK", 1_766_300_000_000L)
        assertNotNull(parsed)
        assertEquals(2500.0, parsed!!.amount, 0.001)
        assertEquals(PaymentMethod.ATM, parsed.paymentMethod)
        assertEquals("ATM Cash Withdrawal", parsed.merchant)
    }

    @Test
    fun parsesCreditsAndRefunds() {
        val salary = "Your A/c XX1234 is credited with Rs.65,000.00 on 01-12-26 by NEFT-ACME TECHNOLOGIES. Avl Bal Rs.85,000.00"
        val p1 = SmsExpenseParser.parse(salary, "VK-HDFCBK", 1_766_300_000_000L)
        assertNotNull(p1)
        assertEquals(TransactionType.CREDIT, p1!!.type)
        assertEquals(65000.0, p1.amount, 0.001)

        val refund = "Refund of Rs.499.00 from SWIGGY has been credited to your HDFC Bank Card XX4821."
        val p2 = SmsExpenseParser.parse(refund, "AX-HDFCBK", 1_766_300_000_000L)
        assertNotNull(p2)
        assertEquals(TransactionType.CREDIT, p2!!.type)
        assertEquals(499.0, p2.amount, 0.001)
    }

    @Test
    fun parsesAxisOneCardAndIdfc() {
        val axis = "INR 549.00 spent on Axis Bank Credit Card no. XX3344 at STEAMPOWERED.COM on 21-12-2026. Avl lmt: INR 92000."
        val p1 = SmsExpenseParser.parse(axis, "AD-AXISBK", 1_766_300_000_000L)
        assertNotNull(p1)
        assertEquals(549.0, p1!!.amount, 0.001)
        assertEquals(PaymentMethod.CREDIT_CARD, p1.paymentMethod)

        val oneCard = "Rs.1,099.00 has been deducted from your OneCard ending 4455 for transaction at PLAYSTATION NETWORK."
        val p2 = SmsExpenseParser.parse(oneCard, "VM-ONECARD", 1_766_300_000_000L)
        assertNotNull(p2)
        assertEquals(1099.0, p2!!.amount, 0.001)
        assertEquals("Playstation Network", p2.merchant)
    }

    @Test
    fun ignoresOtpFailedPromoReminderAndPersonalMessages() {
        val ignoredSamples = listOf(
            "Your OTP for HDFC Bank txn of Rs.1,500.00 at AMAZON is 482910. Valid for 5 mins. Do not share.",
            "Your transaction of Rs.999.00 at STEAM failed due to insufficient funds.",
            "Reminder: Your Axis Bank Credit Card bill of Rs.12,450.00 is due on 05-Jan-27.",
            "Get flat Rs.500 cashback on Swiggy orders above Rs.999! Use code SAVE500.",
            "You have received a collect request of Rs.500.00 from xyz@ybl.",
            "Your available balance in A/c XX1234 is Rs.14,250.00.",
            "Your order worth Rs.1,299.00 from Amazon has been shipped.",
            "Hey bro send me 500 rs for dinner tonight"
        )
        for (sample in ignoredSamples) {
            assertNull("Expected message to be ignored: $sample", SmsExpenseParser.parse(sample, "SENDER", 1_766_300_000_000L))
        }
    }

    @Test
    fun deduplicatesIdenticalUpiRefAcrossTimestamps() {
        val msg1 = "Sent Rs.450.00 from HDFC Bank A/C *1234 To sharmakirans@okaxis On 21/12/26 Ref 635512345678"
        val msg2 = "Rs.450.00 debited from a/c **1234 to VPA sharmakirans@okaxis (UPI Ref No 635512345678)"
        val p1 = SmsExpenseParser.parse(msg1, "VK-HDFCBK", 1_766_300_000_000L)
        val p2 = SmsExpenseParser.parse(msg2, "VK-HDFCBK", 1_766_300_900_000L)
        assertNotNull(p1)
        assertNotNull(p2)
        assertEquals(p1!!.dedupeKey, p2!!.dedupeKey)
    }

    @Test
    fun formatsIndianRupeesProperly() {
        assertEquals("₹1,24,500", Formatters.formatInr(124500.0))
        assertEquals("₹499.50", Formatters.formatInr(499.5))
        assertEquals("₹75", Formatters.formatInr(75.0))
        assertEquals("₹0", Formatters.formatInr(Double.NaN))
        assertEquals("₹0", Formatters.formatInr(Double.POSITIVE_INFINITY))
        assertEquals("₹1,25,00,000", Formatters.formatInr(12_500_000.0))
        assertEquals("+₹65,000", Formatters.formatInr(65000.0, showSign = true, isCredit = true))
        assertEquals("-₹1,299", Formatters.formatInr(1299.0, showSign = true, isCredit = false))
    }

    @Test
    fun handlesAndroid16RedactionAndZeroAmountsAndLargeSpamSafely() {
        // Android 16 sensitive notification redaction
        assertNull(SmsExpenseParser.parse("Sensitive notification content hidden", "Google Messages", 1L))
        // Zero amount / malformed
        assertNull(SmsExpenseParser.parse("Rs.0.00 debited from HDFC A/c XX1234", "VK-HDFCBK", 1L))
        assertNull(SmsExpenseParser.parse("Rs.abc debited from HDFC A/c XX1234", "VK-HDFCBK", 1L))
        // Empty / short / personal chat rejected by fast pre-filter
        assertEquals(false, SmsExpenseParser.mightBeFinancialMessage(""))
        assertEquals(false, SmsExpenseParser.mightBeFinancialMessage("Ok see you at dinner"))
        assertEquals(false, SmsExpenseParser.mightBeFinancialMessage("Call me at 9876543210"))
        // Huge 50KB malformed spam payload capped safely without ReDoS or OOM
        val giantSpam = "debited Rs.100 " + "a ".repeat(25_000)
        assertNull(SmsExpenseParser.parse(giantSpam, "SPAMMER", 1L))
    }

    @Test
    fun handlesUnicodeRupeeAndMultilineSms() {
        val sms = "Sent ₹1,450.75\r\nFrom HDFC Bank A/C *9012\nTo blinkit.pay@icici\nRef 635544556677"
        val parsed = SmsExpenseParser.parse(sms, "VK-HDFCBK", 1_766_300_000_000L)
        assertNotNull(parsed)
        assertEquals(1450.75, parsed!!.amount, 0.001)
        assertEquals("blinkit.pay@icici", parsed.payeeAddress)
        assertEquals(PaymentMethod.UPI, parsed.paymentMethod)
    }

    @Test
    fun parsesTwoThousandMessagesRapidly() {
        val samples = listOf(
            "Alert: You've spent Rs.1,299.00 on HDFC Bank Card x4821 at STEAM GAMES on 21-12-2026.",
            "Hey bro reached home safely, call me later tonight!",
            "Your OTP for HDFC Bank txn of Rs.1,500.00 at AMAZON is 482910. Do not share.",
            "Sent Rs.340.00 from HDFC Bank A/C *4821 To sharmakirans@okaxis On 21/12/26 Ref 635512345678"
        )
        val startNs = System.nanoTime()
        var parsedCount = 0
        repeat(500) { i ->
            for (s in samples) {
                if (SmsExpenseParser.parse(s, "SENDER", 1_766_300_000_000L + i) != null) {
                    parsedCount++
                }
            }
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertEquals(1000, parsedCount)
        assert(elapsedMs < 2000L) { "Parser took too long: ${elapsedMs}ms" }
    }
}
