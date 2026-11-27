package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Donation
import com.example.data.DonorType
import com.example.data.Expense
import com.example.data.ExpensePurposeCategory
import com.example.data.FinancialSummary
import com.example.data.LedgerRepository
import com.example.data.PayeeCategory
import com.example.data.PaymentMethod
import com.example.data.PlantationDrive
import com.example.data.PlantationStatus
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.VerificationStamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CanopyDashboardData(
    val userProfile: UserProfile?,
    val isAdmin: Boolean,
    val donations: List<Donation>,
    val plantations: List<PlantationDrive>,
    val expenses: List<Expense>,
    val verifications: List<VerificationStamp>,
    val summary: FinancialSummary
)

class CanopyViewModel(
    private val repository: LedgerRepository,
    val currentUserId: String,
    val currentUserDisplayName: String,
    private val currentUserEmail: String?,
    private val isEmailVerified: Boolean
) : ViewModel() {

    private fun <T> Flow<T>.unwrapFirestoreErrors(tag: String, fallbackMsg: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(tag, fallbackMsg, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackMsg))
            }

    private val profileFlow = repository.observeUserProfile(currentUserId)
    private val adminFlow = repository.observeIsAdmin(currentUserId, currentUserEmail, isEmailVerified)
    private val donationsFlow = repository.observeDonations(currentUserId)
    private val plantationsFlow = repository.observePlantations(currentUserId)
    private val expensesFlow = repository.observeExpenses(currentUserId)
    private val verificationsFlow = repository.observeVerifications(currentUserId)

    val dashboardState: StateFlow<UiState<CanopyDashboardData>> = combine(
        profileFlow,
        adminFlow,
        donationsFlow,
        plantationsFlow,
        expensesFlow,
        verificationsFlow
    ) { values ->
        val profile = values[0] as UserProfile?
        val isAdmin = values[1] as Boolean
        @Suppress("UNCHECKED_CAST")
        val donations = values[2] as List<Donation>
        @Suppress("UNCHECKED_CAST")
        val plantations = values[3] as List<PlantationDrive>
        @Suppress("UNCHECKED_CAST")
        val expenses = values[4] as List<Expense>
        @Suppress("UNCHECKED_CAST")
        val verifications = values[5] as List<VerificationStamp>

        val totalDonations = donations.sumOf { it.amountRupees }
        val totalExpenses = expenses.sumOf { it.amountRupees }
        val individualDonations = donations
            .filter { it.resolvedDonorType == DonorType.INDIVIDUAL }
            .sumOf { it.amountRupees }
        val companyDonations = donations
            .filter { it.resolvedDonorType == DonorType.COMPANY }
            .sumOf { it.amountRupees }
        val totalSaplings = plantations.sumOf { it.saplingsCount }
        val totalTreesPlanted = plantations
            .filter { it.resolvedStatus == PlantationStatus.PLANTED_AND_VERIFIED }
            .sumOf { it.treesPlantedCount }
        val estimatedTrees = donations.sumOf { it.treesFunded }

        CanopyDashboardData(
            userProfile = profile,
            isAdmin = isAdmin,
            donations = donations,
            plantations = plantations,
            expenses = expenses,
            verifications = verifications,
            summary = FinancialSummary(
                totalDonationsRupees = totalDonations,
                totalExpensesRupees = totalExpenses,
                availableBalanceRupees = (totalDonations - totalExpenses).coerceAtLeast(0L),
                individualDonationsRupees = individualDonations,
                companyDonationsRupees = companyDonations,
                totalSaplingsPurchased = totalSaplings,
                totalTreesPlanted = totalTreesPlanted,
                totalEstimatedTreesFunded = estimatedTrees,
                donationCount = donations.size,
                expenseCount = expenses.size,
                plantationCount = plantations.size
            )
        )
    }
        .unwrapFirestoreErrors(TAG, "Failed to sync live CanopyLedger streams")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun saveUserProfile(
        displayName: String,
        accountType: DonorType,
        companyName: String?,
        csrRegNumber: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.upsertUserProfile(displayName, accountType, companyName, csrRegNumber)
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = "Account profile saved to CanopyLedger."
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Could not save profile."
                }
            )
        }
    }

    fun submitDonation(
        donorDisplayName: String,
        donorType: DonorType,
        companyName: String?,
        amountRupees: Long,
        paymentMethod: PaymentMethod,
        campaignTitle: String,
        note: String?,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.submitDonation(
                donorDisplayName = donorDisplayName,
                donorType = donorType,
                companyName = companyName,
                amountRupees = amountRupees,
                paymentMethod = paymentMethod,
                campaignTitle = campaignTitle,
                note = note
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = { txnId ->
                    _feedbackMessage.value = "Donation confirmed! Receipt ID: $txnId"
                    onSuccess(txnId)
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Donation failed."
                }
            )
        }
    }

    fun createPlantationDrive(
        adminName: String,
        driveTitle: String,
        speciesName: String,
        siteLocation: String,
        saplingsCount: Long,
        saplingPhotoData: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.createPlantationDrive(
                adminName = adminName,
                driveTitle = driveTitle,
                speciesName = speciesName,
                siteLocation = siteLocation,
                saplingsCount = saplingsCount,
                saplingPhotoData = saplingPhotoData
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = "Plantation drive created with sapling photo proof."
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Failed to create plantation drive."
                }
            )
        }
    }

    fun markPlantedAndVerified(
        plantationId: String,
        treesPlantedCount: Long,
        plantedPhotoData: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.markPlantedAndVerified(
                plantationId = plantationId,
                treesPlantedCount = treesPlantedCount,
                plantedPhotoData = plantedPhotoData
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = "Planted tree photo proof published for donor verification!"
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Failed to publish planted proof."
                }
            )
        }
    }

    fun recordQrExpense(
        adminName: String,
        plantationId: String,
        driveTitle: String,
        amountRupees: Long,
        availableBalanceRupees: Long,
        purposeCategory: ExpensePurposeCategory,
        purposeDescription: String,
        vendorName: String,
        payeeCategory: PayeeCategory,
        qrPayload: String,
        billNumber: String,
        receiptPhotoData: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.recordQrExpense(
                adminName = adminName,
                plantationId = plantationId,
                driveTitle = driveTitle,
                amountRupees = amountRupees,
                availableBalanceRupees = availableBalanceRupees,
                purposeCategory = purposeCategory,
                purposeDescription = purposeDescription,
                vendorName = vendorName,
                payeeCategory = payeeCategory,
                qrPayload = qrPayload,
                billNumber = billNumber,
                receiptPhotoData = receiptPhotoData
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = "QR-verified expense logged to public ledger."
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Failed to log expense."
                }
            )
        }
    }

    fun verifyPlantationProof(
        plantationId: String,
        donorName: String,
        comment: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.verifyPlantationProof(plantationId, donorName, comment)
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = "Your audit verification stamp has been recorded!"
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Verification failed."
                }
            )
        }
    }

    fun grantFieldAdmin(targetUid: String, label: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.grantFieldAdmin(targetUid, label)
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = "Field Admin access granted to $targetUid."
                    onSuccess()
                },
                onFailure = { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Failed to grant admin."
                }
            )
        }
    }

    private companion object {
        const val TAG = "CanopyViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
