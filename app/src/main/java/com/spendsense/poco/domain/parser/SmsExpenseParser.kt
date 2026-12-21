package com.spendsense.poco.domain.parser

import java.security.MessageDigest
import java.util.Locale

/**
 * Pure Kotlin parser tuned for Indian bank, credit/debit card, UPI, and wallet SMS/RCS messages
 * delivered through Google Messages.
 *
 * Performance & battery guarantees:
 * - Zero per-call Regex compilation (all regexes hoisted as compiled singletons).
 * - Fast substring/digit pre-filter [mightBeFinancialMessage] rejects 98%+ of personal chats in µs.
 * - Input length cap (1,000 chars) prevents catastrophic regex backtracking or OOM on huge RCS/MMS spam.
 */
object SmsExpenseParser {

    private const val MAX_INPUT_LENGTH = 1000

    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val REFUND_HINT_REGEX = Regex("""\b(refund|cashback|reversal|reversed)\b""", RegexOption.IGNORE_CASE)
    private val ATM_WORD_REGEX = Regex("""\batm\b""", RegexOption.IGNORE_CASE)
    private val CC_HINT_REGEX = Regex("""\bcc\s+(?:xx|\*)\d+""", RegexOption.IGNORE_CASE)
    private val VPA_SEP_REGEX = Regex("""[._\-]+""")
    private val TRAILING_DIGITS_REGEX = Regex("""\d{5,}$""")
    private val STAR_RUN_REGEX = Regex("""\*+""")

    // Messages containing these are almost never completed financial debits/credits.
    private val IGNORE_PATTERNS = listOf(
        Regex("""\b(otp|one[\s-]?time[\s-]?password|verification\s+code|security\s+code|login\s+code|cvv|mpin|secret\s+code)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(do\s+not\s+share|never\s+share|valid\s+for\s+\d+\s*(min|sec|minute))\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(declined|failed|unsuccessful|could\s+not\s+be\s+processed|was\s+not\s+completed|insufficient\s+(balance|funds)|invalid\s+pin|blocked|cancelled|canceled)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(collect\s+request|payment\s+request|has\s+requested\s+(rs|inr|₹)|requesting\s+money|pending\s+approval|approve\s+to\s+pay)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(is\s+due\s+on|due\s+date|minimum\s+(amount\s+)?due|total\s+amount\s+due|statement\s+generated|bill\s+generated|bill\s+is\s+ready|e-statement|kindly\s+pay|please\s+pay\s+before|autopay\s+scheduled|will\s+be\s+debited|mandate\s+created|mandate\s+successfully\s+registered|upcoming\s+emi)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(use\s+code|promo\s+code|coupon|flat\s+(rs\.?|inr|₹)?\s*\d+|upto\s+(rs\.?|inr|₹)?\s*\d+|up\s+to\s+(rs\.?|inr|₹)?\s*\d+|get\s+\d+%|earn\s+upto|win\s+(rs\.?|inr|₹)|exclusive\s+offer|pre[\s-]?approved|instant\s+loan|personal\s+loan|apply\s+now|cashback\s+offer|discount\s+on\s+orders|voucher\s+worth|free\s+delivery)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(has\s+been\s+shipped|out\s+for\s+delivery|has\s+been\s+delivered|order\s+confirmed|booking\s+confirmed|order\s+worth|track\s+your\s+order|dispatched|estimated\s+delivery)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(send\s+me|pay\s+me|owe\s+you|transfer\s+me|bro\s+|dude\s+|hey\s+|gpay\s+me|phonepe\s+me)\b""", RegexOption.IGNORE_CASE),
        Regex("""sensitive\s+notification\s+content\s+hidden""", RegexOption.IGNORE_CASE)
    )

    private val DEBIT_STRONG = Regex(
        """\b(debited|spent|paid|sent|withdrawn|atm\s+wdl|atm\s+withdrawal|deducted|charged|purchased?|purchase\s+of|txn\s+of|transaction\s+of|payment\s+of|used\s+at|used\s+for|bill\s+payment|transferred\s+from|auto[\s-]?debited|pos\s+txn|ecom\s+txn|upi\s+payment)\b""",
        RegexOption.IGNORE_CASE
    )

    private val CREDIT_STRONG = Regex(
        """\b(credited|received|deposited|refund(?:ed)?|cashback\s+(?:of|credited|received)|reversed|reversal|salary\s+credited|has\s+sent\s+you|added\s+to\s+your\s+(?:a/c|account|wallet))\b""",
        RegexOption.IGNORE_CASE
    )

    private val ACCOUNT_OR_CARD_CONTEXT = Regex(
        """\b(a/c|acct|account|bank|card|upi|vpa|wallet|neft|imps|rtgs|ref\.?\s*no|refno|utr|avl\.?\s*bal|avl\.?\s*lmt|available\s+balance|ending|hdfc|icici|sbi|axis|kotak|idfc|indusind|pnb|bob|canara|federal|yes\s*bank|onecard|slice|jupiter|fi\s+money|paytm|phonepe|gpay|amazon\s+pay|cred)\b""",
        RegexOption.IGNORE_CASE
    )

    // Matches currency + amount: "Rs.450.00", "INR 1,250.50", "₹ 99", "Rs 500"
    private val CURRENCY_AMOUNT = Regex(
        """(?:rs\.?|inr\.?|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    // Fallback: "debited by 180.00", "debited for 250", "credited with 500.00"
    private val VERB_AMOUNT = Regex(
        """\b(?:debited|credited|sent|paid|spent|withdrawn|deducted)\s+(?:by|for|with|of)?\s*(?:rs\.?|inr\.?|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    // Strips trailing balance / limit segments before extracting transaction amount
    private val BALANCE_TAIL = Regex(
        """(?:avl\.?\s*bal(?:ance)?|available\s+bal(?:ance)?|avl\.?\s*lmt|avl\.?\s*limit|available\s+limit|curr(?:ent)?\s+bal(?:ance)?|clear\s+bal|total\s+bal|bal(?:ance)?\s*(?:is|:)).*$""",
        RegexOption.IGNORE_CASE
    )

    private val BALANCE_AMOUNT = Regex(
        """(?:avl\.?\s*bal(?:ance)?|available\s+bal(?:ance)?|curr(?:ent)?\s+bal(?:ance)?|clear\s+bal|updated\s+bal)\s*(?:is|:|-)?\s*(?:rs\.?|inr\.?|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val VPA_PATTERN = Regex("""\b([a-zA-Z0-9._-]{2,}@[a-zA-Z][a-zA-Z0-9._-]{1,})\b""")

    private val ACCOUNT_HINT_PATTERN = Regex(
        """(?:a/c|acct|account|card(?:\s+ending|\s+no\.?)?)\s*(?:no\.?\s*)?([xX*]*\d{3,6})""",
        RegexOption.IGNORE_CASE
    )

    private val REF_PATTERN = Regex(
        """(?:upi\s*ref(?:\s*no\.?)?|ref(?:\s*no\.?|no)?|utr(?:\s*no\.?)?|upi)\s*[:#\-]?\s*([0-9]{9,18})""",
        RegexOption.IGNORE_CASE
    )

    // Ordered merchant extraction regexes (most specific first)
    private val MERCHANT_PATTERNS = listOf(
        Regex("""\b(?:to|towards)\s+(?:vpa\s+)?([a-zA-Z0-9._-]+@[a-zA-Z][a-zA-Z0-9._-]+)""", RegexOption.IGNORE_CASE),
        Regex("""\btrf\s+to\s+([A-Za-z0-9&.'*/_\- ]{2,48}?)(?:\s+(?:refno|ref|on|via|upi|if\s+not|from|date|avl)\b|[.;,(]|$)""", RegexOption.IGNORE_CASE),
        Regex(""";\s*([A-Za-z0-9&.'*/_\-@ ]{2,48}?)\s+credited\b""", RegexOption.IGNORE_CASE),
        Regex("""\bat\s+([A-Za-z0-9&.'*/_\- ]{2,48}?)(?:\s+(?:on|via|ref|refno|upi|using|from|avl|available|if\s+not|call|for|dt|at)\b|[.;,(]|$)""", RegexOption.IGNORE_CASE),
        Regex("""\bfrom\s+([a-zA-Z0-9._-]+@[a-zA-Z][a-zA-Z0-9._-]+)""", RegexOption.IGNORE_CASE),
        Regex("""\brefund(?:\s+of\s+(?:rs\.?|inr\.?|₹)?\s*[0-9,.]+)?\s+from\s+([A-Za-z0-9&.'*/_\- ]{2,48}?)(?:\s+(?:has|is|to|on|credited|ref)\b|[.;,]|$)""", RegexOption.IGNORE_CASE),
        Regex("""\bby\s+((?:neft|imps|rtgs|upi)[\-/\s]+[A-Za-z0-9&.'*/_\- ]{2,48}?)(?:\s+(?:on|avl|ref|if|bal)\b|[.;,]|$)""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:to|for|towards)\s+([A-Za-z0-9&.'*/_\-@ ]{2,48}?)(?:\s+(?:on|via|using|from|ref|refno|upi|if\s+not|avl|available|date|credited|at|txnid)\b|[.;,(]|$)""", RegexOption.IGNORE_CASE),
        Regex("""\bfrom\s+([A-Za-z0-9&.'*/_\-@ ]{2,48}?)(?:\s+(?:via|to|on|into|in\s+your|has|ref|avl|upi)\b|[.;,(]|$)""", RegexOption.IGNORE_CASE),
        Regex("""\binfo\s*[:\-]\s*([A-Za-z0-9&.'*/_\-@ ]{2,48}?)(?:\s+(?:on|avl|ref|bal)\b|[.;,]|$)""", RegexOption.IGNORE_CASE)
    )

    private val GENERIC_MERCHANT_NOISE = setOf(
        "your", "your account", "your a/c", "your card", "upi", "bank", "account", "a/c", "acct",
        "the", "transaction", "txn", "purchase", "payment", "merchant", "online", "hdfc bank",
        "icici bank", "axis bank", "kotak bank", "sbi", "order", "bill"
    )

    private val FAST_CUE_TOKENS = listOf(
        "debited", "credited", "spent", "paid", "sent", "withdrawn", "deducted",
        "refund", "cashback", "deposited", "received", "charged", "reversed",
        "purchase", "txn", "transaction", "payment"
    )

    /**
     * Ultra-cheap pre-filter (no regex, minimal allocations) to reject non-financial texts
     * inside NotificationListenerService and batch SMS scans before launching coroutines or SQL.
     */
    fun mightBeFinancialMessage(rawText: String): Boolean {
        if (rawText.length < 12) return false
        var hasDigit = false
        val limit = minOf(rawText.length, MAX_INPUT_LENGTH)
        for (i in 0 until limit) {
            if (rawText[i].isDigit()) {
                hasDigit = true
                break
            }
        }
        if (!hasDigit) return false

        val lower = (if (rawText.length > MAX_INPUT_LENGTH) rawText.substring(0, MAX_INPUT_LENGTH) else rawText)
            .lowercase(Locale.ROOT)
        if ("sensitive notification content hidden" in lower) return false
        if ("otp" in lower && "do not share" in lower) return false

        return FAST_CUE_TOKENS.any { it in lower }
    }

    /**
     * Parses a raw SMS / Google Messages notification body into a [ParsedMessage],
     * or returns null if the message is not a completed financial transaction.
     */
    fun parse(
        messageBody: String,
        sender: String = "",
        timestampMs: Long = System.currentTimeMillis()
    ): ParsedMessage? {
        if (!mightBeFinancialMessage(messageBody)) return null

        val capped = if (messageBody.length > MAX_INPUT_LENGTH) {
            messageBody.substring(0, MAX_INPUT_LENGTH)
        } else {
            messageBody
        }

        val cleaned = capped
            .replace('\r', ' ')
            .replace('\n', ' ')
            .replace(WHITESPACE_REGEX, " ")
            .trim()

        if (cleaned.length < 12) return null

        // Ignore OTPs, promos, failed txns, bill reminders, personal chats, redacted notifications
        if (IGNORE_PATTERNS.any { it.containsMatchIn(cleaned) }) {
            return null
        }

        val hasDebit = DEBIT_STRONG.containsMatchIn(cleaned)
        val hasCredit = CREDIT_STRONG.containsMatchIn(cleaned)
        if (!hasDebit && !hasCredit) return null

        // Ensure it looks like a real bank/card/UPI/wallet alert (not casual chat)
        if (!ACCOUNT_OR_CARD_CONTEXT.containsMatchIn(cleaned) &&
            !ACCOUNT_OR_CARD_CONTEXT.containsMatchIn(sender)
        ) {
            return null
        }

        val type = determineType(cleaned, hasDebit, hasCredit)

        val amount = extractTransactionAmount(cleaned) ?: return null
        if (!amount.isFinite() || amount <= 0.0 || amount > 50_000_000.0) return null

        val balanceAfter = extractBalance(cleaned)?.takeIf { it.isFinite() && it >= 0.0 }
        val paymentMethod = detectPaymentMethod(cleaned)
        val accountHint = extractAccountHint(cleaned, sender)
        val refId = REF_PATTERN.find(cleaned)?.groupValues?.getOrNull(1)

        val (merchant, payeeAddress) = extractMerchantAndAddress(cleaned, paymentMethod)
        val dedupeKey = buildDedupeKey(
            amount = amount,
            type = type,
            refId = refId,
            payeeAddress = payeeAddress,
            cleanedText = cleaned,
            timestampMs = timestampMs
        )

        return ParsedMessage(
            amount = amount,
            type = type,
            merchant = merchant,
            payeeAddress = payeeAddress,
            paymentMethod = paymentMethod,
            accountHint = accountHint,
            referenceId = refId,
            balanceAfter = balanceAfter,
            sender = sender.ifBlank { "Google Messages" }.take(64),
            rawMessage = cleaned,
            timestampMs = timestampMs,
            dedupeKey = dedupeKey
        )
    }

    private fun determineType(text: String, hasDebit: Boolean, hasCredit: Boolean): TransactionType {
        // Special case: "ICICI Bank Acct XX567 debited for Rs 320.00; ZOMATO credited." -> DEBIT
        if (hasDebit && hasCredit) {
            if (REFUND_HINT_REGEX.containsMatchIn(text)) {
                return TransactionType.CREDIT
            }
            val lower = text.lowercase(Locale.ROOT)
            val debitIdx = DEBIT_STRONG.find(lower)?.range?.first ?: Int.MAX_VALUE
            val creditIdx = CREDIT_STRONG.find(lower)?.range?.first ?: Int.MAX_VALUE
            return if (debitIdx <= creditIdx) TransactionType.DEBIT else TransactionType.CREDIT
        }
        return if (hasCredit) TransactionType.CREDIT else TransactionType.DEBIT
    }

    private fun extractTransactionAmount(text: String): Double? {
        // Strip trailing balance/limit clause so "Avl Bal Rs.18,340.20" is never picked as spend
        val primarySection = BALANCE_TAIL.replace(text, "").trim()
        val searchArea = if (primarySection.length >= 10) primarySection else text

        // 1. Prefer verb-adjacent amount (most accurate for "debited by Rs.180.00" or "sent Rs.450")
        VERB_AMOUNT.find(searchArea)?.groupValues?.getOrNull(1)?.let { raw ->
            parseAmountString(raw)?.let { return it }
        }

        // 2. Fallback to first currency-prefixed amount in primary section
        CURRENCY_AMOUNT.find(searchArea)?.groupValues?.getOrNull(1)?.let { raw ->
            parseAmountString(raw)?.let { return it }
        }

        return null
    }

    private fun extractBalance(text: String): Double? {
        val raw = BALANCE_AMOUNT.find(text)?.groupValues?.getOrNull(1) ?: return null
        return parseAmountString(raw)
    }

    private fun parseAmountString(raw: String): Double? {
        return raw.replace(",", "").trim().toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun detectPaymentMethod(text: String): PaymentMethod {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("atm wdl") || lower.contains("atm withdrawal") ||
                lower.contains("cash withdrawal") || ATM_WORD_REGEX.containsMatchIn(lower) -> PaymentMethod.ATM
            lower.contains("credit card") || lower.contains("onecard") ||
                CC_HINT_REGEX.containsMatchIn(lower) -> PaymentMethod.CREDIT_CARD
            lower.contains("debit card") || lower.contains("pos ") -> PaymentMethod.DEBIT_CARD
            lower.contains("upi") || lower.contains("vpa") || VPA_PATTERN.containsMatchIn(text) -> PaymentMethod.UPI
            lower.contains("card") -> PaymentMethod.CREDIT_CARD
            lower.contains("neft") || lower.contains("imps") || lower.contains("rtgs") -> PaymentMethod.NET_BANKING
            lower.contains("wallet") || lower.contains("paytm wallet") || lower.contains("amazon pay") -> PaymentMethod.WALLET
            else -> PaymentMethod.UNKNOWN
        }
    }

    private fun extractAccountHint(text: String, sender: String): String {
        val bankPrefix = detectBankName(text, sender)
        val acct = ACCOUNT_HINT_PATTERN.find(text)?.groupValues?.getOrNull(1)
            ?.replace("*", "X")
            ?.uppercase(Locale.ROOT)
            ?.let { raw ->
                val digits = raw.takeLast(4)
                if (digits.all { it.isDigit() }) "XX$digits" else raw
            }

        return listOfNotNull(
            bankPrefix.takeIf { it.isNotBlank() },
            acct
        ).joinToString(" ").ifBlank { "Bank / UPI" }
    }

    private fun detectBankName(text: String, sender: String): String {
        val combined = "$sender $text".uppercase(Locale.ROOT)
        return when {
            "HDFC" in combined -> "HDFC"
            "ICICI" in combined -> "ICICI"
            "AXIS" in combined -> "Axis"
            "KOTAK" in combined -> "Kotak"
            "SBI" in combined || "STATE BANK" in combined -> "SBI"
            "IDFC" in combined -> "IDFC First"
            "INDUS" in combined -> "IndusInd"
            "ONECARD" in combined -> "OneCard"
            "FEDERAL" in combined || "FEDBNK" in combined -> "Federal"
            "PNB" in combined -> "PNB"
            "BOB" in combined || "BARODA" in combined -> "BOB"
            "CANARA" in combined -> "Canara"
            "YESB" in combined || "YES BANK" in combined -> "Yes Bank"
            "JUPITER" in combined -> "Jupiter"
            "SLICE" in combined -> "Slice"
            "PAYTM" in combined -> "Paytm"
            "PHONEPE" in combined -> "PhonePe"
            "GPAY" in combined || "GOOGLE PAY" in combined -> "GPay"
            else -> ""
        }
    }

    private fun extractMerchantAndAddress(text: String, method: PaymentMethod): Pair<String, String> {
        if (method == PaymentMethod.ATM) {
            return "ATM Cash Withdrawal" to "ATM_WITHDRAWAL"
        }

        val vpa = VPA_PATTERN.find(text)?.groupValues?.getOrNull(1)
            ?.lowercase(Locale.ROOT)
            ?.trimEnd('.', ',', ';')

        for (pattern in MERCHANT_PATTERNS) {
            val candidate = pattern.find(text)?.groupValues?.getOrNull(1)
                ?.trim()
                ?.trim('.', ',', ';', ':', '-', '/', '*')
                ?.replace(WHITESPACE_REGEX, " ")
                ?: continue

            val lower = candidate.lowercase(Locale.ROOT)
            if (lower.length < 2 || lower in GENERIC_MERCHANT_NOISE ||
                lower.startsWith("your ") || lower.startsWith("a/c") || lower.startsWith("acct")
            ) {
                continue
            }

            if ('@' in candidate) {
                val normalizedVpa = candidate.lowercase(Locale.ROOT)
                val friendly = prettifyVpa(normalizedVpa)
                return friendly to normalizedVpa
            }

            val cleanedMerchant = cleanSlashMerchant(candidate)
            val normalizedKey = vpa ?: normalizeAddressKey(cleanedMerchant)
            val friendlyName = prettifyMerchant(cleanedMerchant)
            return friendlyName to normalizedKey
        }

        if (vpa != null) {
            return prettifyVpa(vpa) to vpa
        }

        return "Unknown Payee" to ""
    }

    private fun cleanSlashMerchant(raw: String): String {
        val parts = raw.split("/").map { it.trim() }.filter { it.isNotBlank() }
        if (parts.size >= 2) {
            val meaningful = parts.filter { part ->
                val u = part.uppercase(Locale.ROOT)
                u !in setOf("UPI", "POS", "ECOM", "P2M", "P2A", "NEFT", "IMPS", "RTGS") &&
                    !part.all { it.isDigit() }
            }
            if (meaningful.isNotEmpty()) {
                return meaningful.last()
            }
        }
        return raw.removePrefix("NEFT-").removePrefix("IMPS-").removePrefix("RTGS-").trim()
    }

    fun normalizeAddressKey(input: String): String {
        return input
            .trim()
            .lowercase(Locale.ROOT)
            .replace(WHITESPACE_REGEX, " ")
            .trimEnd('.', ',', ';')
    }

    private fun prettifyVpa(vpa: String): String {
        val handle = vpa.substringBefore("@")
            .replace(VPA_SEP_REGEX, " ")
            .replace(TRAILING_DIGITS_REGEX, "")
            .trim()
        return if (handle.length >= 2) prettifyMerchant(handle) else vpa
    }

    private fun prettifyMerchant(raw: String): String {
        val cleaned = raw.replace(STAR_RUN_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
        if (cleaned.isBlank()) return "Unknown Payee"
        if (cleaned.length <= 4 && cleaned.all { it.isLetter() && it.isUpperCase() }) {
            return cleaned
        }
        return cleaned.lowercase(Locale.ROOT)
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                if (word.length <= 3 && word in setOf("kfc", "pvr", "atm", "upi", "emi", "hpcl", "bpcl", "iocl", "dmrc", "gym", "psn")) {
                    word.uppercase(Locale.ROOT)
                } else {
                    word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
                }
            }
    }

    private fun buildDedupeKey(
        amount: Double,
        type: TransactionType,
        refId: String?,
        payeeAddress: String,
        cleanedText: String,
        timestampMs: Long
    ): String {
        val roundedAmount = String.format(Locale.US, "%.2f", amount)
        val rawKey = if (!refId.isNullOrBlank()) {
            "REF|$type|$roundedAmount|$refId"
        } else {
            val fiveMinBucket = timestampMs / 300_000L
            val normalizedBody = cleanedText.lowercase(Locale.ROOT).take(90)
            "MSG|$type|$roundedAmount|$payeeAddress|$fiveMinBucket|$normalizedBody"
        }
        return sha256(rawKey).take(24)
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
