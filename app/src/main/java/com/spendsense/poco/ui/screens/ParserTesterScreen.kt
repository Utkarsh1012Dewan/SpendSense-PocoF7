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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturb
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.spendsense.poco.domain.parser.SystemCategoryIds
import com.spendsense.poco.domain.util.Formatters
import com.spendsense.poco.ui.components.CategoryIconBadge
import com.spendsense.poco.ui.viewmodel.ParserPreviewState

private val PRESETS = listOf(
    Triple("Steam", "AX-HDFCBK", "Alert: You've spent Rs.1,499.00 on HDFC Bank Card x4821 at STEAM GAMES on 21-12-2026. Avl limit Rs.42000.00"),
    Triple("Unknown UPI", "VK-HDFCBK", "Sent Rs.340.00 from HDFC Bank A/C *4821 To sharmakirans@okaxis On 21/12/26 Ref 635588991122"),
    Triple("Zomato", "JD-ICICIB", "ICICI Bank Acct XX567 debited for Rs 425.00 on 21-Dec-26; ZOMATO credited. UPI:635599887766."),
    Triple("Instamart", "VK-HDFCBK", "Rs.612.00 debited from a/c **4821 to VPA swiggyinstamart@icici (UPI Ref No 635577112233). Avl Bal Rs.19,200.00"),
    Triple("Apollo", "VK-SBIUPI", "Dear UPI user A/C X8901 debited by 280.00 on date 21Dec26 trf to APOLLO PHARMACY Refno 635500112299."),
    Triple("OTP (Ignored)", "VK-HDFCBK", "Your OTP for HDFC Bank txn of Rs.2,499.00 at AMAZON is 482910. Valid for 5 mins. Do not share.")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParserTesterScreen(
    previewState: ParserPreviewState,
    categoryMap: Map<String, CategoryEntity>,
    onBack: () -> Unit,
    onTestMessage: (String, String) -> Unit,
    onIngestMessage: (String, String) -> Unit
) {
    var sender by remember { mutableStateOf(PRESETS.first().second) }
    var message by remember { mutableStateOf(PRESETS.first().third) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = { Text("Message Parser Tester") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    "Test any bank/UPI SMS or tap a preset below to verify how SpendSense extracts the amount, payment address, and category — including your learned rules!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PRESETS.forEach { (label, s, body) ->
                        FilterChip(
                            selected = message == body,
                            onClick = {
                                sender = s
                                message = body
                                onTestMessage(body, s)
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = sender,
                    onValueChange = { sender = it },
                    label = { Text("Sender ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message Text") },
                    minLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onTestMessage(message, sender) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Preview Parse")
                    }
                    OutlinedButton(
                        onClick = { onIngestMessage(message, sender) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Log to App")
                    }
                }
            }

            if (previewState.tested) {
                item {
                    val parsed = previewState.parsed
                    val catResult = previewState.categorization
                    if (parsed == null || catResult == null) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DoNotDisturb,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column {
                                    Text("Ignored (Not a completed transaction)", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "OTPs, failed txns, promos, reminders & personal messages are filtered out automatically.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        val cat = categoryMap[catResult.categoryId]
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CategoryIconBadge(category = cat, size = 46.dp, iconSize = 22.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = catResult.displayMerchant,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "→ ${cat?.name ?: catResult.categoryId}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(cat?.colorHex ?: 0xFFFBBF24),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(
                                        text = Formatters.formatInr(parsed.amount),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                DetailLine("Type", parsed.type.name)
                                DetailLine("Payment Mode", "${parsed.paymentMethod.name} (${parsed.accountHint})")
                                DetailLine("Match Key / Address", parsed.payeeAddress.ifBlank { "(none)" })
                                if (parsed.referenceId != null) DetailLine("Reference / UTR", parsed.referenceId)
                                if (parsed.balanceAfter != null) DetailLine("Balance After", Formatters.formatInr(parsed.balanceAfter))
                                DetailLine("Why this category?", catResult.matchReason)
                                if (catResult.categoryId == SystemCategoryIds.UNKNOWN) {
                                    Text(
                                        "Tip: Tap \"Log to App\" to send this to Unknown, categorize it once, then test again — your learned rule will catch it!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            if (catResult.isLearnedRule) "Matched your learned rule!" else "Auto-categorized by built-in engine",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
    }
}
