package vasuki.sevameds.ml

import vasuki.sevameds.model.SealCaptureMethod

data class ParsedSealResult(
    val primaryCode: String,
    val candidates: List<String>,
    val method: SealCaptureMethod
)

object SealNumberParser {

    private val sealPrefixRegex = Regex(
        """\bSEAL[-:\s#]*([A-Z0-9]{2,8}(?:[-:\s][A-Z0-9]{2,8}){0,2})\b"""
    )
    private val altPrefixRegex = Regex(
        """\b(?:SN|SL|TAG|REF)[-:\s#]+([A-Z0-9][A-Z0-9-]{3,18})\b"""
    )
    private val standaloneTokenRegex = Regex(
        """\b(?=[A-Z0-9-]*\d)(?=[A-Z0-9-]*[A-Z])[A-Z0-9-]{5,18}\b"""
    )
    private val dateTokenRegex = Regex(
        """^\d{1,2}(?:JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|OCT|NOV|DEC)\d{2,4}$"""
    )
    private val ignoredPrefixes = listOf("BATCH", "LOT", "EXP", "MFG", "MRP", "RX")
    private val ignoredSuffixes = listOf("MG", "ML", "MCG", "GM", "KG", "TAB", "CAP")

    fun normalize(raw: String): String {
        return raw
            .uppercase()
            .trim()
            .replace(Regex("""[\s_]+"""), "-")
            .replace(Regex("""[^A-Z0-9-]"""), "")
            .replace(Regex("""-{2,}"""), "-")
            .trim('-')
    }

    fun compactKey(raw: String): String {
        return raw.uppercase().replace(Regex("""[^A-Z0-9]"""), "")
    }

    fun isValidSealFormat(raw: String): Boolean {
        val compact = compactKey(raw)
        return compact.length in 4..24
    }

    fun matchesSeal(expected: String, scanned: String): Boolean {
        val expectedKey = compactKey(expected)
        val scannedKey = compactKey(scanned)
        return expectedKey.isNotBlank() && expectedKey == scannedKey
    }

    fun hasNearOcrAmbiguity(expected: String, scanned: String): Boolean {
        if (matchesSeal(expected, scanned)) return false
        val expectedKey = compactKey(expected)
        val scannedKey = compactKey(scanned)
        if (expectedKey.length != scannedKey.length || expectedKey.isEmpty()) return false
        return canonicalOcrForm(expectedKey) == canonicalOcrForm(scannedKey)
    }

    fun extractFromBarcode(rawValue: String?): ParsedSealResult? {
        if (rawValue.isNullOrBlank()) return null
        val fromText = extractFromText(rawValue, SealCaptureMethod.MLKIT_BARCODE)
        if (fromText != null) return fromText
        val cleaned = normalize(rawValue)
        if (!isValidSealFormat(cleaned)) return null
        return ParsedSealResult(
            primaryCode = cleaned,
            candidates = listOf(cleaned),
            method = SealCaptureMethod.MLKIT_BARCODE
        )
    }

    fun extractFromText(
        ocrText: String,
        method: SealCaptureMethod = SealCaptureMethod.MLKIT_LIVE_OCR
    ): ParsedSealResult? {
        if (ocrText.isBlank()) return null
        val upper = ocrText.uppercase()
        val ordered = LinkedHashMap<String, String>()

        fun addCandidate(rawCandidate: String) {
            val normalized = normalize(rawCandidate)
            val key = compactKey(normalized)
            if (key.length in 4..24 && !isNoiseToken(normalized, key)) {
                ordered.putIfAbsent(key, normalized)
            }
        }

        sealPrefixRegex.findAll(upper).forEach { match ->
            val body = normalize(match.groupValues[1])
            if (body.isNotBlank()) {
                val full = if (body.startsWith("SEAL")) body else "SEAL-$body"
                addCandidate(full)
            }
        }

        altPrefixRegex.findAll(upper).forEach { match ->
            addCandidate(match.groupValues[1])
        }

        standaloneTokenRegex.findAll(upper)
            .map { it.value }
            .sortedByDescending { it.contains('-') }
            .forEach { token ->
                addCandidate(token)
            }

        val candidates = ordered.values.take(4)
        if (candidates.isEmpty()) return null
        return ParsedSealResult(
            primaryCode = candidates.first(),
            candidates = candidates,
            method = method
        )
    }

    private fun isNoiseToken(normalized: String, compact: String): Boolean {
        if (ignoredPrefixes.any { normalized.startsWith(it) || compact.startsWith(it) }) {
            return true
        }
        if (ignoredSuffixes.any { compact.endsWith(it) }) {
            return true
        }
        return dateTokenRegex.matches(compact)
    }

    private fun canonicalOcrForm(compact: String): String {
        return buildString(compact.length) {
            for (ch in compact) {
                append(
                    when (ch) {
                        '0' -> 'O'
                        '1', 'L' -> 'I'
                        '5' -> 'S'
                        '8' -> 'B'
                        '2' -> 'Z'
                        else -> ch
                    }
                )
            }
        }
    }
}
