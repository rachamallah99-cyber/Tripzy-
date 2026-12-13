package com.example

import com.example.firebase.PlacePhotoVerifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlacePhotoVerifierTest {

    @Test
    fun parseVerificationJson_keepsSavedPhotoLabelWhenMatched() {
        val raw = """
            {
              "matches": true,
              "confidencePercent": 94,
              "detectedSubject": "Meenakshi Amman Temple colorful gopuram towers",
              "reason": "The sculpted temple towers clearly depict Meenakshi Amman Temple in Madurai."
            }
        """.trimIndent()

        val result = PlacePhotoVerifier.parseVerificationJson(raw, "local:stamp_123.jpg")

        assertTrue(result.matches)
        assertEquals(94, result.confidencePercent)
        assertEquals("Meenakshi Amman Temple colorful gopuram towers", result.detectedSubject)
        assertEquals("local:stamp_123.jpg", result.savedPhotoLabel)
    }

    @Test
    fun parseVerificationJson_clearsSavedPhotoLabelWhenMismatch() {
        val raw = """
            {
              "matches": false,
              "confidencePercent": 120,
              "detectedSubject": "Sandy beach coastline with palm trees",
              "reason": "This image shows a coastal beach rather than Taj Mahal."
            }
        """.trimIndent()

        val result = PlacePhotoVerifier.parseVerificationJson(raw, "local:stamp_999.jpg")

        assertFalse(result.matches)
        assertEquals(100, result.confidencePercent)
        assertEquals("Sandy beach coastline with palm trees", result.detectedSubject)
        assertEquals("", result.savedPhotoLabel)
    }
}
