package com.spendsense.poco.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.spendsense.poco.domain.parser.PaymentMethod
import com.spendsense.poco.domain.parser.RuleMatchType
import com.spendsense.poco.domain.parser.TransactionSource
import com.spendsense.poco.domain.parser.TransactionType

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val monthlyBudget: Double? = null,
    val isSystem: Boolean = false,
    val excludeFromSpendTotals: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["dedupeKey"], unique = true),
        Index(value = ["categoryId"]),
        Index(value = ["timestampMs"]),
        Index(value = ["payeeAddress"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amount: Double,
    val type: TransactionType,
    val categoryId: String,
    val merchant: String,
    val rawMerchant: String,
    val payeeAddress: String,
    val paymentMethod: PaymentMethod,
    val accountHint: String,
    val source: TransactionSource,
    val rawMessage: String = "",
    val sender: String = "",
    val referenceId: String? = null,
    val balanceAfter: Double? = null,
    val note: String = "",
    val matchReason: String = "",
    val matchedRuleId: Long? = null,
    val isReviewed: Boolean = false,
    val isDemo: Boolean = false,
    val timestampMs: Long,
    val dedupeKey: String
)

@Entity(
    tableName = "category_rules",
    indices = [
        Index(value = ["matchType", "pattern"], unique = true)
    ]
)
data class CategoryRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val matchType: RuleMatchType,
    val pattern: String,         // normalized lowercase key (e.g. "sharmakirans@okaxis" or "new cafe")
    val merchantAlias: String,   // friendly name shown when this rule matches (e.g. "Sharma Kirana")
    val categoryId: String,
    val isEnabled: Boolean = true,
    val hitCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)
