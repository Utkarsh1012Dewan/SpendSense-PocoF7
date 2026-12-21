package com.spendsense.poco.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.spendsense.poco.data.db.CategoryEntity
import com.spendsense.poco.data.db.TransactionEntity
import com.spendsense.poco.domain.parser.PaymentMethod
import com.spendsense.poco.domain.parser.TransactionSource
import com.spendsense.poco.domain.parser.TransactionType
import com.spendsense.poco.domain.util.Formatters
import com.spendsense.poco.ui.components.EmptyStateCard
import com.spendsense.poco.ui.components.TransactionRowCard

private enum class ActivityFilter(val label: String) {
    ALL("All"),
    EXPENSES("Expenses"),
    INCOME("Income"),
    CASH("Cash"),
    UPI("UPI"),
    CARD("Cards")
}

@Composable
fun ActivityScreen(
    transactions: List<TransactionEntity>,
    categoryMap: Map<String, CategoryEntity>,
    onTransactionClick: (TransactionEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(ActivityFilter.ALL) }

    val filtered = remember(transactions, searchQuery, activeFilter, categoryMap) {
        val q = searchQuery.trim().lowercase()
        transactions.filter { tx ->
            val filterOk = when (activeFilter) {
                ActivityFilter.ALL -> true
                ActivityFilter.EXPENSES -> tx.type == TransactionType.DEBIT
                ActivityFilter.INCOME -> tx.type == TransactionType.CREDIT
                ActivityFilter.CASH -> tx.paymentMethod == PaymentMethod.CASH || tx.source == TransactionSource.MANUAL_CASH
                ActivityFilter.UPI -> tx.paymentMethod == PaymentMethod.UPI
                ActivityFilter.CARD -> tx.paymentMethod == PaymentMethod.CREDIT_CARD || tx.paymentMethod == PaymentMethod.DEBIT_CARD
            }
            if (!filterOk) return@filter false
            if (q.isEmpty()) return@filter true
            val catName = categoryMap[tx.categoryId]?.name.orEmpty().lowercase()
            tx.merchant.lowercase().contains(q) ||
                tx.payeeAddress.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                catName.contains(q) ||
                tx.rawMessage.lowercase().contains(q) ||
                tx.accountHint.lowercase().contains(q)
        }
    }

    val grouped = remember(filtered) {
        filtered.groupBy { Formatters.formatDateGroupLabel(it.timestampMs) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column {
                Text(
                    "Activity",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    "${filtered.size} matching transaction(s) • Tap any row to edit or learn a rule",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search Steam, Swiggy, UPI address, note…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActivityFilter.entries.forEach { f ->
                    FilterChip(
                        selected = activeFilter == f,
                        onClick = { activeFilter = f },
                        label = { Text(f.label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = "No matching entries",
                    subtitle = "Try clearing your search filter, adding a cash spend, or connecting Google Messages."
                )
            }
        } else {
            grouped.forEach { (dateLabel, itemsInDay) ->
                item(key = "hdr_$dateLabel") {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                    )
                }
                items(itemsInDay, key = { it.id }) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        category = categoryMap[tx.categoryId],
                        onClick = { onTransactionClick(tx) }
                    )
                }
            }
        }
    }
}
