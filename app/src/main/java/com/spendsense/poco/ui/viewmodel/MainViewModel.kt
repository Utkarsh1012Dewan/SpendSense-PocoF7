package com.spendsense.poco.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spendsense.poco.SpendSenseApp
import com.spendsense.poco.data.db.CategoryEntity
import com.spendsense.poco.data.db.CategoryRuleEntity
import com.spendsense.poco.data.db.TransactionEntity
import com.spendsense.poco.data.repository.BatchImportSummary
import com.spendsense.poco.data.repository.CategorizeFeedback
import com.spendsense.poco.domain.parser.CategorizationResult
import com.spendsense.poco.domain.parser.ParsedMessage
import com.spendsense.poco.domain.parser.PaymentMethod
import com.spendsense.poco.domain.parser.RuleMatchType
import com.spendsense.poco.domain.parser.SystemCategoryIds
import com.spendsense.poco.domain.parser.TransactionType
import com.spendsense.poco.domain.util.Formatters
import com.spendsense.poco.sms.SmsHistoryImporter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class MonthSelection(val year: Int, val monthZeroBased: Int) {
    fun previous(): MonthSelection {
        return if (monthZeroBased == 0) MonthSelection(year - 1, 11)
        else MonthSelection(year, monthZeroBased - 1)
    }

    fun next(): MonthSelection {
        return if (monthZeroBased == 11) MonthSelection(year + 1, 0)
        else MonthSelection(year, monthZeroBased + 1)
    }

    val label: String get() = Formatters.formatMonthLabel(year, monthZeroBased)
    val shortLabel: String get() = Formatters.formatShortMonth(year, monthZeroBased)
}

data class CategoryStat(
    val category: CategoryEntity,
    val totalAmount: Double,
    val count: Int
)

data class MonthlySummary(
    val totalSpent: Double = 0.0,
    val totalIncome: Double = 0.0,
    val cashSpent: Double = 0.0,
    val digitalSpent: Double = 0.0,
    val netFlow: Double = 0.0,
    val unknownCountInMonth: Int = 0,
    val transactionCount: Int = 0,
    val categoryBreakdown: List<CategoryStat> = emptyList(),
    val monthTransactions: List<TransactionEntity> = emptyList()
)

data class UiBannerMessage(
    val text: String,
    val undoFeedback: CategorizeFeedback? = null
)

data class ParserPreviewState(
    val parsed: ParsedMessage? = null,
    val categorization: CategorizationResult? = null,
    val tested: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SpendSenseApp
    private val repository = app.repository
    val preferences = app.preferences

    private val nowCal = Calendar.getInstance()
    private val _selectedMonth = MutableStateFlow(
        MonthSelection(nowCal.get(Calendar.YEAR), nowCal.get(Calendar.MONTH))
    )
    val selectedMonth: StateFlow<MonthSelection> = _selectedMonth.asStateFlow()

    private val _isDarkMode = MutableStateFlow(preferences.isDarkModeForced)
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    private val _liveAlertsEnabled = MutableStateFlow(preferences.isLiveAlertsEnabled)
    val liveAlertsEnabled: StateFlow<Boolean> = _liveAlertsEnabled.asStateFlow()

    private val _includeTransfers = MutableStateFlow(preferences.includeTransfersInSpend)
    val includeTransfers: StateFlow<Boolean> = _includeTransfers.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _lastImportSummary = MutableStateFlow<BatchImportSummary?>(null)
    val lastImportSummary: StateFlow<BatchImportSummary?> = _lastImportSummary.asStateFlow()

    private val _parserPreview = MutableStateFlow(ParserPreviewState())
    val parserPreview: StateFlow<ParserPreviewState> = _parserPreview.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<UiBannerMessage>(extraBufferCapacity = 4)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val categories: StateFlow<List<CategoryEntity>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categoryMap: StateFlow<Map<String, CategoryEntity>> = combine(categories) { (list) ->
        list.associateBy { it.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val allTransactions: StateFlow<List<TransactionEntity>> = repository.transactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unknownTransactions: StateFlow<List<TransactionEntity>> = repository.unknownTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unknownCount: StateFlow<Int> = repository.unknownCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val rules: StateFlow<List<CategoryRuleEntity>> = repository.rules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val demoCount: StateFlow<Int> = repository.demoCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val monthlySummary: StateFlow<MonthlySummary> = combine(
        allTransactions,
        categories,
        _selectedMonth,
        _includeTransfers
    ) { txList, catList, month, includeTransfers ->
        val (startMs, endMs) = Formatters.monthBounds(month.year, month.monthZeroBased)
        val catById = catList.associateBy { it.id }
        val inMonth = txList.filter { it.timestampMs in startMs..endMs }

        var spent = 0.0
        var income = 0.0
        var cashSpent = 0.0
        var digitalSpent = 0.0
        var unknownInMonth = 0
        val totalsByCat = mutableMapOf<String, Double>()
        val countByCat = mutableMapOf<String, Int>()

        for (tx in inMonth) {
            if (tx.categoryId == SystemCategoryIds.UNKNOWN) {
                unknownInMonth++
            }
            val cat = catById[tx.categoryId]
            val isTransfer = tx.categoryId == SystemCategoryIds.TRANSFERS

            if (tx.type == TransactionType.CREDIT) {
                if (!isTransfer) income += tx.amount
            } else {
                val excluded = isTransfer && !includeTransfers
                if (!excluded) {
                    spent += tx.amount
                    if (tx.paymentMethod == PaymentMethod.CASH) {
                        cashSpent += tx.amount
                    } else {
                        digitalSpent += tx.amount
                    }
                    totalsByCat[tx.categoryId] = (totalsByCat[tx.categoryId] ?: 0.0) + tx.amount
                    countByCat[tx.categoryId] = (countByCat[tx.categoryId] ?: 0) + 1
                }
            }
        }

        val breakdown = catList
            .filter { cat ->
                val amount = totalsByCat[cat.id] ?: 0.0
                amount > 0.0
            }
            .map { cat ->
                CategoryStat(
                    category = cat,
                    totalAmount = totalsByCat[cat.id] ?: 0.0,
                    count = countByCat[cat.id] ?: 0
                )
            }
            .sortedByDescending { it.totalAmount }

        MonthlySummary(
            totalSpent = spent,
            totalIncome = income,
            cashSpent = cashSpent,
            digitalSpent = digitalSpent,
            netFlow = income - spent,
            unknownCountInMonth = unknownInMonth,
            transactionCount = inMonth.size,
            categoryBreakdown = breakdown,
            monthTransactions = inMonth
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonthlySummary())

    fun previousMonth() {
        _selectedMonth.value = _selectedMonth.value.previous()
    }

    fun nextMonth() {
        _selectedMonth.value = _selectedMonth.value.next()
    }

    fun toggleDarkMode(enabled: Boolean) {
        preferences.isDarkModeForced = enabled
        _isDarkMode.value = enabled
    }

    fun toggleLiveAlerts(enabled: Boolean) {
        preferences.isLiveAlertsEnabled = enabled
        _liveAlertsEnabled.value = enabled
    }

    fun toggleIncludeTransfers(enabled: Boolean) {
        preferences.includeTransfersInSpend = enabled
        _includeTransfers.value = enabled
    }

    fun addManualTransaction(
        amount: Double,
        type: TransactionType,
        categoryId: String,
        merchant: String,
        paymentMethod: PaymentMethod,
        note: String,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            repository.addManualTransaction(
                amount = amount,
                type = type,
                categoryId = categoryId,
                merchant = merchant,
                paymentMethod = paymentMethod,
                note = note,
                timestampMs = timestampMs
            )
            val catName = categoryMap.value[categoryId]?.name ?: categoryId
            _snackbarEvents.emit(
                UiBannerMessage(
                    text = "Added ${Formatters.formatInr(amount)} to $catName (${if (paymentMethod == PaymentMethod.CASH) "Cash" else paymentMethod.name})"
                )
            )
        }
    }

    suspend fun countMatchingUnknowns(
        excludeTxId: Long,
        matchType: RuleMatchType,
        pattern: String
    ): Int = repository.countMatchingUnknowns(excludeTxId, matchType, pattern)

    fun categorizeTransaction(
        transaction: TransactionEntity,
        categoryId: String,
        displayMerchant: String,
        note: String,
        rememberRule: Boolean,
        matchType: RuleMatchType,
        rulePattern: String,
        applyToExistingUnknowns: Boolean
    ) {
        viewModelScope.launch {
            val feedback = repository.categorizeAndMaybeLearn(
                transaction = transaction,
                newCategoryId = categoryId,
                displayMerchant = displayMerchant,
                newNote = note,
                rememberForFuture = rememberRule,
                matchType = matchType,
                rulePattern = rulePattern,
                applyToExistingUnknowns = applyToExistingUnknowns
            )
            val catName = categoryMap.value[categoryId]?.name ?: categoryId
            val extra = buildString {
                if (feedback.learnedRulePattern != null) {
                    append(" • Rule saved for \"${feedback.learnedRulePattern}\"")
                }
                if (feedback.retroactiveUpdatedCount > 0) {
                    append(" (+${feedback.retroactiveUpdatedCount} similar updated)")
                }
            }
            _snackbarEvents.emit(
                UiBannerMessage(
                    text = "Saved to $catName$extra",
                    undoFeedback = feedback
                )
            )
        }
    }

    fun undoCategorize(feedback: CategorizeFeedback) {
        viewModelScope.launch {
            repository.undoCategorize(feedback)
            _snackbarEvents.emit(UiBannerMessage("Change undone"))
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
            _snackbarEvents.emit(UiBannerMessage("Transaction deleted"))
        }
    }

    fun markAsTransfer(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.updateTransaction(
                tx.copy(
                    categoryId = SystemCategoryIds.TRANSFERS,
                    matchReason = "Marked as self-transfer",
                    isReviewed = true
                )
            )
            _snackbarEvents.emit(UiBannerMessage("Moved to Transfers & Self"))
        }
    }

    fun createCategory(
        name: String,
        iconKey: String,
        colorHex: Long,
        monthlyBudget: Double?
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.saveCustomCategory(name, iconKey, colorHex, monthlyBudget)
            _snackbarEvents.emit(UiBannerMessage("Created category \"$name\""))
        }
    }

    fun updateBudget(categoryId: String, budget: Double?) {
        viewModelScope.launch {
            repository.updateCategoryBudget(categoryId, budget)
            _snackbarEvents.emit(
                UiBannerMessage(
                    if (budget == null || budget <= 0.0) "Budget cleared"
                    else "Monthly budget set to ${Formatters.formatInr(budget)}"
                )
            )
        }
    }

    fun deleteCustomCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCustomCategory(categoryId)
            _snackbarEvents.emit(UiBannerMessage("Category removed; entries moved to Unknown"))
        }
    }

    fun addManualRule(
        matchType: RuleMatchType,
        pattern: String,
        merchantAlias: String,
        categoryId: String
    ) {
        viewModelScope.launch {
            repository.upsertManualRule(matchType, pattern, merchantAlias, categoryId)
            val resolved = repository.reapplyRulesToUnknowns()
            val extra = if (resolved > 0) " • $resolved Unknown updated" else ""
            _snackbarEvents.emit(UiBannerMessage("Rule saved for \"$pattern\"$extra"))
        }
    }

    fun toggleRule(ruleId: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleRule(ruleId, enabled)
        }
    }

    fun deleteRule(ruleId: Long) {
        viewModelScope.launch {
            repository.deleteRule(ruleId)
            _snackbarEvents.emit(UiBannerMessage("Rule deleted"))
        }
    }

    fun reapplyAllRules() {
        viewModelScope.launch {
            val count = repository.reapplyRulesToUnknowns()
            _snackbarEvents.emit(
                UiBannerMessage(
                    if (count > 0) "Auto-categorized $count Unknown transaction(s)"
                    else "No Unknown entries matched current rules"
                )
            )
        }
    }

    fun importPastSms(context: Context, daysBack: Int) {
        if (_isImporting.value) return
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val summary = SmsHistoryImporter.importPastSms(context, repository, daysBack)
                preferences.lastSmsImportMs = System.currentTimeMillis()
                _lastImportSummary.value = summary
                _snackbarEvents.emit(
                    UiBannerMessage(
                        "Imported ${summary.newlyImported} txns (${summary.autoCategorized} categorized, ${summary.needsReview} Unknown)"
                    )
                )
            } catch (e: SecurityException) {
                _snackbarEvents.emit(UiBannerMessage("SMS permission needed to import past messages"))
            } catch (e: Exception) {
                _snackbarEvents.emit(UiBannerMessage("Import error: ${e.localizedMessage ?: "unknown"}"))
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            val count = repository.loadDemoData()
            _snackbarEvents.emit(
                UiBannerMessage(
                    if (count > 0) "Loaded $count demo entries (incl. Steam, Swiggy & Unknown UPIs)"
                    else "Demo data is already loaded"
                )
            )
        }
    }

    fun clearDemoData() {
        viewModelScope.launch {
            repository.clearDemoData()
            _snackbarEvents.emit(UiBannerMessage("Demo entries removed"))
        }
    }

    fun testMessageParser(rawText: String, sender: String) {
        viewModelScope.launch {
            val (parsed, cat) = repository.previewTestMessage(rawText, sender)
            _parserPreview.value = ParserPreviewState(parsed = parsed, categorization = cat, tested = true)
        }
    }

    fun ingestTestMessageNow(rawText: String, sender: String) {
        viewModelScope.launch {
            val res = repository.ingestIncomingMessage(rawText, sender, System.currentTimeMillis())
            if (res.inserted) {
                val catName = categoryMap.value[res.categoryId]?.name ?: res.categoryId
                _snackbarEvents.emit(
                    UiBannerMessage("Saved ${Formatters.formatInr(res.amount)} → $catName")
                )
            } else {
                _snackbarEvents.emit(UiBannerMessage("Not added (ignored non-transaction or duplicate)"))
            }
        }
    }

    suspend fun exportCsv(): String = repository.buildCsvExport()

    fun notifyMessage(text: String) {
        viewModelScope.launch {
            _snackbarEvents.emit(UiBannerMessage(text))
        }
    }
}
