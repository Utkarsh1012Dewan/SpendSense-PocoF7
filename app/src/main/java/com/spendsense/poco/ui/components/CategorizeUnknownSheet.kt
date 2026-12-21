package com.spendsense.poco.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.spendsense.poco.data.db.CategoryEntity
import com.spendsense.poco.data.db.TransactionEntity
import com.spendsense.poco.domain.parser.RuleMatchType
import com.spendsense.poco.domain.parser.SystemCategoryIds
import com.spendsense.poco.domain.parser.TransactionSource
import com.spendsense.poco.domain.parser.TransactionType
import com.spendsense.poco.domain.util.Formatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategorizeUnknownSheet(
    transaction: TransactionEntity,
    categories: List<CategoryEntity>,
    countMatchingUnknowns: suspend (excludeId: Long, matchType: RuleMatchType, pattern: String) -> Int,
    onDismiss: () -> Unit,
    onSave: (
        categoryId: String,
        displayMerchant: String,
        note: String,
        rememberRule: Boolean,
        matchType: RuleMatchType,
        rulePattern: String,
        applyToExistingUnknowns: Boolean
    ) -> Unit,
    onDelete: () -> Unit,
    onRequestCreateCategory: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectableCategories = remember(categories) {
        categories.filter { it.id != SystemCategoryIds.UNKNOWN }
    }
    val wasUnknown = transaction.categoryId == SystemCategoryIds.UNKNOWN
    val hasAddress = transaction.payeeAddress.isNotBlank() && transaction.source != TransactionSource.MANUAL_CASH

    var displayMerchant by remember(transaction.id) { mutableStateOf(transaction.merchant) }
    var note by remember(transaction.id) { mutableStateOf(transaction.note) }
    var selectedCategoryId by remember(transaction.id) {
        mutableStateOf(
            if (wasUnknown) SystemCategoryIds.GROCERIES else transaction.categoryId
        )
    }
    var rememberRule by remember(transaction.id) {
        mutableStateOf(hasAddress && wasUnknown)
    }
    var matchType by remember(transaction.id) {
        mutableStateOf(
            if (transaction.payeeAddress.isNotBlank()) RuleMatchType.EXACT_ADDRESS
            else RuleMatchType.MERCHANT_CONTAINS
        )
    }
    var rulePattern by remember(transaction.id) {
        mutableStateOf(
            transaction.payeeAddress.ifBlank { transaction.rawMerchant.ifBlank { transaction.merchant } }
        )
    }
    var applyRetroactively by remember(transaction.id) { mutableStateOf(true) }
    var otherMatchCount by remember(transaction.id) { mutableIntStateOf(0) }
    var showRawMessage by remember { mutableStateOf(wasUnknown) }

    LaunchedEffect(rememberRule, matchType, rulePattern) {
        otherMatchCount = if (rememberRule && rulePattern.trim().length >= 2) {
            countMatchingUnknowns(transaction.id, matchType, rulePattern)
        } else {
            0
        }
    }

    val selectedCategoryName = selectableCategories.firstOrNull { it.id == selectedCategoryId }?.name ?: "Category"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (wasUnknown) "Categorize & Remember" else "Edit Transaction",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${Formatters.formatDateTime(transaction.timestampMs)} • ${transaction.accountHint}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Summary strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Formatters.formatInr(
                                transaction.amount,
                                showSign = true,
                                isCredit = transaction.type == TransactionType.CREDIT
                            ),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (transaction.type == TransactionType.CREDIT) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Text(
                            text = methodShortLabel(transaction.paymentMethod, transaction.source),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (transaction.payeeAddress.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Address / ID: ${transaction.payeeAddress}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    if (transaction.matchReason.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = transaction.matchReason,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (transaction.rawMessage.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showRawMessage = !showRawMessage }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (showRawMessage) "Hide original message" else "View original message",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = if (showRawMessage) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        AnimatedVisibility(visible = showRawMessage) {
                            Text(
                                text = transaction.rawMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(10.dp)
                            )
                        }
                    }
                }
            }

            // Friendly merchant name
            OutlinedTextField(
                value = displayMerchant,
                onValueChange = { displayMerchant = it },
                label = { Text("Where did you pay? (Display name)") },
                placeholder = { Text("e.g. Sharma Kirana Store, Local Gym") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Category picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Assign Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onRequestCreateCategory) {
                        Text("+ New Category")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectableCategories.forEach { cat ->
                        val selected = selectedCategoryId == cat.id
                        val accent = Color(cat.colorHex)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) accent.copy(alpha = 0.24f)
                                    else MaterialTheme.colorScheme.surfaceContainer
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedCategoryId = cat.id }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = iconForKey(cat.iconKey),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Smart Learning Rule card (ONLY for non-cash or whenever user wants to train)
            if (transaction.source != TransactionSource.MANUAL_CASH) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (rememberRule) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (rememberRule) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(18.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Remember for next time",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Auto-categorize future messages to this address",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = rememberRule,
                                onCheckedChange = { rememberRule = it }
                            )
                        }

                        AnimatedVisibility(visible = rememberRule) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        RuleMatchType.EXACT_ADDRESS to "Exact address",
                                        RuleMatchType.MERCHANT_CONTAINS to "Merchant contains",
                                        RuleMatchType.KEYWORD_CONTAINS to "Message keyword"
                                    ).forEach { (typeOpt, label) ->
                                        FilterChip(
                                            selected = matchType == typeOpt,
                                            onClick = {
                                                matchType = typeOpt
                                                if (typeOpt == RuleMatchType.EXACT_ADDRESS && transaction.payeeAddress.isNotBlank()) {
                                                    rulePattern = transaction.payeeAddress
                                                } else if (typeOpt == RuleMatchType.MERCHANT_CONTAINS) {
                                                    rulePattern = transaction.rawMerchant.ifBlank { transaction.merchant }
                                                }
                                            },
                                            label = { Text(label) }
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = rulePattern,
                                    onValueChange = { rulePattern = it },
                                    label = { Text("Match value") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text(
                                    text = "Future payments matching \"${rulePattern.trim().ifBlank { "…" }}\" → $selectedCategoryName" +
                                        if (displayMerchant.isNotBlank()) " as \"${displayMerchant.trim()}\"" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                if (otherMatchCount > 0) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { applyRetroactively = !applyRetroactively }
                                    ) {
                                        Checkbox(
                                            checked = applyRetroactively,
                                            onCheckedChange = { applyRetroactively = it }
                                        )
                                        Text(
                                            text = "Also categorize $otherMatchCount other matching Unknown payment(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSave(
                        selectedCategoryId,
                        displayMerchant,
                        note,
                        rememberRule,
                        matchType,
                        rulePattern,
                        applyRetroactively && otherMatchCount > 0
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (rememberRule && rulePattern.trim().length >= 2) {
                        "Save to $selectedCategoryName & Remember"
                    } else {
                        "Save to $selectedCategoryName"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
