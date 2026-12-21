package com.spendsense.poco.domain.parser

enum class TransactionType {
    DEBIT,
    CREDIT
}

enum class PaymentMethod {
    UPI,
    CREDIT_CARD,
    DEBIT_CARD,
    NET_BANKING,
    ATM,
    CASH,
    WALLET,
    UNKNOWN
}

enum class TransactionSource {
    GOOGLE_MESSAGES,
    SMS_IMPORT,
    MANUAL_CASH,
    MANUAL_OTHER
}

enum class RuleMatchType {
    EXACT_ADDRESS,      // e.g. "sharmakirans@okaxis" or normalized "NEW CAFE KORAMANGALA"
    MERCHANT_CONTAINS,  // substring match against extracted merchant or payee address
    KEYWORD_CONTAINS    // substring/word match anywhere in message body or merchant
}

object SystemCategoryIds {
    const val FOOD = "food"
    const val GROCERIES = "groceries"
    const val HEALTH = "health"
    const val GAMING = "gaming"
    const val SHOPPING = "shopping"
    const val TRANSPORT = "transport"
    const val BILLS = "bills"
    const val ENTERTAINMENT = "entertainment"
    const val CASH_ATM = "cash_atm"
    const val EDUCATION = "education"
    const val TRANSFERS = "transfers"
    const val INCOME = "income"
    const val UNKNOWN = "unknown"
}

data class ParsedMessage(
    val amount: Double,
    val type: TransactionType,
    val merchant: String,
    val payeeAddress: String,
    val paymentMethod: PaymentMethod,
    val accountHint: String,
    val referenceId: String?,
    val balanceAfter: Double?,
    val sender: String,
    val rawMessage: String,
    val timestampMs: Long,
    val dedupeKey: String,
    val itemHint: String? = null
)

data class RuleCandidate(
    val id: Long,
    val matchType: RuleMatchType,
    val pattern: String,
    val merchantAlias: String,
    val categoryId: String,
    val isEnabled: Boolean = true,
    val updatedAtMs: Long = 0L
)

data class CategorizationResult(
    val categoryId: String,
    val displayMerchant: String,
    val matchReason: String,
    val matchedRuleId: Long? = null,
    val itemHint: String? = null,
    val isLearnedRule: Boolean = false
)

data class KeywordRule(
    val categoryId: String,
    val pattern: String,
    val itemHint: String,
    val isWordBoundary: Boolean = false,
    val priority: Int = 0
)
