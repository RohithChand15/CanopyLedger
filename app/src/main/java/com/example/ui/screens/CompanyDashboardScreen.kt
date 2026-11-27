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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DonorType
import com.example.data.ExpensePurposeCategory
import com.example.data.PaymentMethod
import com.example.ui.CanopyDashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LiveTransparencyBanner
import com.example.ui.theme.LedgerTextStyles
import com.example.ui.theme.VerifiedEmerald
import com.example.util.Formatters

@Composable
fun CompanyDashboardScreen(
    data: CanopyDashboardData,
    currentUserId: String,
    defaultDisplayName: String,
    isSubmitting: Boolean,
    onSaveCompanyProfile: (
        displayName: String,
        accountType: DonorType,
        companyName: String?,
        csrRegNumber: String?
    ) -> Unit,
    onSubmitCompanyDonation: (
        donorDisplayName: String,
        donorType: DonorType,
        companyName: String?,
        amountRupees: Long,
        paymentMethod: PaymentMethod,
        campaignTitle: String,
        note: String?,
        onSuccess: (String) -> Unit
    ) -> Unit
) {
    val profile = data.userProfile
    var companyName by remember(profile?.companyName) {
        mutableStateOf(profile?.companyName.orEmpty())
    }
    var signatoryName by remember(profile?.displayName, defaultDisplayName) {
        mutableStateOf(profile?.displayName?.takeIf { it.isNotBlank() } ?: defaultDisplayName)
    }
    var csrRegNumber by remember(profile?.csrRegNumber) {
        mutableStateOf(profile?.csrRegNumber.orEmpty())
    }
    var csrAmountInput by remember { mutableStateOf("25000") }
    var csrCampaign by remember { mutableStateOf("Corporate CSR Green Belt") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val companyDonations = remember(data.donations) {
        data.donations.filter { it.resolvedDonorType == DonorType.COMPANY }
    }
    val myCompanyDonations = remember(companyDonations, currentUserId) {
        companyDonations.filter { it.donorId == currentUserId }
    }
    val myCompanyTotal = remember(myCompanyDonations) { myCompanyDonations.sumOf { it.amountRupees } }
    val myCompanyTrees = remember(myCompanyDonations) { myCompanyDonations.sumOf { it.treesFunded } }

    val utilizationRatio = if (data.summary.totalDonationsRupees > 0L) {
        (data.summary.totalExpensesRupees.toFloat() / data.summary.totalDonationsRupees.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val categoryBreakdown = remember(data.expenses) {
        ExpensePurposeCategory.entries.map { cat ->
            val sum = data.expenses.filter { it.resolvedPurposeCategory == cat }.sumOf { it.amountRupees }
            cat to sum
        }.filter { it.second > 0L }
    }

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

                // Corporate CSR Impact Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Analytics,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Corporate CSR Impact Report",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ImpactStatBox(
                                label = "All Company Grants",
                                value = Formatters.rupees(data.summary.companyDonationsRupees),
                                modifier = Modifier.weight(1f)
                            )
                            ImpactStatBox(
                                label = "Your Org Contributed",
                                value = Formatters.rupees(myCompanyTotal),
                                modifier = Modifier.weight(1f)
                            )
                            ImpactStatBox(
                                label = "Org Trees Funded",
                                value = Formatters.count(myCompanyTrees),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Fund Utilization Ratio (QR-Audited)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${(utilizationRatio * 100).toInt()}% deployed",
                                    style = LedgerTextStyles.MonoCode,
                                    color = VerifiedEmerald
                                )
                            }
                            LinearProgressIndicator(
                                progress = { utilizationRatio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                        }

                        if (categoryBreakdown.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Verified Expense Breakdown",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                categoryBreakdown.forEach { (category, amount) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = category.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = Formatters.rupees(amount),
                                            style = LedgerTextStyles.MonoCode
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Company Profile & Quick CSR Grant Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Apartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Company Profile & CSR Grant",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }

                        OutlinedTextField(
                            value = companyName,
                            onValueChange = { companyName = it },
                            label = { Text("Registered Company Name") },
                            placeholder = { Text("e.g., Horizon Clean Energy Pvt Ltd") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("company_profile_name_input")
                        )

                        OutlinedTextField(
                            value = signatoryName,
                            onValueChange = { signatoryName = it },
                            label = { Text("Authorized CSR Officer Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = csrRegNumber,
                            onValueChange = { csrRegNumber = it },
                            label = { Text("CSR-1 / CIN Registration Ref (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedButton(
                            onClick = {
                                validationError = null
                                if (companyName.trim().isBlank() || signatoryName.trim().length < 2) {
                                    validationError = "Enter both company name and authorized officer name."
                                } else {
                                    onSaveCompanyProfile(
                                        signatoryName.trim(),
                                        DonorType.COMPANY,
                                        companyName.trim(),
                                        csrRegNumber.trim().takeIf { it.isNotBlank() }
                                    )
                                }
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Company Profile")
                        }

                        OutlinedTextField(
                            value = csrAmountInput,
                            onValueChange = { next ->
                                if (next.all { it.isDigit() } && next.length <= 9) {
                                    csrAmountInput = next
                                }
                            },
                            label = { Text("CSR Grant Amount (₹)") },
                            prefix = { Text("₹ ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("company_csr_amount_input")
                        )

                        OutlinedTextField(
                            value = csrCampaign,
                            onValueChange = { csrCampaign = it },
                            label = { Text("CSR Initiative Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (validationError != null) {
                            Text(
                                text = validationError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = {
                                validationError = null
                                val amt = csrAmountInput.trim().toLongOrNull()
                                when {
                                    companyName.trim().isBlank() ->
                                        validationError = "Enter your registered company name."
                                    signatoryName.trim().length < 2 ->
                                        validationError = "Enter authorized CSR officer name."
                                    amt == null || amt < 1L ->
                                        validationError = "Enter a valid CSR amount."
                                    csrCampaign.trim().length < 3 ->
                                        validationError = "Enter a valid initiative title."
                                    else -> {
                                        onSubmitCompanyDonation(
                                            signatoryName.trim(),
                                            DonorType.COMPANY,
                                            companyName.trim(),
                                            amt,
                                            PaymentMethod.CORPORATE_CSR,
                                            csrCampaign.trim(),
                                            csrRegNumber.trim().takeIf { it.isNotBlank() }?.let { "CSR Ref: $it" }
                                        ) {}
                                    }
                                }
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("submit_company_csr_button")
                        ) {
                            Text(if (isSubmitting) "Submitting CSR Grant..." else "Issue Corporate CSR Grant")
                        }
                    }
                }

                Text(
                    text = "Corporate Contributions (${companyDonations.size})",
                    style = MaterialTheme.typography.headlineSmall
                )
            }
        }

        if (companyDonations.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Eco,
                    title = "No Corporate CSR Grants Yet",
                    description = "Private companies can register above and fund audited reforestation drives with full rupee-by-rupee impact reports.",
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        } else {
            items(companyDonations, key = { it.id }) { donation ->
                DonationReceiptCard(
                    donation = donation,
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        }
    }
}

@Composable
private fun ImpactStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = LedgerTextStyles.MonoAmount,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
