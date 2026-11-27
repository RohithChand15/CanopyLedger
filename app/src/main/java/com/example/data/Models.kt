package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class DonorType(val label: String) {
    INDIVIDUAL("Individual Donor"),
    COMPANY("Private Company");

    companion object {
        fun fromRaw(raw: String?): DonorType =
            entries.firstOrNull { it.name == raw } ?: INDIVIDUAL
    }
}

enum class PaymentMethod(val label: String) {
    UPI("UPI Instant"),
    NEFT_RTGS("NEFT / RTGS"),
    CORPORATE_CSR("Corporate CSR Transfer"),
    CARD("Debit / Credit Card");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: UPI
    }
}

enum class PlantationStatus(val label: String) {
    SAPLINGS_PURCHASED("Saplings Purchased"),
    PLANTED_AND_VERIFIED("Planted & Verified");

    companion object {
        fun fromRaw(raw: String?): PlantationStatus =
            entries.firstOrNull { it.name == raw } ?: SAPLINGS_PURCHASED
    }
}

enum class ExpensePurposeCategory(val label: String) {
    SAPLING_PURCHASE("Sapling Purchase"),
    SOIL_AND_COMPOST("Soil & Organic Compost"),
    IRRIGATION_SETUP("Drip Irrigation Setup"),
    PLANTING_CONTRACTOR("Plantation Crew & Earthwork"),
    TREE_GUARDS("Bamboo / Mesh Tree Guards");

    companion object {
        fun fromRaw(raw: String?): ExpensePurposeCategory =
            entries.firstOrNull { it.name == raw } ?: SAPLING_PURCHASE
    }
}

enum class PayeeCategory(val label: String, val verificationNote: String) {
    REGISTERED_NURSERY("Registered Nursery", "Verified Horticulture Vendor"),
    FORESTRY_SUPPLIER("Forestry Equipment Supplier", "GST Registered Supplier"),
    MUNICIPAL_TRUST("Municipal / Gram Panchayat Trust", "Public Civic Body"),
    PLANTATION_COOP("Registered Plantation Co-op", "Audited Field Collective");

    companion object {
        fun fromRaw(raw: String?): PayeeCategory =
            entries.firstOrNull { it.name == raw } ?: REGISTERED_NURSERY
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val accountType: String = DonorType.INDIVIDUAL.name,
    val companyName: String? = null,
    val csrRegNumber: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedAccountType: DonorType
        get() = DonorType.fromRaw(accountType)
}

@Keep
@IgnoreExtraProperties
data class Donation(
    @DocumentId val id: String = "",
    val donorId: String = "",
    val donorDisplayName: String = "",
    val donorType: String = DonorType.INDIVIDUAL.name,
    val companyName: String? = null,
    val amountRupees: Long = 0L,
    val treesFunded: Long = 0L,
    val paymentMethod: String = PaymentMethod.UPI.name,
    val transactionId: String = "",
    val campaignTitle: String = "",
    val note: String? = null,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val resolvedDonorType: DonorType
        get() = DonorType.fromRaw(donorType)

    val resolvedPaymentMethod: PaymentMethod
        get() = PaymentMethod.fromRaw(paymentMethod)
}

@Keep
@IgnoreExtraProperties
data class PlantationDrive(
    @DocumentId val id: String = "",
    val adminId: String = "",
    val adminName: String = "",
    val driveTitle: String = "",
    val speciesName: String = "",
    val siteLocation: String = "",
    val saplingsCount: Long = 0L,
    val treesPlantedCount: Long = 0L,
    val status: String = PlantationStatus.SAPLINGS_PURCHASED.name,
    val saplingPhotoData: String = "",
    val plantedPhotoData: String? = null,
    val totalAllocatedRupees: Long = 0L,
    val verificationCount: Long = 0L,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedStatus: PlantationStatus
        get() = PlantationStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val adminId: String = "",
    val adminName: String = "",
    val plantationId: String = "",
    val driveTitle: String = "",
    val amountRupees: Long = 0L,
    val purposeCategory: String = ExpensePurposeCategory.SAPLING_PURCHASE.name,
    val purposeDescription: String = "",
    val vendorName: String = "",
    val payeeCategory: String = PayeeCategory.REGISTERED_NURSERY.name,
    val qrPayload: String = "",
    val qrVerified: Boolean = false,
    val billNumber: String = "",
    val receiptPhotoData: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val resolvedPurposeCategory: ExpensePurposeCategory
        get() = ExpensePurposeCategory.fromRaw(purposeCategory)

    val resolvedPayeeCategory: PayeeCategory
        get() = PayeeCategory.fromRaw(payeeCategory)
}

@Keep
@IgnoreExtraProperties
data class VerificationStamp(
    @DocumentId val id: String = "",
    val plantationId: String = "",
    val donorId: String = "",
    val donorName: String = "",
    val comment: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class FinancialSummary(
    val totalDonationsRupees: Long = 0L,
    val totalExpensesRupees: Long = 0L,
    val availableBalanceRupees: Long = 0L,
    val individualDonationsRupees: Long = 0L,
    val companyDonationsRupees: Long = 0L,
    val totalSaplingsPurchased: Long = 0L,
    val totalTreesPlanted: Long = 0L,
    val totalEstimatedTreesFunded: Long = 0L,
    val donationCount: Int = 0,
    val expenseCount: Int = 0,
    val plantationCount: Int = 0
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
