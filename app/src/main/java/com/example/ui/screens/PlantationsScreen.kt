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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Expense
import com.example.data.PlantationDrive
import com.example.data.PlantationStatus
import com.example.data.VerificationStamp
import com.example.ui.CanopyDashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PhotoProofImage
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.LedgerTextStyles
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberBg
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldBg
import com.example.util.Formatters

private enum class PlantationFilter(val label: String) {
    ALL("All Drives"),
    SAPLINGS("Saplings Bought"),
    PLANTED("Planted & Verified")
}

@Composable
fun PlantationsScreen(
    data: CanopyDashboardData,
    currentUserId: String,
    defaultDisplayName: String,
    isSubmitting: Boolean,
    onVerifyPlantation: (
        plantationId: String,
        donorName: String,
        comment: String,
        onSuccess: () -> Unit
    ) -> Unit
) {
    var filter by remember { mutableStateOf(PlantationFilter.ALL) }
    var selectedDrive by remember { mutableStateOf<PlantationDrive?>(null) }

    val filteredDrives = remember(data.plantations, filter) {
        when (filter) {
            PlantationFilter.ALL -> data.plantations
            PlantationFilter.SAPLINGS -> data.plantations.filter {
                it.resolvedStatus == PlantationStatus.SAPLINGS_PURCHASED
            }
            PlantationFilter.PLANTED -> data.plantations.filter {
                it.resolvedStatus == PlantationStatus.PLANTED_AND_VERIFIED
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Photo-Verified Plantation Drives",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Inspect purchased sapling photos, planted field groves, and QR-audited expenditures per site.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlantationFilter.entries.forEach { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text(option.label) }
                        )
                    }
                }
            }
        }

        if (filteredDrives.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Park,
                    title = "No Plantation Batches Yet",
                    description = "Field admins log sapling purchases and upload planted tree proof photos here as funds are deployed.",
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        } else {
            items(filteredDrives, key = { it.id }) { drive ->
                val hasVerified = data.verifications.any {
                    it.plantationId == drive.id && it.donorId == currentUserId
                }
                PlantationDriveCard(
                    drive = drive,
                    alreadyVerifiedByMe = hasVerified,
                    onInspectClick = { selectedDrive = drive },
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        }
    }

    selectedDrive?.let { drive ->
        val freshDrive = data.plantations.firstOrNull { it.id == drive.id } ?: drive
        val linkedExpenses = remember(data.expenses, freshDrive.id) {
            data.expenses.filter { it.plantationId == freshDrive.id }
        }
        val driveVerifications = remember(data.verifications, freshDrive.id) {
            data.verifications.filter { it.plantationId == freshDrive.id }
        }
        val alreadyVerified = driveVerifications.any { it.donorId == currentUserId }

        PlantationAuditDetailDialog(
            drive = freshDrive,
            linkedExpenses = linkedExpenses,
            verifications = driveVerifications,
            alreadyVerifiedByMe = alreadyVerified,
            defaultDonorName = data.userProfile?.displayName?.takeIf { it.isNotBlank() } ?: defaultDisplayName,
            isSubmitting = isSubmitting,
            onVerifySubmit = { comment ->
                onVerifyPlantation(
                    freshDrive.id,
                    data.userProfile?.displayName?.takeIf { it.isNotBlank() } ?: defaultDisplayName,
                    comment
                ) {}
            },
            onDismiss = { selectedDrive = null }
        )
    }
}

@Composable
private fun PlantationDriveCard(
    drive: PlantationDrive,
    alreadyVerifiedByMe: Boolean,
    onInspectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPlanted = drive.resolvedStatus == PlantationStatus.PLANTED_AND_VERIFIED
    val progress = if (drive.saplingsCount > 0L) {
        (drive.treesPlantedCount.toFloat() / drive.saplingsCount.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = drive.driveTitle,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Outlined.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${drive.siteLocation} • ${drive.speciesName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                StatusPillBadge(
                    text = drive.resolvedStatus.label,
                    containerColor = if (isPlanted) VerifiedEmeraldBg else PendingAmberBg,
                    contentColor = if (isPlanted) VerifiedEmerald else PendingAmber,
                    icon = if (isPlanted) Icons.Outlined.Verified else Icons.Outlined.Eco
                )
            }

            // Dual Photo Proof Strip: Saplings vs Planted Trees
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PhotoProofImage(
                        photoData = drive.saplingPhotoData,
                        contentDescription = "Purchased saplings photo for ${drive.driveTitle}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Text(
                        text = "1. Saplings Purchased",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PhotoProofImage(
                        photoData = drive.plantedPhotoData,
                        contentDescription = "Planted trees photo for ${drive.driveTitle}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Text(
                        text = "2. Planted Trees Proof",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPlanted) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${drive.treesPlantedCount} / ${drive.saplingsCount} planted",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Spent: ${Formatters.rupees(drive.totalAllocatedRupees)}",
                        style = LedgerTextStyles.MonoCode,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${drive.verificationCount} donor audit verifications" +
                        if (alreadyVerifiedByMe) " (incl. you)" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (alreadyVerifiedByMe) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onInspectClick,
                    modifier = Modifier.testTag("inspect_drive_button_${drive.id}")
                ) {
                    Text(if (isPlanted && !alreadyVerifiedByMe) "Inspect & Verify" else "Audit Details")
                }
            }
        }
    }
}

@Composable
private fun PlantationAuditDetailDialog(
    drive: PlantationDrive,
    linkedExpenses: List<Expense>,
    verifications: List<VerificationStamp>,
    alreadyVerifiedByMe: Boolean,
    defaultDonorName: String,
    isSubmitting: Boolean,
    onVerifySubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var comment by remember { mutableStateOf("Verified sapling & planted grove proof photos.") }
    var localError by remember { mutableStateOf<String?>(null) }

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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = drive.driveTitle,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Officer: ${drive.adminName} • ${drive.siteLocation}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close audit dialog")
                    }
                }

                Text("Sapling Purchase Photo Proof", style = MaterialTheme.typography.titleSmall)
                PhotoProofImage(
                    photoData = drive.saplingPhotoData,
                    contentDescription = "Full sapling proof",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(16.dp))
                )

                Text("Planted Grove Photo Proof", style = MaterialTheme.typography.titleSmall)
                PhotoProofImage(
                    photoData = drive.plantedPhotoData,
                    contentDescription = "Full planted trees proof",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(16.dp))
                )

                Text(
                    text = "Linked QR-Audited Expenses (${linkedExpenses.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                if (linkedExpenses.isEmpty()) {
                    Text(
                        text = "No disbursements logged against this batch yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    linkedExpenses.forEach { exp ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exp.vendorName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${exp.resolvedPurposeCategory.label} • Bill ${exp.billNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = Formatters.rupees(exp.amountRupees),
                                    style = LedgerTextStyles.MonoAmount,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }

                if (drive.resolvedStatus == PlantationStatus.PLANTED_AND_VERIFIED) {
                    if (alreadyVerifiedByMe) {
                        StatusPillBadge(
                            text = "Verified by you ($defaultDonorName)",
                            containerColor = VerifiedEmeraldBg,
                            contentColor = VerifiedEmerald,
                            icon = Icons.Outlined.Verified
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Verify Contribution Proof",
                                style = MaterialTheme.typography.titleMedium
                            )
                            OutlinedTextField(
                                value = comment,
                                onValueChange = { comment = it },
                                label = { Text("Verification Note") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("donor_verification_comment_input"),
                                maxLines = 2
                            )
                            if (localError != null) {
                                Text(
                                    text = localError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Button(
                                onClick = {
                                    localError = null
                                    if (comment.trim().length < 3) {
                                        localError = "Enter a brief verification note (3+ chars)."
                                    } else {
                                        onVerifySubmit(comment.trim())
                                    }
                                },
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("confirm_donor_verification_button")
                            ) {
                                Icon(Icons.Outlined.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSubmitting) "Submitting..." else "Stamp Photo Verification")
                            }
                        }
                    }
                }

                if (verifications.isNotEmpty()) {
                    Text(
                        text = "Donor Audit Stamps (${verifications.size})",
                        style = MaterialTheme.typography.titleSmall
                    )
                    verifications.take(5).forEach { stamp ->
                        Text(
                            text = "• ${stamp.donorName}: \"${stamp.comment}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
