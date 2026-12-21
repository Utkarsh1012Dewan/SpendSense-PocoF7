package com.spendsense.poco.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spendsense.poco.data.db.CategoryEntity
import com.spendsense.poco.data.db.CategoryRuleEntity
import com.spendsense.poco.domain.parser.RuleMatchType
import com.spendsense.poco.domain.parser.SystemCategoryIds
import com.spendsense.poco.ui.components.CategoryIconBadge
import com.spendsense.poco.ui.components.EmptyStateCard

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(
    rules: List<CategoryRuleEntity>,
    categories: List<CategoryEntity>,
    onBack: () -> Unit,
    onAddRule: (RuleMatchType, String, String, String) -> Unit,
    onToggleRule: (Long, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit
) {
    val categoryMap = remember(categories) { categories.associateBy { it.id } }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = { Text("Learned Rules (${rules.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add rule")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    "These rules run FIRST whenever a new Google Messages payment arrives — overriding built-in keywords.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (rules.isEmpty()) {
                item {
                    Spacer(Modifier.height(10.dp))
                    EmptyStateCard(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "No learned rules yet",
                        subtitle = "Categorize any payment from the Unknown inbox with \"Remember for next time\" enabled, or tap + to add your own rule.",
                        action = {
                            Button(onClick = { showAddDialog = true }) {
                                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Manual Rule")
                            }
                        }
                    )
                }
            } else {
                items(rules, key = { it.id }) { rule ->
                    val cat = categoryMap[rule.categoryId]
                    val accent = Color(cat?.colorHex ?: 0xFF34D399)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryIconBadge(category = cat, size = 40.dp, iconSize = 20.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.pattern,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = buildString {
                                        append(cat?.name ?: rule.categoryId)
                                        if (rule.merchantAlias.isNotBlank()) {
                                            append(" • \"${rule.merchantAlias}\"")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accent,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${ruleMatchLabel(rule.matchType)} • Matched ${rule.hitCount}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = rule.isEnabled,
                                onCheckedChange = { onToggleRule(rule.id, it) }
                            )
                            IconButton(onClick = { onDeleteRule(rule.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete rule",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var matchType by remember { mutableStateOf(RuleMatchType.EXACT_ADDRESS) }
        var pattern by remember { mutableStateOf("") }
        var alias by remember { mutableStateOf("") }
        var selectedCat by remember { mutableStateOf(SystemCategoryIds.GROCERIES) }
        val selectable = categories.filter { it.id != SystemCategoryIds.UNKNOWN }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Auto-Category Rule") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RuleMatchType.entries.forEach { t ->
                            FilterChip(
                                selected = matchType == t,
                                onClick = { matchType = t },
                                label = { Text(ruleMatchLabel(t)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = pattern,
                        onValueChange = { pattern = it },
                        label = { Text("Address / Merchant / Keyword") },
                        placeholder = { Text("e.g. gym.fit@okicici or local cafe") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = alias,
                        onValueChange = { alias = it },
                        label = { Text("Display Name (optional)") },
                        placeholder = { Text("e.g. Iron House Gym") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Category", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        selectable.forEach { cat ->
                            FilterChip(
                                selected = selectedCat == cat.id,
                                onClick = { selectedCat = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddRule(matchType, pattern, alias, selectedCat)
                        showAddDialog = false
                    },
                    enabled = pattern.trim().length >= 2
                ) { Text("Save Rule") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun ruleMatchLabel(type: RuleMatchType): String = when (type) {
    RuleMatchType.EXACT_ADDRESS -> "Exact address"
    RuleMatchType.MERCHANT_CONTAINS -> "Merchant contains"
    RuleMatchType.KEYWORD_CONTAINS -> "Message keyword"
}
