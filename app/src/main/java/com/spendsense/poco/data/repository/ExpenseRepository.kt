package com.spendsense.poco.data.repository

import com.spendsense.poco.data.db.AppDatabase
import com.spendsense.poco.data.db.CategoryEntity
import com.spendsense.poco.data.db.CategoryRuleEntity
import com.spendsense.poco.data.db.TransactionEntity
import com.spendsense.poco.domain.parser.CategorizerEngine
import com.spendsense.poco.domain.parser.PaymentMethod
import com.spendsense.poco.domain.parser.RuleCandidate
import com.spendsense.poco.domain.parser.RuleMatchType
import com.spendsense.poco.domain.parser.SmsExpenseParser
import com.spendsense.poco.domain.parser.SystemCategoryIds
import com.spendsense.poco.domain.parser.TransactionSource
import com.spendsense.poco.domain.parser.TransactionType
import com.spendsense.poco.domain.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class IngestResult(
    val inserted: Boolean,
    val transactionId: Long? = null,
    val amount: Double = 0.0,
    val merchant: String = "",
    val categoryId: String = SystemCategoryIds.UNKNOWN,
    val isUnknown: Boolean = false,
    val matchedRule: Boolean = false
)

data class BatchImportSummary(
    val scannedMessages: Int,
    val detectedTransactions: Int,
    val newlyImported: Int,
    val duplicatesSkipped: Int,
    val autoCategorized: Int,
    val needsReview: Int
)

data class CategorizeFeedback(
    val updatedTransaction: TransactionEntity,
    val learnedRulePattern: String?,
    val retroactiveUpdatedCount: Int,
    val previousCategoryId: String,
    val previousMerchant: String,
    val previousReviewed: Boolean,
    val createdRuleId: Long?
)

class ExpenseRepository(private val db: AppDatabase) {

    private val categoryDao = db.categoryDao()
    private val transactionDao = db.transactionDao()
    private val ruleDao = db.categoryRuleDao()

    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val transactions: Flow<List<TransactionEntity>> = transactionDao.observeAll()
    val unknownTransactions: Flow<List<TransactionEntity>> = transactionDao.observeUnknown()
    val unknownCount: Flow<Int> = transactionDao.observeUnknownCount()
    val rules: Flow<List<CategoryRuleEntity>> = ruleDao.observeAll()
    val demoCount: Flow<Int> = transactionDao.observeDemoCount()

    fun observeCategoryTransactions(categoryId: String): Flow<List<TransactionEntity>> =
        transactionDao.observeByCategory(categoryId)

    suspend fun ensureDefaultsSeeded() = withContext(Dispatchers.IO) {
        categoryDao.insertAllIgnore(AppDatabase.DEFAULT_CATEGORIES)
    }

    /**
     * Parses & categorizes a single incoming message from Google Messages.
     * Deduplicates automatically and increments hitCount when a user-learned rule matches.
     */
    suspend fun ingestIncomingMessage(
        rawMessage: String,
        sender: String,
        timestampMs: Long,
        source: TransactionSource = TransactionSource.GOOGLE_MESSAGES
    ): IngestResult = withContext(Dispatchers.IO) {
        ensureDefaultsSeeded()
        val parsed = SmsExpenseParser.parse(rawMessage, sender, timestampMs)
            ?: return@withContext IngestResult(inserted = false)

        if (transactionDao.existsByDedupeKey(parsed.dedupeKey)) {
            return@withContext IngestResult(inserted = false)
        }

        val learnedRules = ruleDao.getAll().map { it.toCandidate() }
        val result = CategorizerEngine.categorize(parsed, learnedRules)

        val entity = TransactionEntity(
            amount = parsed.amount,
            type = parsed.type,
            categoryId = result.categoryId,
            merchant = result.displayMerchant,
            rawMerchant = parsed.merchant,
            payeeAddress = parsed.payeeAddress,
            paymentMethod = parsed.paymentMethod,
            accountHint = parsed.accountHint,
            source = source,
            rawMessage = parsed.rawMessage,
            sender = parsed.sender,
            referenceId = parsed.referenceId,
            balanceAfter = parsed.balanceAfter,
            matchReason = result.matchReason,
            matchedRuleId = result.matchedRuleId,
            isReviewed = result.categoryId != SystemCategoryIds.UNKNOWN && result.isLearnedRule,
            timestampMs = parsed.timestampMs,
            dedupeKey = parsed.dedupeKey
        )

        val rowId = transactionDao.insertIgnore(entity)
        if (rowId == -1L) {
            return@withContext IngestResult(inserted = false)
        }

        if (result.matchedRuleId != null) {
            ruleDao.incrementHitCount(result.matchedRuleId, 1, System.currentTimeMillis())
        }

        IngestResult(
            inserted = true,
            transactionId = rowId,
            amount = entity.amount,
            merchant = entity.merchant,
            categoryId = entity.categoryId,
            isUnknown = entity.categoryId == SystemCategoryIds.UNKNOWN,
            matchedRule = result.isLearnedRule
        )
    }

    suspend fun ingestBatchMessages(
        items: List<Triple<String, String, Long>>, // (body, sender, timestampMs)
        source: TransactionSource = TransactionSource.SMS_IMPORT
    ): BatchImportSummary = withContext(Dispatchers.IO) {
        ensureDefaultsSeeded()
        val learnedRules = ruleDao.getAll().map { it.toCandidate() }
        val existingKeys = transactionDao.getAllDedupeKeys().toHashSet()
        val toInsert = mutableListOf<TransactionEntity>()
        val pendingRuleHits = mutableListOf<Long>()
        var detected = 0
        var duplicates = 0
        var autoCat = 0
        var unknown = 0

        for ((body, sender, ts) in items) {
            if (!SmsExpenseParser.mightBeFinancialMessage(body)) continue
            val parsed = SmsExpenseParser.parse(body, sender, ts) ?: continue
            detected++
            if (!existingKeys.add(parsed.dedupeKey)) {
                duplicates++
                continue
            }
            val result = CategorizerEngine.categorize(parsed, learnedRules)
            toInsert.add(
                TransactionEntity(
                    amount = parsed.amount,
                    type = parsed.type,
                    categoryId = result.categoryId,
                    merchant = result.displayMerchant,
                    rawMerchant = parsed.merchant,
                    payeeAddress = parsed.payeeAddress,
                    paymentMethod = parsed.paymentMethod,
                    accountHint = parsed.accountHint,
                    source = source,
                    rawMessage = parsed.rawMessage,
                    sender = parsed.sender,
                    referenceId = parsed.referenceId,
                    balanceAfter = parsed.balanceAfter,
                    matchReason = result.matchReason,
                    matchedRuleId = result.matchedRuleId,
                    isReviewed = result.isLearnedRule,
                    timestampMs = parsed.timestampMs,
                    dedupeKey = parsed.dedupeKey
                )
            )
            pendingRuleHits.add(result.matchedRuleId ?: -1L)
        }

        val insertResults = if (toInsert.isNotEmpty()) {
            transactionDao.insertAllIgnore(toInsert)
        } else {
            emptyList()
        }

        var imported = 0
        val ruleHits = mutableMapOf<Long, Int>()
        insertResults.forEachIndexed { idx, rowId ->
            if (rowId == -1L) {
                duplicates++
            } else {
                imported++
                if (toInsert[idx].categoryId == SystemCategoryIds.UNKNOWN) unknown++ else autoCat++
                val ruleId = pendingRuleHits[idx]
                if (ruleId >= 0L) {
                    ruleHits[ruleId] = (ruleHits[ruleId] ?: 0) + 1
                }
            }
        }

        val now = System.currentTimeMillis()
        ruleHits.forEach { (ruleId, count) ->
            ruleDao.incrementHitCount(ruleId, count, now)
        }

        BatchImportSummary(
            scannedMessages = items.size,
            detectedTransactions = detected,
            newlyImported = imported,
            duplicatesSkipped = duplicates,
            autoCategorized = autoCat,
            needsReview = unknown
        )
    }

    /**
     * Manual Cash / Manual Expense or Income entry.
     */
    suspend fun addManualTransaction(
        amount: Double,
        type: TransactionType,
        categoryId: String,
        merchant: String,
        paymentMethod: PaymentMethod,
        note: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Long = withContext(Dispatchers.IO) {
        ensureDefaultsSeeded()
        val label = merchant.trim().ifBlank {
            if (type == TransactionType.CREDIT) "Cash Received" else "Cash Expense"
        }
        val source = if (paymentMethod == PaymentMethod.CASH) {
            TransactionSource.MANUAL_CASH
        } else {
            TransactionSource.MANUAL_OTHER
        }
        val accountLabel = when (paymentMethod) {
            PaymentMethod.CASH -> "Cash Wallet"
            PaymentMethod.UPI -> "Manual UPI"
            PaymentMethod.CREDIT_CARD -> "Manual Card"
            PaymentMethod.DEBIT_CARD -> "Manual Debit"
            else -> "Manual Entry"
        }
        val entity = TransactionEntity(
            amount = amount,
            type = type,
            categoryId = categoryId,
            merchant = label,
            rawMerchant = label,
            payeeAddress = SmsExpenseParser.normalizeAddressKey(label),
            paymentMethod = paymentMethod,
            accountHint = accountLabel,
            source = source,
            note = note.trim(),
            matchReason = "Manual entry",
            isReviewed = true,
            timestampMs = timestampMs,
            dedupeKey = "MANUAL_${UUID.randomUUID()}"
        )
        transactionDao.insertIgnore(entity)
    }

    /**
     * Core learning workflow:
     * Assigns a category & display name to a transaction (typically from Unknown),
     * optionally creates/updates a persistent auto-categorization rule,
     * and optionally applies that rule retroactively to all matching Unknown transactions!
     */
    suspend fun categorizeAndMaybeLearn(
        transaction: TransactionEntity,
        newCategoryId: String,
        displayMerchant: String,
        newNote: String = transaction.note,
        rememberForFuture: Boolean,
        matchType: RuleMatchType,
        rulePattern: String,
        applyToExistingUnknowns: Boolean
    ): CategorizeFeedback = withContext(Dispatchers.IO) {
        val cleanedDisplay = displayMerchant.trim().ifBlank { transaction.merchant }
        val normalizedPattern = rulePattern.trim().lowercase(Locale.ROOT)
        val now = System.currentTimeMillis()

        var savedRuleId: Long? = null
        var newlyCreatedRuleId: Long? = null
        var retroCount = 0

        if (rememberForFuture && normalizedPattern.length >= 2) {
            val existing = ruleDao.findByKey(matchType, normalizedPattern)
            if (existing != null) {
                val updated = existing.copy(
                    merchantAlias = cleanedDisplay,
                    categoryId = newCategoryId,
                    isEnabled = true,
                    updatedAtMs = now
                )
                ruleDao.update(updated)
                savedRuleId = existing.id
            } else {
                val newId = ruleDao.upsert(
                    CategoryRuleEntity(
                        matchType = matchType,
                        pattern = normalizedPattern,
                        merchantAlias = cleanedDisplay,
                        categoryId = newCategoryId,
                        isEnabled = true,
                        hitCount = 1,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )
                savedRuleId = newId
                newlyCreatedRuleId = newId
            }
        }

        val reason = if (rememberForFuture && normalizedPattern.length >= 2) {
            "Learned rule: $normalizedPattern"
        } else {
            "Manually categorized"
        }

        val updatedTx = transaction.copy(
            categoryId = newCategoryId,
            merchant = cleanedDisplay,
            note = newNote.trim(),
            matchReason = reason,
            matchedRuleId = savedRuleId ?: transaction.matchedRuleId,
            isReviewed = true
        )
        transactionDao.update(updatedTx)

        if (rememberForFuture && applyToExistingUnknowns && normalizedPattern.length >= 2) {
            val ruleCandidate = RuleCandidate(
                id = savedRuleId ?: -1L,
                matchType = matchType,
                pattern = normalizedPattern,
                merchantAlias = cleanedDisplay,
                categoryId = newCategoryId,
                isEnabled = true,
                updatedAtMs = now
            )
            val otherUnknowns = transactionDao.getUnknownSnapshot().filter { it.id != transaction.id }
            for (item in otherUnknowns) {
                val dummyParsed = item.toParsedStub()
                val match = CategorizerEngine.categorize(dummyParsed, listOf(ruleCandidate))
                if (match.isLearnedRule && match.categoryId == newCategoryId) {
                    transactionDao.update(
                        item.copy(
                            categoryId = newCategoryId,
                            merchant = cleanedDisplay,
                            matchReason = "Learned rule: $normalizedPattern",
                            matchedRuleId = savedRuleId,
                            isReviewed = true
                        )
                    )
                    retroCount++
                }
            }
            if (savedRuleId != null && retroCount > 0) {
                ruleDao.incrementHitCount(savedRuleId, retroCount, now)
            }
        }

        CategorizeFeedback(
            updatedTransaction = updatedTx,
            learnedRulePattern = normalizedPattern.takeIf { rememberForFuture && it.length >= 2 },
            retroactiveUpdatedCount = retroCount,
            previousCategoryId = transaction.categoryId,
            previousMerchant = transaction.merchant,
            previousReviewed = transaction.isReviewed,
            createdRuleId = newlyCreatedRuleId
        )
    }

    suspend fun undoCategorize(feedback: CategorizeFeedback) = withContext(Dispatchers.IO) {
        transactionDao.update(
            feedback.updatedTransaction.copy(
                categoryId = feedback.previousCategoryId,
                merchant = feedback.previousMerchant,
                isReviewed = feedback.previousReviewed,
                matchReason = "Reverted"
            )
        )
        feedback.createdRuleId?.let { ruleDao.deleteById(it) }
    }

    /**
     * Counts how many OTHER Unknown entries would also be auto-categorized by a candidate rule.
     */
    suspend fun countMatchingUnknowns(
        excludeTransactionId: Long,
        matchType: RuleMatchType,
        pattern: String
    ): Int = withContext(Dispatchers.IO) {
        val norm = pattern.trim().lowercase(Locale.ROOT)
        if (norm.length < 2) return@withContext 0
        val candidate = RuleCandidate(
            id = -99L,
            matchType = matchType,
            pattern = norm,
            merchantAlias = "",
            categoryId = "preview",
            isEnabled = true
        )
        transactionDao.getUnknownSnapshot()
            .filter { it.id != excludeTransactionId }
            .count { CategorizerEngine.categorize(it.toParsedStub(), listOf(candidate)).isLearnedRule }
    }

    /**
     * Re-runs all active learned rules & built-in keywords over Unknown transactions.
     */
    suspend fun reapplyRulesToUnknowns(): Int = withContext(Dispatchers.IO) {
        val rules = ruleDao.getAll().map { it.toCandidate() }
        val unknowns = transactionDao.getUnknownSnapshot()
        var resolved = 0
        val hitCounts = mutableMapOf<Long, Int>()
        for (tx in unknowns) {
            val res = CategorizerEngine.categorize(tx.toParsedStub(), rules)
            if (res.categoryId != SystemCategoryIds.UNKNOWN) {
                transactionDao.update(
                    tx.copy(
                        categoryId = res.categoryId,
                        merchant = res.displayMerchant,
                        matchReason = res.matchReason,
                        matchedRuleId = res.matchedRuleId,
                        isReviewed = res.isLearnedRule
                    )
                )
                resolved++
                res.matchedRuleId?.let { hitCounts[it] = (hitCounts[it] ?: 0) + 1 }
            }
        }
        val now = System.currentTimeMillis()
        hitCounts.forEach { (id, count) -> ruleDao.incrementHitCount(id, count, now) }
        resolved
    }

    suspend fun deleteTransaction(id: Long) = withContext(Dispatchers.IO) {
        transactionDao.deleteById(id)
    }

    suspend fun updateTransaction(tx: TransactionEntity) = withContext(Dispatchers.IO) {
        transactionDao.update(tx)
    }

    suspend fun saveCustomCategory(
        name: String,
        iconKey: String,
        colorHex: Long,
        monthlyBudget: Double?
    ) = withContext(Dispatchers.IO) {
        val slug = name.trim().lowercase(Locale.ROOT)
            .replace(SLUG_REGEX, "_")
            .trim('_')
            .ifBlank { "custom" }
        val id = "${slug}_${System.currentTimeMillis() % 10_000}"
        categoryDao.upsert(
            CategoryEntity(
                id = id,
                name = name.trim(),
                iconKey = iconKey,
                colorHex = colorHex,
                monthlyBudget = monthlyBudget,
                isSystem = false,
                sortOrder = 50
            )
        )
    }

    suspend fun updateCategoryBudget(categoryId: String, budget: Double?) = withContext(Dispatchers.IO) {
        categoryDao.updateBudget(categoryId, budget?.takeIf { it > 0.0 })
    }

    suspend fun deleteCustomCategory(categoryId: String) = withContext(Dispatchers.IO) {
        transactionDao.reassignCategoryToUnknown(categoryId)
        ruleDao.reassignRulesToUnknown(categoryId)
        categoryDao.deleteCustom(categoryId)
    }

    suspend fun upsertManualRule(
        matchType: RuleMatchType,
        pattern: String,
        merchantAlias: String,
        categoryId: String
    ) = withContext(Dispatchers.IO) {
        val norm = pattern.trim().lowercase(Locale.ROOT)
        if (norm.length < 2) return@withContext
        val existing = ruleDao.findByKey(matchType, norm)
        val now = System.currentTimeMillis()
        if (existing != null) {
            ruleDao.update(
                existing.copy(
                    merchantAlias = merchantAlias.trim(),
                    categoryId = categoryId,
                    isEnabled = true,
                    updatedAtMs = now
                )
            )
        } else {
            ruleDao.upsert(
                CategoryRuleEntity(
                    matchType = matchType,
                    pattern = norm,
                    merchantAlias = merchantAlias.trim(),
                    categoryId = categoryId,
                    isEnabled = true,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
        }
    }

    suspend fun toggleRule(ruleId: Long, enabled: Boolean) = withContext(Dispatchers.IO) {
        ruleDao.setEnabled(ruleId, enabled)
    }

    suspend fun deleteRule(ruleId: Long) = withContext(Dispatchers.IO) {
        ruleDao.deleteById(ruleId)
    }

    suspend fun previewTestMessage(rawText: String, sender: String): Pair<com.spendsense.poco.domain.parser.ParsedMessage?, com.spendsense.poco.domain.parser.CategorizationResult?> =
        withContext(Dispatchers.IO) {
            val parsed = SmsExpenseParser.parse(rawText, sender, System.currentTimeMillis())
                ?: return@withContext (null to null)
            val rules = ruleDao.getAll().map { it.toCandidate() }
            parsed to CategorizerEngine.categorize(parsed, rules)
        }

    suspend fun buildCsvExport(): String = withContext(Dispatchers.IO) {
        val categories = categoryDao.getAll().associateBy { it.id }
        val all = transactionDao.getAllSnapshot()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Amount (INR),Category,Merchant,Payment Address,Method,Account,Source,Reference,Note")
        for (tx in all) {
            sb.append(
                listOf(
                    Formatters.csvEscape(sdf.format(Date(tx.timestampMs))),
                    Formatters.csvEscape(tx.type.name),
                    String.format(Locale.US, "%.2f", tx.amount),
                    Formatters.csvEscape(categories[tx.categoryId]?.name ?: tx.categoryId),
                    Formatters.csvEscape(tx.merchant),
                    Formatters.csvEscape(tx.payeeAddress),
                    Formatters.csvEscape(tx.paymentMethod.name),
                    Formatters.csvEscape(tx.accountHint),
                    Formatters.csvEscape(tx.source.name),
                    Formatters.csvEscape(tx.referenceId ?: ""),
                    Formatters.csvEscape(tx.note)
                ).joinToString(",")
            ).append('\n')
        }
        sb.toString()
    }

    /**
     * Loads realistic Indian demo transactions (including Steam, Swiggy, Blinkit, Apollo, Cash,
     * and 3 Unknown UPI entries so the user can try the learn-rule workflow immediately!).
     */
    suspend fun loadDemoData(): Int = withContext(Dispatchers.IO) {
        ensureDefaultsSeeded()
        val now = System.currentTimeMillis()
        val hour = 3_600_000L
        val day = 86_400_000L

        val samples = listOf(
            Triple(
                "Alert: You've spent Rs.1,299.00 on HDFC Bank Card x4821 at STEAM GAMES on today. Avl limit Rs.45000.00",
                "AX-HDFCBK",
                now - 2 * hour
            ),
            Triple(
                "Rs.485.00 debited from a/c **4821 on today to VPA swiggy@icici (UPI Ref No 635511220001). Avl Bal Rs.28,340.20",
                "VK-HDFCBK",
                now - 5 * hour
            ),
            Triple(
                "Sent Rs.340.00 from HDFC Bank A/C *4821 To sharmakirans@okaxis On today Ref 635511220002",
                "VK-HDFCBK",
                now - 7 * hour
            ),
            Triple(
                "Sent Rs.125.00 from HDFC Bank A/C *4821 To sharmakirans@okaxis On yesterday Ref 635511220003",
                "VK-HDFCBK",
                now - 1 * day - 3 * hour
            ),
            Triple(
                "INR 762.50 spent on ICICI Bank Card XX9012 on yesterday at BLINKIT. Avl Lmt: INR 78,001.00.",
                "JD-ICICIB",
                now - 1 * day - 6 * hour
            ),
            Triple(
                "Dear UPI user A/C X8901 debited by 420.00 on date yesterday trf to APOLLO PHARMACY Refno 635511220004",
                "VK-SBIUPI",
                now - 2 * day - 2 * hour
            ),
            Triple(
                "Amt Sent Rs.190.00 from Axis Bank A/c no. XX1122 to chai.corner@okicici on 2 days ago. Ref No 635511220005.",
                "AD-AXISBK",
                now - 2 * day - 5 * hour
            ),
            Triple(
                "Rs 249.00 spent on Axis Bank Credit Card no. XX3344 at STEAMPOWERED.COM on 3 days ago. Avl lmt: INR 92000.",
                "AD-AXISBK",
                now - 3 * day
            ),
            Triple(
                "Paid Rs.680.00 to uber@okaxis using Kotak Bank A/c XX7788. UPI Ref: 635511220006.",
                "VM-KOTAKB",
                now - 3 * day - 4 * hour
            ),
            Triple(
                "INR 1,999.00 spent on ICICI Bank Card XX9012 on 4 days ago at AMAZON. Avl Lmt: INR 76,002.00.",
                "JD-ICICIB",
                now - 4 * day
            ),
            Triple(
                "Your A/c XX4821 is credited with Rs.65,000.00 on 5 days ago by NEFT-ACME TECHNOLOGIES. Avl Bal Rs.94,100.00",
                "VK-HDFCBK",
                now - 5 * day
            ),
            Triple(
                "Transaction of Rs. 649.00 on your IDFC FIRST Bank Card XX1212 at NETFLIX.COM on 6 days ago.",
                "JM-IDFCFB",
                now - 6 * day
            )
        )

        var inserted = 0
        for ((body, sender, ts) in samples) {
            val parsed = SmsExpenseParser.parse(body, sender, ts) ?: continue
            val rules = ruleDao.getAll().map { it.toCandidate() }
            val cat = CategorizerEngine.categorize(parsed, rules)
            val rowId = transactionDao.insertIgnore(
                TransactionEntity(
                    amount = parsed.amount,
                    type = parsed.type,
                    categoryId = cat.categoryId,
                    merchant = cat.displayMerchant,
                    rawMerchant = parsed.merchant,
                    payeeAddress = parsed.payeeAddress,
                    paymentMethod = parsed.paymentMethod,
                    accountHint = parsed.accountHint,
                    source = TransactionSource.GOOGLE_MESSAGES,
                    rawMessage = parsed.rawMessage,
                    sender = parsed.sender,
                    referenceId = parsed.referenceId,
                    balanceAfter = parsed.balanceAfter,
                    matchReason = cat.matchReason,
                    matchedRuleId = cat.matchedRuleId,
                    isDemo = true,
                    timestampMs = parsed.timestampMs,
                    dedupeKey = "DEMO_${parsed.dedupeKey}"
                )
            )
            if (rowId != -1L) inserted++
        }

        // Also add 1 manual Cash sample
        val cashRow = transactionDao.insertIgnore(
            TransactionEntity(
                amount = 150.0,
                type = TransactionType.DEBIT,
                categoryId = SystemCategoryIds.FOOD,
                merchant = "Local Chai & Snacks",
                rawMerchant = "Local Chai & Snacks",
                payeeAddress = "local chai & snacks",
                paymentMethod = PaymentMethod.CASH,
                accountHint = "Cash Wallet",
                source = TransactionSource.MANUAL_CASH,
                note = "Evening snacks (demo)",
                matchReason = "Manual entry",
                isReviewed = true,
                isDemo = true,
                timestampMs = now - 3 * hour,
                dedupeKey = "DEMO_CASH_SNACKS_01"
            )
        )
        if (cashRow != -1L) inserted++
        inserted
    }

    suspend fun clearDemoData() = withContext(Dispatchers.IO) {
        transactionDao.deleteDemoTransactions()
    }

    private fun CategoryRuleEntity.toCandidate() = RuleCandidate(
        id = id,
        matchType = matchType,
        pattern = pattern,
        merchantAlias = merchantAlias,
        categoryId = categoryId,
        isEnabled = isEnabled,
        updatedAtMs = updatedAtMs
    )

    private fun TransactionEntity.toParsedStub() = com.spendsense.poco.domain.parser.ParsedMessage(
        amount = amount,
        type = type,
        merchant = rawMerchant.ifBlank { merchant },
        payeeAddress = payeeAddress,
        paymentMethod = paymentMethod,
        accountHint = accountHint,
        referenceId = referenceId,
        balanceAfter = balanceAfter,
        sender = sender,
        rawMessage = rawMessage,
        timestampMs = timestampMs,
        dedupeKey = dedupeKey
    )

    companion object {
        private val SLUG_REGEX = Regex("[^a-z0-9]+")
    }
}
