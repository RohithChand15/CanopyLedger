package com.example

import com.example.util.Formatters
import com.example.util.QrPayeeValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun personalUpiQrWithoutMerchantCodeIsRejected() {
        val result = QrPayeeValidator.validate("upi://pay?pa=john.doe@okicici&pn=John%20Doe")
        assertFalse(result.isValidInstitutionalMerchant)
        assertTrue(result.rejectionReason?.contains("Merchant Code", ignoreCase = true) == true)
    }

    @Test
    fun personalKeywordInQrPayloadIsBlocked() {
        val result = QrPayeeValidator.validate("upi://pay?pa=personal_acc@ybl&pn=Personal&mc=5261")
        assertFalse(result.isValidInstitutionalMerchant)
    }

    @Test
    fun verifiedNurseryMerchantQrPassesValidation() {
        val result = QrPayeeValidator.validate(
            "upi://pay?pa=greenroots.nursery@icici&pn=GreenRoots%20Nursery&mc=5261"
        )
        assertTrue(result.isValidInstitutionalMerchant)
        assertEquals("GreenRoots Nursery", result.extractedVendorName)
        assertEquals("5261", result.merchantCode)
    }

    @Test
    fun rupeesFormatterFormatsIndianCurrencyCleanly() {
        assertEquals("₹1,25,000", Formatters.rupees(125000L))
    }
}
