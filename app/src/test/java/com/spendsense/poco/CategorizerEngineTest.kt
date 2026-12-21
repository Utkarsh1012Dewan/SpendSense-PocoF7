package com.spendsense.poco

import com.spendsense.poco.domain.parser.CategorizerEngine
import com.spendsense.poco.domain.parser.RuleCandidate
import com.spendsense.poco.domain.parser.RuleMatchType
import com.spendsense.poco.domain.parser.SmsExpenseParser
import com.spendsense.poco.domain.parser.SystemCategoryIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategorizerEngineTest {

    @Test
    fun steamAndPlaystationGoToVideoGaming() {
        val steam = SmsExpenseParser.parse(
            "Alert: You've spent Rs.1,299.00 on HDFC Bank Card x4821 at STEAM GAMES on 21-12-2026.",
            "AX-HDFCBK"
        )!!
        val steamRes = CategorizerEngine.categorize(steam, emptyList())
        assertEquals(SystemCategoryIds.GAMING, steamRes.categoryId)

        val steamPowered = SmsExpenseParser.parse(
            "INR 549.00 spent on Axis Bank Credit Card no. XX3344 at STEAMPOWERED.COM on 21-12-2026.",
            "AD-AXISBK"
        )!!
        assertEquals(SystemCategoryIds.GAMING, CategorizerEngine.categorize(steamPowered, emptyList()).categoryId)

        val psn = SmsExpenseParser.parse(
            "Rs.1,099.00 has been deducted from your OneCard ending 4455 for transaction at PLAYSTATION NETWORK.",
            "VM-ONECARD"
        )!!
        assertEquals(SystemCategoryIds.GAMING, CategorizerEngine.categorize(psn, emptyList()).categoryId)
    }

    @Test
    fun steamerWordDoesNotFalselyMatchGaming() {
        val parsed = SmsExpenseParser.parse(
            "INR 899.00 spent on ICICI Bank Card XX9012 on 21-Dec-26 at STEAMER APPLIANCES.",
            "JD-ICICIB"
        )!!
        val res = CategorizerEngine.categorize(parsed, emptyList())
        assertEquals(SystemCategoryIds.UNKNOWN, res.categoryId)
    }

    @Test
    fun specificGroceryPhraseBeatsGenericFoodOrShopping() {
        val instamart = SmsExpenseParser.parse(
            "Rs.612.00 debited from a/c **4821 to VPA swiggyinstamart@icici (UPI Ref No 635577112233).",
            "VK-HDFCBK"
        )!!
        assertEquals(SystemCategoryIds.GROCERIES, CategorizerEngine.categorize(instamart, emptyList()).categoryId)

        val swiggyFood = SmsExpenseParser.parse(
            "Rs.485.00 debited from a/c **4821 to VPA swiggy@icici (UPI Ref No 635511220001).",
            "VK-HDFCBK"
        )!!
        assertEquals(SystemCategoryIds.FOOD, CategorizerEngine.categorize(swiggyFood, emptyList()).categoryId)

        val amazonFresh = SmsExpenseParser.parse(
            "INR 799.00 spent on ICICI Bank Card XX9012 at AMAZON FRESH on 21-Dec-26.",
            "JD-ICICIB"
        )!!
        assertEquals(SystemCategoryIds.GROCERIES, CategorizerEngine.categorize(amazonFresh, emptyList()).categoryId)

        val amazon = SmsExpenseParser.parse(
            "INR 1,999.00 spent on ICICI Bank Card XX9012 at AMAZON on 21-Dec-26.",
            "JD-ICICIB"
        )!!
        assertEquals(SystemCategoryIds.SHOPPING, CategorizerEngine.categorize(amazon, emptyList()).categoryId)
    }

    @Test
    fun healthAndTransportCategorizeCorrectly() {
        val apollo = SmsExpenseParser.parse(
            "Dear UPI user A/C X8901 debited by 420.00 on date 21Dec26 trf to APOLLO PHARMACY Refno 635511220004",
            "VK-SBIUPI"
        )!!
        assertEquals(SystemCategoryIds.HEALTH, CategorizerEngine.categorize(apollo, emptyList()).categoryId)

        val uber = SmsExpenseParser.parse(
            "Paid Rs.680.00 to uber@okaxis using Kotak Bank A/c XX7788. UPI Ref: 635511220006.",
            "VM-KOTAKB"
        )!!
        assertEquals(SystemCategoryIds.TRANSPORT, CategorizerEngine.categorize(uber, emptyList()).categoryId)
    }

    @Test
    fun unrecognizedUpiRoutesToUnknownThenLearnedRuleAutoCategorizesFuturePayments() {
        val first = SmsExpenseParser.parse(
            "Sent Rs.340.00 from HDFC Bank A/C *4821 To sharmakirans@okaxis On 21/12/26 Ref 635511220002",
            "VK-HDFCBK"
        )
        assertNotNull(first)
        val initialResult = CategorizerEngine.categorize(first!!, emptyList())
        assertEquals(SystemCategoryIds.UNKNOWN, initialResult.categoryId)
        assertFalse(initialResult.isLearnedRule)

        // User manually assigns sharmakirans@okaxis -> Groceries as "Sharma Kirana Store"
        val learnedRule = RuleCandidate(
            id = 1L,
            matchType = RuleMatchType.EXACT_ADDRESS,
            pattern = "sharmakirans@okaxis",
            merchantAlias = "Sharma Kirana Store",
            categoryId = SystemCategoryIds.GROCERIES,
            isEnabled = true
        )

        // Next payment to same address is automatically categorized!
        val next = SmsExpenseParser.parse(
            "Sent Rs.125.00 from HDFC Bank A/C *4821 To sharmakirans@okaxis On 22/12/26 Ref 635511229999",
            "VK-HDFCBK"
        )!!
        val nextResult = CategorizerEngine.categorize(next, listOf(learnedRule))
        assertEquals(SystemCategoryIds.GROCERIES, nextResult.categoryId)
        assertEquals("Sharma Kirana Store", nextResult.displayMerchant)
        assertTrue(nextResult.isLearnedRule)
        assertEquals(1L, nextResult.matchedRuleId)
    }

    @Test
    fun userLearnedRuleOverridesBuiltInDictionary() {
        val parsed = SmsExpenseParser.parse(
            "INR 1,500.00 spent on ICICI Bank Card XX9012 at AMAZON on 21-Dec-26.",
            "JD-ICICIB"
        )!!
        val overrideRule = RuleCandidate(
            id = 7L,
            matchType = RuleMatchType.EXACT_ADDRESS,
            pattern = "amazon",
            merchantAlias = "Work Supplies (Amazon)",
            categoryId = SystemCategoryIds.EDUCATION,
            isEnabled = true
        )
        val result = CategorizerEngine.categorize(parsed, listOf(overrideRule))
        assertEquals(SystemCategoryIds.EDUCATION, result.categoryId)
        assertEquals("Work Supplies (Amazon)", result.displayMerchant)
        assertTrue(result.isLearnedRule)
    }
}
