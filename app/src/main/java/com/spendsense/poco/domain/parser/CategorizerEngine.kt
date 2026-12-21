package com.spendsense.poco.domain.parser

import java.util.Locale

/**
 * Deterministic, explainable on-device categorizer:
 * 1. User-learned rules FIRST (exact payment address > merchant contains > keyword contains).
 * 2. Built-in merchant & item keyword dictionary (more specific multi-word phrases first).
 * 3. Credits/refunds default to Income & Refunds.
 * 4. Unmatched debits go to "unknown" (Needs Review) so the user can categorize once & teach a rule!
 */
object CategorizerEngine {

    val DEFAULT_KEYWORDS: List<KeywordRule> = listOf(
        // --- High-specificity overrides (priority = 10) ---
        KeywordRule(SystemCategoryIds.GROCERIES, "swiggy instamart", "Grocery delivery", priority = 10),
        KeywordRule(SystemCategoryIds.GROCERIES, "instamart", "Grocery delivery", priority = 10),
        KeywordRule(SystemCategoryIds.GROCERIES, "amazon fresh", "Fresh groceries", priority = 10),
        KeywordRule(SystemCategoryIds.GROCERIES, "bbnow", "Quick grocery delivery", priority = 10),
        KeywordRule(SystemCategoryIds.GROCERIES, "flipkart grocery", "Grocery order", priority = 10),
        KeywordRule(SystemCategoryIds.GAMING, "google play games", "Mobile gaming", priority = 10),
        KeywordRule(SystemCategoryIds.GAMING, "steam games", "PC video game", priority = 10),
        KeywordRule(SystemCategoryIds.GAMING, "steampowered", "PC video game", priority = 10),
        KeywordRule(SystemCategoryIds.GAMING, "steam purchase", "PC video game", priority = 10),
        KeywordRule(SystemCategoryIds.GAMING, "steamgames", "PC video game", priority = 10),
        KeywordRule(SystemCategoryIds.GAMING, "playstation network", "Console gaming", priority = 10),
        KeywordRule(SystemCategoryIds.GAMING, "ps store", "Console gaming", priority = 10),
        KeywordRule(SystemCategoryIds.GAMING, "epic games", "PC video game", priority = 10),
        KeywordRule(SystemCategoryIds.GAMING, "riot games", "Video gaming", priority = 10),
        KeywordRule(SystemCategoryIds.GAMING, "discord nitro", "Gaming subscription", priority = 10),
        KeywordRule(SystemCategoryIds.GAMING, "xbox game pass", "Gaming subscription", priority = 10),
        KeywordRule(SystemCategoryIds.EDUCATION, "kindle", "eBook / Reading", priority = 10),
        KeywordRule(SystemCategoryIds.HEALTH, "cult.fit", "Fitness / Gym", priority = 10),
        KeywordRule(SystemCategoryIds.HEALTH, "cultfit", "Fitness / Gym", priority = 10),
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "amazon prime", "Streaming subscription", priority = 10),
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "youtube premium", "Streaming subscription", priority = 10),
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "youtube music", "Music subscription", priority = 10),
        KeywordRule(SystemCategoryIds.BILLS, "airtel fiber", "Broadband bill", priority = 10),
        KeywordRule(SystemCategoryIds.BILLS, "jiofiber", "Broadband bill", priority = 10),
        KeywordRule(SystemCategoryIds.BILLS, "tata power", "Electricity bill", priority = 10),
        KeywordRule(SystemCategoryIds.BILLS, "amazon pay bill", "Utility bill", priority = 10),
        KeywordRule(SystemCategoryIds.CASH_ATM, "atm cash withdrawal", "ATM withdrawal", priority = 10),

        // --- Video Gaming ---
        KeywordRule(SystemCategoryIds.GAMING, "steam", "Video gaming", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "valve", "Video gaming", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "playstation", "Console gaming", priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "psn", "Console gaming", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "xbox", "Console gaming", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "nintendo", "Console gaming", priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "valorant", "Video gaming", priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "codashop", "Game top-up", priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "unipin", "Game top-up", priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "battle.net", "PC video game", priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "ubisoft", "PC video game", priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "ea play", "Gaming subscription", priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "supercell", "Mobile gaming", priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "roblox", "Video gaming", priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "minecraft", "Video gaming", priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "bgmi", "Mobile gaming", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "twitch", "Gaming stream", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "gamestop", "Video gaming", priority = 5),
        KeywordRule(SystemCategoryIds.GAMING, "gog.com", "PC video game", priority = 5),

        // --- Groceries ---
        KeywordRule(SystemCategoryIds.GROCERIES, "blinkit", "Groceries", priority = 5),
        KeywordRule(SystemCategoryIds.GROCERIES, "zepto", "Groceries", priority = 5),
        KeywordRule(SystemCategoryIds.GROCERIES, "bigbasket", "Groceries", priority = 5),
        KeywordRule(SystemCategoryIds.GROCERIES, "dmart", "Supermarket groceries", priority = 5),
        KeywordRule(SystemCategoryIds.GROCERIES, "d-mart", "Supermarket groceries", priority = 5),
        KeywordRule(SystemCategoryIds.GROCERIES, "jiomart", "Groceries", priority = 5),
        KeywordRule(SystemCategoryIds.GROCERIES, "reliance smart", "Supermarket", priority = 5),
        KeywordRule(SystemCategoryIds.GROCERIES, "more retail", "Supermarket", priority = 5),
        KeywordRule(SystemCategoryIds.GROCERIES, "nature's basket", "Groceries", priority = 5),
        KeywordRule(SystemCategoryIds.GROCERIES, "country delight", "Dairy & groceries", priority = 5),
        KeywordRule(SystemCategoryIds.GROCERIES, "milkbasket", "Dairy & groceries", priority = 5),
        KeywordRule(SystemCategoryIds.GROCERIES, "spencer's", "Supermarket", priority = 5),
        KeywordRule(SystemCategoryIds.GROCERIES, "kirana", "Kirana store", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.GROCERIES, "supermarket", "Groceries", priority = 4),
        KeywordRule(SystemCategoryIds.GROCERIES, "grocery", "Groceries", priority = 4),
        KeywordRule(SystemCategoryIds.GROCERIES, "groceries", "Groceries", priority = 4),
        KeywordRule(SystemCategoryIds.GROCERIES, "vegetables", "Fresh produce", priority = 4),
        KeywordRule(SystemCategoryIds.GROCERIES, "fruits", "Fresh produce", isWordBoundary = true, priority = 4),

        // --- Food & Dining ---
        KeywordRule(SystemCategoryIds.FOOD, "swiggy", "Food delivery", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "zomato", "Food delivery", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "eatsure", "Food delivery", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "domino", "Pizza / Dining", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "pizza hut", "Pizza / Dining", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "mcdonald", "Fast food", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "burger king", "Fast food", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "kfc", "Fast food", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "subway", "Fast food", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "starbucks", "Cafe / Coffee", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "third wave", "Cafe / Coffee", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "blue tokai", "Cafe / Coffee", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "chai point", "Tea & snacks", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "haldiram", "Dining / Snacks", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "barbeque nation", "Restaurant", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "bikanervala", "Restaurant", priority = 5),
        KeywordRule(SystemCategoryIds.FOOD, "restaurant", "Dining", priority = 4),
        KeywordRule(SystemCategoryIds.FOOD, "bakery", "Bakery", priority = 4),
        KeywordRule(SystemCategoryIds.FOOD, "cafe", "Cafe", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.FOOD, "coffee", "Cafe / Coffee", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.FOOD, "biryani", "Dining", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.FOOD, "sweet", "Sweets & snacks", isWordBoundary = true, priority = 3),
        KeywordRule(SystemCategoryIds.FOOD, "tea", "Tea & snacks", isWordBoundary = true, priority = 3),

        // --- Health & Medical ---
        KeywordRule(SystemCategoryIds.HEALTH, "apollo", "Pharmacy / Clinic", priority = 5),
        KeywordRule(SystemCategoryIds.HEALTH, "1mg", "Medicines", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.HEALTH, "pharmeasy", "Medicines", priority = 5),
        KeywordRule(SystemCategoryIds.HEALTH, "netmeds", "Medicines", priority = 5),
        KeywordRule(SystemCategoryIds.HEALTH, "medplus", "Pharmacy", priority = 5),
        KeywordRule(SystemCategoryIds.HEALTH, "practo", "Doctor consultation", priority = 5),
        KeywordRule(SystemCategoryIds.HEALTH, "thyrocare", "Diagnostics", priority = 5),
        KeywordRule(SystemCategoryIds.HEALTH, "lal path", "Diagnostics", priority = 5),
        KeywordRule(SystemCategoryIds.HEALTH, "manipal hospital", "Hospital", priority = 5),
        KeywordRule(SystemCategoryIds.HEALTH, "fortis", "Hospital", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.HEALTH, "max health", "Hospital", priority = 5),
        KeywordRule(SystemCategoryIds.HEALTH, "pharmacy", "Medicines", priority = 4),
        KeywordRule(SystemCategoryIds.HEALTH, "chemist", "Medicines", priority = 4),
        KeywordRule(SystemCategoryIds.HEALTH, "medical", "Healthcare", priority = 4),
        KeywordRule(SystemCategoryIds.HEALTH, "hospital", "Hospital", priority = 4),
        KeywordRule(SystemCategoryIds.HEALTH, "clinic", "Clinic", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.HEALTH, "diagnostic", "Lab tests", priority = 4),
        KeywordRule(SystemCategoryIds.HEALTH, "dental", "Dental care", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.HEALTH, "doctor", "Consultation", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.HEALTH, "gym", "Fitness", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.HEALTH, "fitness", "Fitness", isWordBoundary = true, priority = 4),

        // --- Transport & Fuel ---
        KeywordRule(SystemCategoryIds.TRANSPORT, "uber", "Cab ride", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "ola", "Cab / Auto", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "rapido", "Bike / Auto ride", priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "namma yatri", "Auto / Cab", priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "blu smart", "EV cab", priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "irctc", "Train ticket", priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "redbus", "Bus ticket", priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "indigo", "Flight", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "air india", "Flight", priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "makemytrip", "Travel booking", priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "fastag", "Toll / FASTag", priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "dmrc", "Metro rail", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "metro", "Metro rail", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.TRANSPORT, "hpcl", "Fuel", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "bpcl", "Fuel", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "iocl", "Fuel", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "indian oil", "Fuel", priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "bharat petroleum", "Fuel", priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "hp petrol", "Fuel", priority = 5),
        KeywordRule(SystemCategoryIds.TRANSPORT, "shell", "Fuel", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.TRANSPORT, "petrol", "Fuel", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.TRANSPORT, "fuel", "Fuel", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.TRANSPORT, "parking", "Parking", isWordBoundary = true, priority = 4),

        // --- Bills & Utilities ---
        KeywordRule(SystemCategoryIds.BILLS, "bescom", "Electricity bill", priority = 5),
        KeywordRule(SystemCategoryIds.BILLS, "mseb", "Electricity bill", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.BILLS, "adani electricity", "Electricity bill", priority = 5),
        KeywordRule(SystemCategoryIds.BILLS, "electricity", "Electricity bill", priority = 4),
        KeywordRule(SystemCategoryIds.BILLS, "indane", "LPG gas", priority = 5),
        KeywordRule(SystemCategoryIds.BILLS, "hp gas", "LPG gas", priority = 5),
        KeywordRule(SystemCategoryIds.BILLS, "bharat gas", "LPG gas", priority = 5),
        KeywordRule(SystemCategoryIds.BILLS, "airtel", "Telecom / Broadband", priority = 4),
        KeywordRule(SystemCategoryIds.BILLS, "reliance jio", "Mobile / Fiber", priority = 4),
        KeywordRule(SystemCategoryIds.BILLS, "jio", "Mobile recharge", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.BILLS, "vodafone", "Mobile bill", priority = 4),
        KeywordRule(SystemCategoryIds.BILLS, "broadband", "Internet bill", priority = 4),
        KeywordRule(SystemCategoryIds.BILLS, "act fibernet", "Broadband bill", priority = 5),
        KeywordRule(SystemCategoryIds.BILLS, "recharge", "Mobile / DTH recharge", priority = 4),
        KeywordRule(SystemCategoryIds.BILLS, "insurance", "Insurance", priority = 4),
        KeywordRule(SystemCategoryIds.BILLS, "lic of india", "Insurance", priority = 5),
        KeywordRule(SystemCategoryIds.BILLS, "rent", "Rent", isWordBoundary = true, priority = 3),

        // --- Entertainment & Subscriptions ---
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "netflix", "Streaming subscription", priority = 5),
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "hotstar", "Streaming subscription", priority = 5),
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "spotify", "Music subscription", priority = 5),
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "bookmyshow", "Movies & events", priority = 5),
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "pvr", "Cinema", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "inox", "Cinema", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "cinepolis", "Cinema", priority = 5),
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "sonyliv", "Streaming subscription", priority = 5),
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "zee5", "Streaming subscription", priority = 5),
        KeywordRule(SystemCategoryIds.ENTERTAINMENT, "apple.com/bill", "Apple subscription", priority = 5),

        // --- Education & Work ---
        KeywordRule(SystemCategoryIds.EDUCATION, "udemy", "Online course", priority = 5),
        KeywordRule(SystemCategoryIds.EDUCATION, "coursera", "Online course", priority = 5),
        KeywordRule(SystemCategoryIds.EDUCATION, "openai", "AI tool subscription", priority = 5),
        KeywordRule(SystemCategoryIds.EDUCATION, "github", "Developer tool", priority = 5),
        KeywordRule(SystemCategoryIds.EDUCATION, "notion", "Productivity tool", priority = 5),
        KeywordRule(SystemCategoryIds.EDUCATION, "crossword", "Books", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.EDUCATION, "tuition", "Education fee", priority = 4),
        KeywordRule(SystemCategoryIds.EDUCATION, "college", "Education fee", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.EDUCATION, "stationery", "Office / Study supplies", priority = 4),

        // --- Shopping ---
        KeywordRule(SystemCategoryIds.SHOPPING, "amazon", "Online shopping", priority = 3),
        KeywordRule(SystemCategoryIds.SHOPPING, "flipkart", "Online shopping", priority = 4),
        KeywordRule(SystemCategoryIds.SHOPPING, "myntra", "Fashion shopping", priority = 5),
        KeywordRule(SystemCategoryIds.SHOPPING, "ajio", "Fashion shopping", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.SHOPPING, "nykaa", "Personal care", priority = 5),
        KeywordRule(SystemCategoryIds.SHOPPING, "meesho", "Online shopping", priority = 5),
        KeywordRule(SystemCategoryIds.SHOPPING, "decathlon", "Sports gear", priority = 5),
        KeywordRule(SystemCategoryIds.SHOPPING, "croma", "Electronics", isWordBoundary = true, priority = 5),
        KeywordRule(SystemCategoryIds.SHOPPING, "reliance digital", "Electronics", priority = 5),
        KeywordRule(SystemCategoryIds.SHOPPING, "zara", "Apparel", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.SHOPPING, "uniqlo", "Apparel", priority = 4),
        KeywordRule(SystemCategoryIds.SHOPPING, "ikea", "Home goods", isWordBoundary = true, priority = 4),
        KeywordRule(SystemCategoryIds.SHOPPING, "apple store", "Electronics", priority = 5)
    ).sortedByDescending { it.priority * 100 + it.pattern.length }

    private val compiledKeywordRegexes: Map<String, Regex> = DEFAULT_KEYWORDS
        .filter { it.isWordBoundary }
        .associate { rule ->
            rule.pattern to Regex("""\b${Regex.escape(rule.pattern)}\b""", RegexOption.IGNORE_CASE)
        }

    fun categorize(
        parsed: ParsedMessage,
        learnedRules: List<RuleCandidate>
    ): CategorizationResult {
        val addressNorm = parsed.payeeAddress.trim().lowercase(Locale.ROOT)
        val merchantNorm = parsed.merchant.trim().lowercase(Locale.ROOT)
        val rawNorm = parsed.rawMessage.lowercase(Locale.ROOT)

        // 1. User-learned rules ALWAYS take highest priority!
        val activeRules = learnedRules
            .filter { it.isEnabled && it.pattern.isNotBlank() }
            .sortedWith(
                compareBy<RuleCandidate> {
                    when (it.matchType) {
                        RuleMatchType.EXACT_ADDRESS -> 0
                        RuleMatchType.MERCHANT_CONTAINS -> 1
                        RuleMatchType.KEYWORD_CONTAINS -> 2
                    }
                }.thenByDescending { it.pattern.length }
                    .thenByDescending { it.updatedAtMs }
            )

        for (rule in activeRules) {
            val pat = rule.pattern.trim().lowercase(Locale.ROOT)
            val matched = when (rule.matchType) {
                RuleMatchType.EXACT_ADDRESS -> {
                    addressNorm.isNotEmpty() && (addressNorm == pat || merchantNorm == pat)
                }
                RuleMatchType.MERCHANT_CONTAINS -> {
                    (merchantNorm.isNotEmpty() && pat in merchantNorm) ||
                        (addressNorm.isNotEmpty() && pat in addressNorm)
                }
                RuleMatchType.KEYWORD_CONTAINS -> {
                    pat in rawNorm || pat in merchantNorm || pat in addressNorm
                }
            }
            if (matched) {
                return CategorizationResult(
                    categoryId = rule.categoryId,
                    displayMerchant = rule.merchantAlias.trim().ifBlank { parsed.merchant },
                    matchReason = "Learned rule: ${rule.pattern}",
                    matchedRuleId = rule.id,
                    itemHint = parsed.itemHint,
                    isLearnedRule = true
                )
            }
        }

        // 2. ATM cash withdrawal shortcut
        if (parsed.paymentMethod == PaymentMethod.ATM) {
            return CategorizationResult(
                categoryId = SystemCategoryIds.CASH_ATM,
                displayMerchant = parsed.merchant,
                matchReason = "Auto: ATM withdrawal",
                itemHint = "Cash withdrawal"
            )
        }

        // 3. Built-in merchant & item dictionary
        // Search merchant/address first so a bank disclaimer word never steals the match.
        val primaryTarget = "$merchantNorm $addressNorm"
        for (rule in DEFAULT_KEYWORDS) {
            if (matchesKeyword(rule, primaryTarget)) {
                // Keep refunds/credits separated from debit spending unless user taught a specific rule
                if (parsed.type == TransactionType.CREDIT) {
                    return CategorizationResult(
                        categoryId = SystemCategoryIds.INCOME,
                        displayMerchant = parsed.merchant,
                        matchReason = "Auto: Credit / refund (${rule.itemHint})",
                        itemHint = "Refund / Credit"
                    )
                }
                return CategorizationResult(
                    categoryId = rule.categoryId,
                    displayMerchant = parsed.merchant,
                    matchReason = "Auto: ${rule.itemHint} (${rule.pattern})",
                    itemHint = rule.itemHint
                )
            }
        }

        // Search full message body as secondary pass
        for (rule in DEFAULT_KEYWORDS) {
            if (matchesKeyword(rule, rawNorm)) {
                if (parsed.type == TransactionType.CREDIT) {
                    return CategorizationResult(
                        categoryId = SystemCategoryIds.INCOME,
                        displayMerchant = parsed.merchant,
                        matchReason = "Auto: Credit / refund",
                        itemHint = "Refund / Credit"
                    )
                }
                return CategorizationResult(
                    categoryId = rule.categoryId,
                    displayMerchant = parsed.merchant,
                    matchReason = "Auto: ${rule.itemHint} (${rule.pattern})",
                    itemHint = rule.itemHint
                )
            }
        }

        // 4. Unmatched credits go to Income & Refunds
        if (parsed.type == TransactionType.CREDIT) {
            return CategorizationResult(
                categoryId = SystemCategoryIds.INCOME,
                displayMerchant = parsed.merchant,
                matchReason = "Auto: Incoming credit",
                itemHint = "Income / Received"
            )
        }

        // 5. Everything else goes straight to Unknown (Needs Review) so the user can categorize & teach!
        return CategorizationResult(
            categoryId = SystemCategoryIds.UNKNOWN,
            displayMerchant = parsed.merchant,
            matchReason = "Unrecognized payee — tap to categorize & remember",
            itemHint = null
        )
    }

    private fun matchesKeyword(rule: KeywordRule, haystack: String): Boolean {
        if (haystack.isBlank()) return false
        return if (rule.isWordBoundary) {
            compiledKeywordRegexes[rule.pattern]?.containsMatchIn(haystack) ?: false
        } else {
            rule.pattern in haystack
        }
    }
}
