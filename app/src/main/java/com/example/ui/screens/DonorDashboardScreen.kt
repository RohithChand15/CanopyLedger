package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Donation
import com.example.data.DonorType
import com.example.data.PaymentMethod
import com.example.ui.CanopyDashboardData
import com.example.ui.components.AuditRuleNoticeCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LiveTransparencyBanner
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.LedgerTextStyles
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldBg
import com.example.util.Formatters
import com.example.util.RUPEES_PER_TREE
import kotlin.math.max

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DonorDashboardScreen(
    data: CanopyDashboardData,
    currentUserId: String,
    defaultDisplayName: String,
    isSubmitting: Boolean,
    onSubmitDonation: (
        donorDisplayName: String,
        donorType: DonorType,
        companyName: String?,
        amountRupees: Long,
        paymentMethod: PaymentMethod,
        campaignTitle: String,
        note: String?,
        onSuccess: (String) -> Unit
    ) -> Unit,
    onNavigateToTrees: () -> Unit
) {
    val profile = data.userProfile
    var donorType by remember(profile?.accountType) {
        mutableStateOf(profile?.resolvedAccountType ?: DonorType.INDIVIDUAL)
    }
    var donorName by remember(profile?.displayName, defaultDisplayName) {
        mutableStateOf(profile?.displayName?.takeIf { it.isNotBlank() } ?: defaultDisplayName)
    }
    var companyName by remember(profile?.companyName) {
        mutableStateOf(profile?.companyName.orEmpty())
    }
    var amountInput by remember { mutableStateOf("1500") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.UPI) }
    var campaignTitle by remember { mutableStateOf("Native Watershed Restoration") }
    var noteInput by remember { mutableStateOf("") }
    var localValidationError by remember { mutableStateOf<String?>(null) }
    var lastConfirmedTxn by remember { mutableStateOf<String?>(null) }

    val myDonations = remember(data.donations, currentUserId) {
        data.donations.filter { it.donorId == currentUserId }
    }
    val myTotalAmount = remember(myDonations) { myDonations.sumOf { it.amountRupees } }
    val myTotalTrees = remember(myDonations) { myDonations.sumOf { it.treesFunded } }

    val parsedAmount = amountInput.trim().toLongOrNull() ?: 0L
    val estimatedTrees = if (parsedAmount > 0L) max(1L, parsedAmount / RUPEES_PER_TREE) else 0L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LiveTransparencyBanner(summary = data.summary)

                AuditRuleNoticeCard(
                    title = "100% Auditable Pledge Protection",
                    body = stringResource(R.string.rule_no_personal_accounts)
                )

                // Donor Impact Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryMiniCard(
                        label = "Your Contributions",
                        value = Formatters.rupees(myTotalAmount),
                        sub = "${myDonations.size} receipts",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMiniCard(
                        label = "Trees You Funded",
                        value = Formatters.count(myTotalTrees),
                        sub = "₹$RUPEES_PER_TREE / tree est.",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Donation Form Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VolunteerActivism,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Contribute to Tree Plantation",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            DonorType.entries.forEachIndexed { index, type ->
                                SegmentedButton(
                                    selected = donorType == type,
                                    onClick = {
                                        donorType = type
                                        if (type == DonorType.COMPANY && paymentMethod == PaymentMethod.UPI) {
                                            paymentMethod = PaymentMethod.CORPORATE_CSR
                                        }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = DonorType.entries.size
                                    ),
                                    icon = {
                                        Icon(
                                            imageVector = if (type == DonorType.INDIVIDUAL) Icons.Outlined.Person else Icons.Outlined.Business,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                ) {
                                    Text(if (type == DonorType.INDIVIDUAL) "Individual" else "Company")
                                }
                            }
                        }

                        OutlinedTextField(
                            value = donorName,
                            onValueChange = { donorName = it },
                            label = { Text(if (donorType == DonorType.COMPANY) "Authorized Signatory / Org Name" else "Donor Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("donation_donor_name_input")
                        )

                        if (donorType == DonorType.COMPANY) {
                            OutlinedTextField(
                                value = companyName,
                                onValueChange = { companyName = it },
                                label = { Text("Registered Company Name") },
                                placeholder = { Text("e.g., Verdant Tech Pvt Ltd") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("donation_company_name_input")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Select or Enter Any Amount (INR)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(150L, 750L, 1500L, 5000L, 25000L).forEach { preset ->
                                    FilterChip(
                                        selected = parsedAmount == preset,
                                        onClick = { amountInput = preset.toString() },
                                        label = { Text(Formatters.rupees(preset)) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = amountInput,
                                onValueChange = { next ->
                                    if (next.all { it.isDigit() } && next.length <= 9) {
                                        amountInput = next
                                    }
                                },
                                label = { Text("Amount (₹)") },
                                prefix = { Text("₹ ") },
                                supportingText = {
                                    Text(
                                        if (estimatedTrees > 0) "Funds approx. $estimatedTrees native tree saplings"
                                        else "Enter ₹1 or more"
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("donation_amount_input")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Payment Rail", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PaymentMethod.entries.forEach { method ->
                                    FilterChip(
                                        selected = paymentMethod == method,
                                        onClick = { paymentMethod = method },
                                        label = { Text(method.label) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = campaignTitle,
                            onValueChange = { campaignTitle = it },
                            label = { Text("Target Initiative / Watershed") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            label = { Text("Optional Dedication Note") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (localValidationError != null) {
                            Text(
                                text = localValidationError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        if (lastConfirmedTxn != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = VerifiedEmeraldBg,
                                border = BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = VerifiedEmerald
                                    )
                                    Column {
                                        Text(
                                            text = "Donation Recorded on Ledger",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = VerifiedEmerald
                                        )
                                        Text(
                                            text = "TXN ID: $lastConfirmedTxn",
                                            style = LedgerTextStyles.MonoCode,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                localValidationError = null
                                val amt = amountInput.trim().toLongOrNull()
                                when {
                                    donorName.trim().length < 2 ->
                                        localValidationError = "Enter a valid donor name (at least 2 chars)."
                                    donorType == DonorType.COMPANY && companyName.trim().isBlank() ->
                                        localValidationError = "Enter your registered company name."
                                    amt == null || amt < 1L ->
                                        localValidationError = "Enter a valid rupee amount (minimum ₹1)."
                                    campaignTitle.trim().length < 3 ->
                                        localValidationError = "Enter a valid initiative name."
                                    else -> {
                                        onSubmitDonation(
                                            donorName.trim(),
                                            donorType,
                                            companyName.trim().takeIf { donorType == DonorType.COMPANY },
                                            amt,
                                            paymentMethod,
                                            campaignTitle.trim(),
                                            noteInput.trim().takeIf { it.isNotBlank() }
                                        ) { txnId ->
                                            lastConfirmedTxn = txnId
                                            noteInput = ""
                                        }
                                    }
                                }
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("submit_donation_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = if (isSubmitting) "Recording Transaction..."
                                else "Donate ${if (parsedAmount > 0) Formatters.rupees(parsedAmount) else "Now"}"
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "My Recorded Donations",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${myDonations.size} total",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (myDonations.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Eco,
                    title = "No Personal Donations Yet",
                    description = "Contribute any amount above to receive a verifiable transaction ID and track planted tree proof photos.",
                    actionLabel = "Explore Plantation Drives",
                    onActionClick = onNavigateToTrees,
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        } else {
            items(myDonations, key = { it.id }) { donation ->
                DonationReceiptCard(
                    donation = donation,
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        }
    }
}

@Composable
private fun SummaryMiniCard(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = LedgerTextStyles.MonoAmount.fontFamily
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DonationReceiptCard(
    donation: Donation,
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
                        text = donation.companyName ?: donation.donorDisplayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = donation.campaignTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "+${Formatters.rupees(donation.amountRupees)}",
                    style = LedgerTextStyles.MonoAmount,
                    color = VerifiedEmerald
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPillBadge(
                    text = if (donation.resolvedDonorType == DonorType.COMPANY) "Company CSR" else "Individual",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                StatusPillBadge(
                    text = "${donation.treesFunded} trees est.",
                    containerColor = VerifiedEmeraldBg,
                    contentColor = VerifiedEmerald,
                    icon = Icons.Outlined.Eco
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = donation.resolvedPaymentMethod.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "TXN: ${donation.transactionId}",
                    style = LedgerTextStyles.MonoCode,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = Formatters.dateTime(donation.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!donation.note.isNullOrBlank()) {
                Text(
                    text = "\"${donation.note}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
