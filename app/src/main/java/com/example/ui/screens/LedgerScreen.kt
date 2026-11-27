package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Donation
import com.example.data.Expense
import com.example.ui.CanopyDashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LiveTransparencyBanner
import com.example.ui.components.PhotoProofImage
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.LedgerTextStyles
import com.example.ui.theme.TerracottaTertiary
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldBg
import com.example.util.Formatters

private enum class LedgerFilter(val label: String) {
    ALL("All Ledger"),
    DONATIONS("Donations In"),
    EXPENSES("Expenses Out")
}

private sealed interface LedgerRowItem {
    val sortSeconds: Long
    val key: String

    data class Inflow(val donation: Donation) : LedgerRowItem {
        override val sortSeconds: Long = donation.createdAt?.seconds ?: 0L
        override val key: String = "in_${donation.id}"
    }

    data class Outflow(val expense: Expense) : LedgerRowItem {
        override val sortSeconds: Long = expense.createdAt?.seconds ?: 0L
        override val key: String = "out_${expense.id}"
    }
}

@Composable
fun LedgerScreen(
    data: CanopyDashboardData
) {
    var filter by remember { mutableStateOf(LedgerFilter.ALL) }
    var selectedExpense by remember { mutableStateOf<Expense?>(null) }

    val rows = remember(data.donations, data.expenses, filter) {
        val list = when (filter) {
            LedgerFilter.ALL -> {
                data.donations.map { LedgerRowItem.Inflow(it) } +
                    data.expenses.map { LedgerRowItem.Outflow(it) }
            }
            LedgerFilter.DONATIONS -> data.donations.map { LedgerRowItem.Inflow(it) }
            LedgerFilter.EXPENSES -> data.expenses.map { LedgerRowItem.Outflow(it) }
        }
        list.sortedByDescending { it.sortSeconds }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiveTransparencyBanner(summary = data.summary)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Auditable Financial History",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Immutable record of every rupee received and every QR-verified institutional expense.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedgerFilter.entries.forEach { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text(option.label) }
                        )
                    }
                }
            }
        }

        if (rows.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.AccountBalance,
                    title = "Ledger Awaits First Transaction",
                    description = "Donations and QR-verified vendor expenses will appear here in real time with receipts and audit metadata.",
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        } else {
            items(rows, key = { it.key }) { item ->
                when (item) {
                    is LedgerRowItem.Inflow -> DonationReceiptCard(
                        donation = item.donation,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                    is LedgerRowItem.Outflow -> ExpenseAuditCard(
                        expense = item.expense,
                        onViewReceipt = { selectedExpense = item.expense },
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }
        }
    }

    selectedExpense?.let { expense ->
        ExpenseReceiptAuditDialog(
            expense = expense,
            onDismiss = { selectedExpense = null }
        )
    }
}

@Composable
fun ExpenseAuditCard(
    expense: Expense,
    onViewReceipt: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = expense.vendorName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${expense.resolvedPurposeCategory.label} • ${expense.driveTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "-${Formatters.rupees(expense.amountRupees)}",
                    style = LedgerTextStyles.MonoAmount,
                    color = TerracottaTertiary
                )
            }

            Text(
                text = expense.purposeDescription,
                style = MaterialTheme.typography.bodyMedium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPillBadge(
                    text = expense.resolvedPayeeCategory.label,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
                if (expense.qrVerified) {
                    StatusPillBadge(
                        text = "QR Verified",
                        containerColor = VerifiedEmeraldBg,
                        contentColor = VerifiedEmerald,
                        icon = Icons.Outlined.QrCode2
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Bill: ${expense.billNumber}",
                        style = LedgerTextStyles.MonoCode,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.dateTime(expense.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = onViewReceipt) {
                    Icon(Icons.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Receipt & QR")
                }
            }
        }
    }
}

@Composable
private fun ExpenseReceiptAuditDialog(
    expense: Expense,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Expense Proof & QR Audit", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close receipt")
                    }
                }

                PhotoProofImage(
                    photoData = expense.receiptPhotoData,
                    contentDescription = "Bill receipt photo for ${expense.billNumber}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(16.dp))
                )

                AuditDetailRow("Amount Paid", Formatters.rupees(expense.amountRupees))
                AuditDetailRow("Payee Vendor", expense.vendorName)
                AuditDetailRow("Institution Type", expense.resolvedPayeeCategory.label)
                AuditDetailRow("Purpose Category", expense.resolvedPurposeCategory.label)
                AuditDetailRow("Purpose Details", expense.purposeDescription)
                AuditDetailRow("Linked Plantation", expense.driveTitle)
                AuditDetailRow("Bill / Invoice #", expense.billNumber)
                AuditDetailRow("Logged By Officer", expense.adminName)
                AuditDetailRow("Timestamp", Formatters.dateTime(expense.createdAt))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VerifiedEmeraldBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Verified, contentDescription = null, tint = VerifiedEmerald, modifier = Modifier.size(16.dp))
                            Text("Verified Payment QR Payload", style = MaterialTheme.typography.titleSmall, color = VerifiedEmerald)
                        }
                        Text(
                            text = expense.qrPayload,
                            style = LedgerTextStyles.MonoCode,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.58f)
        )
    }
}
