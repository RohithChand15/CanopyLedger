package com.example.data

import android.content.Context
import com.example.R
import com.example.util.QrPayeeValidator
import com.example.util.RUPEES_PER_TREE
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.math.max

private const val BOOTSTRAPPED_ADMIN_EMAIL = "rohithchand1509@gmail.com"

class LedgerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> safeCollectionFlow(
        uid: String,
        path: String,
        flowProducer: () -> Flow<T>
    ): Flow<T> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            throw IllegalStateException("Authenticated session required.")
        }
        emitAll(
            flowProducer().catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = safeCollectionFlow(uid, "users/$uid") {
        db.collection("users").document(uid)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
    }

    fun observeIsAdmin(uid: String, email: String?, emailVerified: Boolean): Flow<Boolean> {
        if (email != null && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && emailVerified) {
            return flowOf(true)
        }
        return safeCollectionFlow(uid, "admins/$uid") {
            db.collection("admins").document(uid)
                .snapshots()
                .map { it.exists() }
        }
    }

    fun observeDonations(uid: String): Flow<List<Donation>> = safeCollectionFlow(uid, "donations") {
        db.collection("donations")
            .whereEqualTo("visibility", "PUBLIC")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Donation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
    }

    fun observePlantations(uid: String): Flow<List<PlantationDrive>> = safeCollectionFlow(uid, "plantations") {
        db.collection("plantations")
            .whereEqualTo("visibility", "PUBLIC")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PlantationDrive::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
    }

    fun observeExpenses(uid: String): Flow<List<Expense>> = safeCollectionFlow(uid, "expenses") {
        db.collection("expenses")
            .whereEqualTo("visibility", "PUBLIC")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
    }

    fun observeVerifications(uid: String): Flow<List<VerificationStamp>> = safeCollectionFlow(uid, "verifications") {
        db.collection("verifications")
            .whereEqualTo("visibility", "PUBLIC")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(VerificationStamp::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
    }

    suspend fun upsertUserProfile(
        displayName: String,
        accountType: DonorType,
        companyName: String?,
        csrRegNumber: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim()
            require(cleanName.length in 2..80) { "Display name must be between 2 and 80 characters." }
            val cleanCompany = companyName?.trim()?.takeIf { it.isNotEmpty() }
            val cleanCsr = csrRegNumber?.trim()?.takeIf { it.isNotEmpty() }
            if (accountType == DonorType.COMPANY) {
                require(!cleanCompany.isNullOrBlank() && cleanCompany.length <= 100) {
                    "Company name is required for corporate accounts (max 100 chars)."
                }
            }
            if (cleanCsr != null) {
                require(cleanCsr.length <= 40) { "CSR registration reference must be at most 40 characters." }
            }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val exists = docRef.get().await().exists()
            if (!exists) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "accountType" to accountType.name,
                    "companyName" to cleanCompany,
                    "csrRegNumber" to cleanCsr,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "displayName" to cleanName,
                    "accountType" to accountType.name,
                    "companyName" to (cleanCompany ?: ""),
                    "csrRegNumber" to (cleanCsr ?: ""),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitDonation(
        donorDisplayName: String,
        donorType: DonorType,
        companyName: String?,
        amountRupees: Long,
        paymentMethod: PaymentMethod,
        campaignTitle: String,
        note: String?
    ): Result<String> {
        var docPath = "donations"
        return try {
            val uid = requireUserId()
            val cleanName = donorDisplayName.trim()
            val cleanCampaign = campaignTitle.trim()
            val cleanCompany = companyName?.trim()?.takeIf { it.isNotEmpty() }
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }

            require(cleanName.length in 2..80) { "Donor name must be 2 to 80 characters." }
            require(amountRupees in 1L..100_000_000L) { "Donation amount must be between ₹1 and ₹10,00,00,000." }
            require(cleanCampaign.length in 3..100) { "Campaign title must be 3 to 100 characters." }
            if (donorType == DonorType.COMPANY) {
                require(!cleanCompany.isNullOrBlank() && cleanCompany.length <= 100) {
                    "Company name is required for corporate donations."
                }
            }
            if (cleanNote != null) {
                require(cleanNote.length <= 200) { "Dedication note must be 200 characters or less." }
            }

            val txPrefix = when (paymentMethod) {
                PaymentMethod.UPI -> "UPI"
                PaymentMethod.NEFT_RTGS -> "NEFT"
                PaymentMethod.CORPORATE_CSR -> "CSR"
                PaymentMethod.CARD -> "CRD"
            }
            val transactionId = "$txPrefix-${UUID.randomUUID().toString().take(8).uppercase()}"
            val treesFunded = max(1L, amountRupees / RUPEES_PER_TREE)

            val docRef = db.collection("donations").document()
            docPath = docRef.path

            val payload = mapOf(
                "donorId" to uid,
                "donorDisplayName" to cleanName,
                "donorType" to donorType.name,
                "companyName" to if (donorType == DonorType.COMPANY) cleanCompany else null,
                "amountRupees" to amountRupees,
                "treesFunded" to treesFunded,
                "paymentMethod" to paymentMethod.name,
                "transactionId" to transactionId,
                "campaignTitle" to cleanCampaign,
                "note" to cleanNote,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(transactionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createPlantationDrive(
        adminName: String,
        driveTitle: String,
        speciesName: String,
        siteLocation: String,
        saplingsCount: Long,
        saplingPhotoData: String
    ): Result<Unit> {
        var docPath = "plantations"
        return try {
            val uid = requireUserId()
            val cleanAdmin = adminName.trim()
            val cleanTitle = driveTitle.trim()
            val cleanSpecies = speciesName.trim()
            val cleanLocation = siteLocation.trim()

            require(cleanAdmin.length in 2..80) { "Admin name must be 2 to 80 characters." }
            require(cleanTitle.length in 3..100) { "Drive title must be 3 to 100 characters." }
            require(cleanSpecies.length in 2..80) { "Tree species must be 2 to 80 characters." }
            require(cleanLocation.length in 3..120) { "Site location must be 3 to 120 characters." }
            require(saplingsCount in 1L..100_000L) { "Sapling count must be between 1 and 100,000." }
            require(saplingPhotoData.length in 5..220_000) { "Valid sapling photo proof is required." }

            val docRef = db.collection("plantations").document()
            docPath = docRef.path

            val payload = mapOf(
                "adminId" to uid,
                "adminName" to cleanAdmin,
                "driveTitle" to cleanTitle,
                "speciesName" to cleanSpecies,
                "siteLocation" to cleanLocation,
                "saplingsCount" to saplingsCount,
                "treesPlantedCount" to 0L,
                "status" to PlantationStatus.SAPLINGS_PURCHASED.name,
                "saplingPhotoData" to saplingPhotoData,
                "totalAllocatedRupees" to 0L,
                "verificationCount" to 0L,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markPlantedAndVerified(
        plantationId: String,
        treesPlantedCount: Long,
        plantedPhotoData: String
    ): Result<Unit> {
        val docPath = "plantations/$plantationId"
        return try {
            requireUserId()
            require(plantationId.isNotBlank()) { "Plantation ID is required." }
            require(treesPlantedCount in 1L..100_000L) { "Planted tree count must be between 1 and 100,000." }
            require(plantedPhotoData.length in 5..220_000) { "Valid planted tree photo proof is required." }

            db.collection("plantations").document(plantationId)
                .update(
                    mapOf(
                        "treesPlantedCount" to treesPlantedCount,
                        "status" to PlantationStatus.PLANTED_AND_VERIFIED.name,
                        "plantedPhotoData" to plantedPhotoData,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordQrExpense(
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
        receiptPhotoData: String
    ): Result<Unit> {
        var docPath = "expenses"
        return try {
            val uid = requireUserId()
            val cleanAdmin = adminName.trim()
            val cleanPurpose = purposeDescription.trim()
            val cleanVendor = vendorName.trim()
            val cleanBill = billNumber.trim()
            val cleanQr = qrPayload.trim()

            require(plantationId.isNotBlank()) { "Select a linked plantation drive." }
            require(cleanAdmin.length in 2..80) { "Admin name is invalid." }
            require(amountRupees >= 1L) { "Expense amount must be at least ₹1." }
            require(amountRupees <= availableBalanceRupees) {
                "Expense exceeds available balance (₹$availableBalanceRupees)."
            }
            require(cleanPurpose.length in 5..300) { "Purpose description must be 5 to 300 characters." }
            require(cleanVendor.length in 2..100) { "Vendor name must be 2 to 100 characters." }
            require(cleanBill.length in 3..60) { "Bill / invoice number must be 3 to 60 characters." }
            require(receiptPhotoData.length in 5..220_000) { "Bill / receipt photo proof is mandatory." }

            val qrCheck = QrPayeeValidator.validate(cleanQr)
            require(qrCheck.isValidInstitutionalMerchant) {
                qrCheck.rejectionReason ?: "QR code did not pass institutional merchant verification."
            }

            val expenseRef = db.collection("expenses").document()
            val plantationRef = db.collection("plantations").document(plantationId)
            docPath = expenseRef.path

            val expensePayload = mapOf(
                "adminId" to uid,
                "adminName" to cleanAdmin,
                "plantationId" to plantationId,
                "driveTitle" to driveTitle.trim(),
                "amountRupees" to amountRupees,
                "purposeCategory" to purposeCategory.name,
                "purposeDescription" to cleanPurpose,
                "vendorName" to cleanVendor,
                "payeeCategory" to payeeCategory.name,
                "qrPayload" to cleanQr,
                "qrVerified" to true,
                "billNumber" to cleanBill,
                "receiptPhotoData" to receiptPhotoData,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(expenseRef, expensePayload)
            batch.update(
                plantationRef,
                mapOf(
                    "totalAllocatedRupees" to FieldValue.increment(amountRupees),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun verifyPlantationProof(
        plantationId: String,
        donorName: String,
        comment: String
    ): Result<Unit> {
        val docPath = "verifications/${plantationId}_${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            require(plantationId.isNotBlank()) { "Plantation ID is required." }
            val cleanName = donorName.trim().ifBlank { "Verified Donor" }
            val cleanComment = comment.trim()
            require(cleanComment.length in 3..200) { "Verification note must be 3 to 200 characters." }

            val verificationId = "${plantationId}_${uid}"
            val verificationRef = db.collection("verifications").document(verificationId)
            val plantationRef = db.collection("plantations").document(plantationId)

            val batch = db.batch()
            batch.set(
                verificationRef,
                mapOf(
                    "plantationId" to plantationId,
                    "donorId" to uid,
                    "donorName" to cleanName.take(80),
                    "comment" to cleanComment,
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                plantationRef,
                mapOf(
                    "verificationCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun grantFieldAdmin(targetUid: String, label: String): Result<Unit> {
        val cleanUid = targetUid.trim()
        val docPath = "admins/$cleanUid"
        return try {
            val uid = requireUserId()
            require(cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]+$")) && cleanUid.length in 1..128) {
                "Enter a valid Firebase User UID."
            }
            val cleanLabel = label.trim()
            require(cleanLabel.length in 2..80) { "Officer label must be 2 to 80 characters." }

            db.collection("admins").document(cleanUid)
                .set(
                    mapOf(
                        "uid" to cleanUid,
                        "label" to cleanLabel,
                        "grantedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
