package com.spendsense.poco.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.spendsense.poco.data.db.CategoryEntity
import com.spendsense.poco.data.db.TransactionEntity
import com.spendsense.poco.domain.parser.SystemCategoryIds
import com.spendsense.poco.domain.util.Formatters
import com.spendsense.poco.ui.components.CategoryIconBadge
import com.spendsense.poco.ui.components.EmptyStateCard
import com.spendsense.poco.ui.components.TransactionRowCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDetailScreen(
    category: CategoryEntity,
    transactions: List<TransactionEntity>,
    onBack: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    onUpdateBudget: (Double?) -> Unit,
    onDeleteCustomCategory: () -> Unit
) {
    var showBudgetDialog by remember { mutableStateOf(false) }
    val totalAllTime = transactions.sumOf { it.amount }
    val topMerchants = remember(transactions) {
        transactions.groupBy { it.merchant }
            .mapValues { (_, list) -> list.sumOf { it.amount } to list.size }
            .entries
            .sortedByDescending { it.value.first }
            .take(5)
    }
    val accent = Color(category.colorHex)
    val isCoreDefault = category.id in setOf(
        SystemCategoryIds.FOOD, SystemCategoryIds.GROCERIES, SystemCategoryIds.HEALTH,
        SystemCategoryIds.GAMING, SystemCategoryIds.SHOPPING, SystemCategoryIds.TRANSPORT,
        SystemCategoryIds.BILLS, SystemCategoryIds.ENTERTAINMENT, SystemCategoryIds.CASH_ATM,
        SystemCategoryIds.EDUCATION, SystemCategoryIds.TRANSFERS, SystemCategoryIds.INCOME,
        SystemCategoryIds.UNKNOWN
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = { Text(category.name) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showBudgetDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit budget")
                    }
                    if (!category.isSystem && !isCoreDefault) {
                        IconButton(onClick = {
                            onDeleteCustomCategory()
                            onBack()
                        }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete category",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryIconBadge(category = category, size = 52.dp, iconSize = 26.dp)
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(
                                    "Total in ${category.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    Formatters.formatInr(totalAllTime),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                                Text(
                                    "${transactions.size} recorded transaction(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        val budget = category.monthlyBudget
                        if (budget != null && budget > 0.0) {
                            val pct = (totalAllTime / budget).toFloat().coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Monthly budget", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        "${Formatters.formatInr(totalAllTime)} / ${Formatters.formatInr(budget)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (totalAllTime > budget) MaterialTheme.colorScheme.error else accent
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { pct },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape),
                                    color = if (totalAllTime > budget) MaterialTheme.colorScheme.error else accent,
                                    trackColor = accent.copy(alpha = 0.16f)
                                )
                            }
                        }
                    }
                }
            }

            if (topMerchants.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Top Places / Merchants",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            topMerchants.forEach { (merchant, pair) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "$merchant (${pair.second})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        Formatters.formatInr(pair.first),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (transactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = "Nothing here yet",
                        subtitle = "Payments auto-matched to ${category.name} (like Steam for Video Gaming) or assigned manually will show up here."
                    )
                }
            } else {
                items(transactions, key = { it.id }) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        category = category,
                        onClick = { onTransactionClick(tx) }
                    )
                }
            }
        }
    }

    if (showBudgetDialog) {
        var input by remember {
            mutableStateOf(category.monthlyBudget?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "")
        }
        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            title = { Text("Budget for ${category.name}") },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw ->
                        val f = raw.filter { it.isDigit() || it == '.' }
                        if (f.count { it == '.' } <= 1) input = f
                    },
                    label = { Text("Monthly Budget ₹ (leave blank to clear)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateBudget(input.toDoubleOrNull())
                    showBudgetDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showBudgetDialog = false }) { Text("Cancel") }
            }
        )
    }
}
