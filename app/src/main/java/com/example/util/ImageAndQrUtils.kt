package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.R
import com.google.firebase.Timestamp
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.max

const val RUPEES_PER_TREE = 150L
const val DRAWABLE_PREFIX = "drawable:"
const val DATA_URI_PREFIX = "data:image/jpeg;base64,"

object Formatters {
    private val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    private val shortDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    fun rupees(amount: Long): String = "₹${count(amount)}"

    fun count(value: Long): String {
        val sign = if (value < 0) "-" else ""
        val digits = kotlin.math.abs(value).toString()
        if (digits.length <= 3) return "$sign$digits"
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val groupedPrefix = remaining.reversed().chunked(2).joinToString(",").reversed()
        return "$sign$groupedPrefix,$lastThree"
    }

    fun dateTime(timestamp: Timestamp?): String {
        val date = (timestamp ?: Timestamp.now()).toDate()
        return dateFormat.format(date)
    }

    fun shortDate(timestamp: Timestamp?): String {
        val date = (timestamp ?: Timestamp.now()).toDate()
        return shortDateFormat.format(date)
    }
}

sealed interface ResolvedPhoto {
    data class BundledDrawable(@DrawableRes val resId: Int) : ResolvedPhoto
    data class EncodedBitmap(val bitmap: ImageBitmap) : ResolvedPhoto
    data object Missing : ResolvedPhoto
}

object PhotoCodec {
    fun resolve(photoData: String?): ResolvedPhoto {
        if (photoData.isNullOrBlank()) return ResolvedPhoto.Missing
        if (photoData.startsWith(DRAWABLE_PREFIX)) {
            return when (photoData.removePrefix(DRAWABLE_PREFIX)) {
                "img_hero_canopy" -> ResolvedPhoto.BundledDrawable(R.drawable.img_hero_canopy)
                "img_sapling_nursery" -> ResolvedPhoto.BundledDrawable(R.drawable.img_sapling_nursery)
                "img_planted_grove" -> ResolvedPhoto.BundledDrawable(R.drawable.img_planted_grove)
                else -> ResolvedPhoto.BundledDrawable(R.drawable.img_sapling_nursery)
            }
        }
        return try {
            val cleanBase64 = photoData.removePrefix(DATA_URI_PREFIX)
            val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) ResolvedPhoto.EncodedBitmap(bmp.asImageBitmap()) else ResolvedPhoto.Missing
        } catch (_: Exception) {
            ResolvedPhoto.Missing
        }
    }

    fun encodeUriToCompactBase64(context: Context, uri: Uri): String? {
        return try {
            val stream = context.contentResolver.openInputStream(uri) ?: return null
            val original = stream.use { BitmapFactory.decodeStream(it) } ?: return null
            encodeBitmapToCompactBase64(original)
        } catch (_: Exception) {
            null
        }
    }

    fun encodeBitmapToCompactBase64(bitmap: Bitmap): String? {
        return try {
            val maxDim = 480f
            val scale = minOf(1f, maxDim / max(bitmap.width, bitmap.height).toFloat())
            val targetW = max(1, (bitmap.width * scale).toInt())
            val targetH = max(1, (bitmap.height * scale).toInt())
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
            } else {
                bitmap
            }
            var quality = 62
            var encoded: String
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encoded = DATA_URI_PREFIX + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                quality -= 10
            } while (encoded.length > 180_000 && quality >= 20)
            if (encoded.length <= 210_000) encoded else null
        } catch (_: Exception) {
            null
        }
    }
}

data class QrValidationResult(
    val isValidInstitutionalMerchant: Boolean,
    val extractedVendorName: String?,
    val extractedVpaOrCode: String?,
    val merchantCode: String?,
    val rejectionReason: String?
)

object QrPayeeValidator {
    private val personalHandleHints = listOf(
        "personal", "self", "individual", "private_acc", "savings"
    )

    fun validate(rawPayload: String): QrValidationResult {
        val trimmed = rawPayload.trim()
        if (trimmed.length < 8) {
            return QrValidationResult(
                isValidInstitutionalMerchant = false,
                extractedVendorName = null,
                extractedVpaOrCode = null,
                merchantCode = null,
                rejectionReason = "QR payload is too short to verify merchant identity."
            )
        }

        val lower = trimmed.lowercase(Locale.ROOT)
        if (personalHandleHints.any { lower.contains(it) }) {
            return QrValidationResult(
                isValidInstitutionalMerchant = false,
                extractedVendorName = null,
                extractedVpaOrCode = null,
                merchantCode = null,
                rejectionReason = "Blocked: Personal account transfers are strictly prohibited by CanopyLedger audit rules."
            )
        }

        if (lower.startsWith("upi://pay")) {
            val queryParams = parseQueryParams(trimmed)
            val pa = queryParams["pa"].orEmpty()
            val pn = queryParams["pn"].orEmpty()
            val mc = queryParams["mc"].orEmpty()
            val orgid = queryParams["orgid"].orEmpty()

            if (pa.isBlank()) {
                return QrValidationResult(
                    isValidInstitutionalMerchant = false,
                    extractedVendorName = pn.ifBlank { null },
                    extractedVpaOrCode = null,
                    merchantCode = mc.ifBlank { null },
                    rejectionReason = "UPI QR missing payee VPA (pa)."
                )
            }

            // Require either a Merchant Category Code (mc) or institutional/org identifier so P2P personal VPAs are blocked
            if (mc.isBlank() && orgid.isBlank()) {
                return QrValidationResult(
                    isValidInstitutionalMerchant = false,
                    extractedVendorName = pn.ifBlank { null },
                    extractedVpaOrCode = pa,
                    merchantCode = null,
                    rejectionReason = "Blocked: UPI QR lacks Merchant Code (mc). Only registered merchant/nursery QR codes are permitted—personal UPI accounts are rejected."
                )
            }

            return QrValidationResult(
                isValidInstitutionalMerchant = true,
                extractedVendorName = pn.ifBlank { pa.substringBefore("@") },
                extractedVpaOrCode = pa,
                merchantCode = mc.ifBlank { orgid },
                rejectionReason = null
            )
        }

        // Structured vendor invoice QR (e.g., GSTIN/BHARATQR/INVOICE format)
        if (trimmed.startsWith("VENDOR:") || trimmed.startsWith("GSTIN:") || trimmed.startsWith("BHARATQR:")) {
            return QrValidationResult(
                isValidInstitutionalMerchant = true,
                extractedVendorName = trimmed.substringAfter(":").substringBefore("|").takeIf { it.isNotBlank() },
                extractedVpaOrCode = trimmed.take(48),
                merchantCode = "INSTITUTIONAL",
                rejectionReason = null
            )
        }

        return QrValidationResult(
            isValidInstitutionalMerchant = false,
            extractedVendorName = null,
            extractedVpaOrCode = trimmed.take(32),
            merchantCode = null,
            rejectionReason = "Unrecognized QR format. Scan a verified merchant UPI QR (with Merchant Code mc=) or GSTIN/Vendor QR."
        )
    }

    private fun parseQueryParams(rawUri: String): Map<String, String> {
        return try {
            val rawQuery = java.net.URI(rawUri).rawQuery ?: return emptyMap()
            rawQuery.split("&")
                .mapNotNull { pair ->
                    val idx = pair.indexOf('=')
                    if (idx <= 0) null
                    else {
                        val key = java.net.URLDecoder.decode(pair.substring(0, idx), "UTF-8").trim()
                        val value = java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8").trim()
                        key to value
                    }
                }
                .toMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
