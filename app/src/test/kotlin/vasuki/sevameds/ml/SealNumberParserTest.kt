package vasuki.sevameds.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vasuki.sevameds.model.SealCaptureMethod

class SealNumberParserTest {

    @Test
    fun extractFromText_prefersExplicitSealPrefixAndIgnoresBatchAndExpiry() {
        val ocr = """
            KAVERI PHARMA
            BATCH-AMX-2612
            500 MG CAPSULES
            EXP 18DEC2026
            SEAL-KVR-4091
        """.trimIndent()

        val result = SealNumberParser.extractFromText(ocr)
        assertNotNull(result)
        assertEquals("SEAL-KVR-4091", result?.primaryCode)
        assertEquals(SealCaptureMethod.MLKIT_LIVE_OCR, result?.method)
    }

    @Test
    fun extractFromText_normalizesSpacedSealPrefix() {
        val result = SealNumberParser.extractFromText("Tamper Seal: KVR 4091")
        assertNotNull(result)
        assertEquals("SEAL-KVR-4091", result?.primaryCode)
    }

    @Test
    fun extractFromText_returnsNullWhenOnlyNoisePresent() {
        val result = SealNumberParser.extractFromText("BATCH-PCM-2616 650MG EXP 16DEC2026")
        assertNull(result)
    }

    @Test
    fun extractFromBarcode_acceptsCleanPayload() {
        val result = SealNumberParser.extractFromBarcode("SEAL-ASH-7720")
        assertNotNull(result)
        assertEquals("SEAL-ASH-7720", result?.primaryCode)
        assertEquals(SealCaptureMethod.MLKIT_BARCODE, result?.method)
    }

    @Test
    fun matchesSeal_ignoresHyphensAndCase() {
        assertTrue(SealNumberParser.matchesSeal("SEAL-KVR-4091", "seal kvr 4091"))
        assertFalse(SealNumberParser.matchesSeal("SEAL-KVR-4091", "SEAL-KVR-4092"))
    }

    @Test
    fun hasNearOcrAmbiguity_detectsCommonCharacterConfusions() {
        assertTrue(SealNumberParser.hasNearOcrAmbiguity("SEAL-KVR-4091", "SEAL-KVR-4O9I"))
        assertFalse(SealNumberParser.hasNearOcrAmbiguity("SEAL-KVR-4091", "SEAL-KVR-9999"))
    }
}
