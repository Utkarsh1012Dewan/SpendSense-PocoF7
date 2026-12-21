package com.spendsense.poco.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spendsense.poco.data.db.CategoryEntity
import com.spendsense.poco.data.db.TransactionEntity
import com.spendsense.poco.domain.parser.SystemCategoryIds
import com.spendsense.poco.domain.util.Formatters
import com.spendsense.poco.ui.components.CategoryIconBadge
import com.spendsense.poco.ui.viewmodel.MonthSelection

@Composable
fun CategoriesScreen(
    selectedMonth: MonthSelection,
    categories: List<CategoryEntity>,
    monthTransactions: List<TransactionEntity>,
    onCategoryClick: (String) -> Unit,
    onAddCategoryClick: () -> Unit
) {
    val totals = monthTransactions.groupBy { it.categoryId }
        .mapValues { (_, list) -> list.sumOf { it.amount } to list.size }

    val orderedCategories = categories.sortedWith(
        compareBy<CategoryEntity> {
            when (it.id) {
                SystemCategoryIds.UNKNOWN -> 2
                SystemCategoryIds.INCOME, SystemCategoryIds.TRANSFERS -> 1
                else -> 0
            }
        }.thenByDescending { totals[it.id]?.first ?: 0.0 }
            .thenBy { it.sortOrder }
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(2) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Categories",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "${selectedMonth.label} • Tap any section (e.g. Video Gaming)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onAddCategoryClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                    Text(" New", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        items(orderedCategories, key = { it.id }) { cat ->
            val (spent, count) = totals[cat.id] ?: (0.0 to 0)
            val accent = Color(cat.colorHex)
            val budget = cat.monthlyBudget
            val overBudget = budget != null && budget > 0 && spent > budget

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (overBudget) 1.dp else 0.dp,
                        color = if (overBudget) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                        else Color.Transparent,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onCategoryClick(cat.id) }
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        CategoryIconBadge(category = cat, size = 40.dp, iconSize = 20.dp)
                        if (count > 0) {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Column {
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = Formatters.formatInr(spent),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (spent > 0) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (budget != null && budget > 0.0) {
                        val progress = (spent / budget).toFloat().coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape),
                                color = if (overBudget) MaterialTheme.colorScheme.error else accent,
                                trackColor = accent.copy(alpha = 0.15f)
                            )
                            Text(
                                text = "Budget: ${Formatters.formatInr(budget)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (overBudget) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
