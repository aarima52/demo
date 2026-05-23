package com.example.luxuryhotelmanager.scanner.parser

import com.example.luxuryhotelmanager.data.entity.DocumentType

/**
 * Weighted document-type detector.
 *
 * Instead of relying on the first matching rule (priority chain) we compute a
 * score per type using both keyword hits AND number-pattern matches, then
 * return the highest-scoring type. This dramatically reduces false positives
 * for things like 12-digit DL numbers being mistaken for Aadhaar.
 */
object DocumentTypeDetector {

    private data class Rule(val pattern: Regex, val weight: Float, val ignoreCase: Boolean = true)

    fun detect(text: String): DocumentType {
        if (text.isBlank()) return DocumentType.UNKNOWN
        val upper = text.uppercase()
        val scores = mutableMapOf<DocumentType, Float>()

        // ── Passport ────────────────────────────────────────────────────────
        scores[DocumentType.PASSPORT] = sumScores(text, upper, listOf(
            Rule(Regex("\\bPASSPORT\\b"), 3.5f),
            Rule(Regex("REPUBLIC\\s+OF\\s+INDIA"), 1.5f),
            Rule(Regex("P<IND[A-Z<]"), 4.0f),
            Rule(Regex("\\bMRZ\\b"), 1.0f),
            Rule(Regex("\\b[A-Z]\\d{7}\\b", RegexOption.MULTILINE), 1.0f, ignoreCase = false),
            Rule(Regex("Date\\s+of\\s+Issue"), 0.5f),
            Rule(Regex("Place\\s+of\\s+Birth"), 1.5f),
            Rule(Regex("Surname"), 1.0f)
        ))

        // ── PAN ─────────────────────────────────────────────────────────────
        scores[DocumentType.PAN] = sumScores(text, upper, listOf(
            Rule(Regex("\\bINCOME\\s+TAX\\b"), 3.0f),
            Rule(Regex("PERMANENT\\s+ACCOUNT(\\s+NUMBER)?"), 3.0f),
            Rule(Regex("\\bPAN\\b"), 1.5f),
            Rule(Regex("\\b[A-Z]{5}\\d{4}[A-Z]\\b", RegexOption.MULTILINE), 4.0f, ignoreCase = false),
            Rule(Regex("Father'?s?\\s+Name"), 0.5f)
        ))

        // ── Driving License ─────────────────────────────────────────────────
        scores[DocumentType.DRIVING_LICENSE] = sumScores(text, upper, listOf(
            Rule(Regex("\\bDRIVING\\s+LICEN[CS]E?\\b"), 4.0f),
            Rule(Regex("\\bDRIVING\\b"), 1.5f),
            Rule(Regex("\\bLICEN[CS]E\\b"), 1.5f),
            Rule(Regex("\\bTRANSPORT\\b"), 1.0f),
            Rule(Regex("\\bMOTOR\\s+VEHICLES?\\b"), 1.5f),
            Rule(Regex("\\b[A-Z]{2}\\d{2}\\s?(?:19|20)?\\d{2,4}\\s?\\d{6,7}\\b"), 3.0f),
            Rule(Regex("Valid\\s+(?:Upto|Till|Until)"), 1.0f),
            Rule(Regex("\\bDOI\\b|\\bCOV\\b"), 1.0f),
            Rule(Regex("\\bBlood\\s*Group\\b"), 0.8f)
        ))

        // ── Voter ID / EPIC ─────────────────────────────────────────────────
        scores[DocumentType.VOTER_ID] = sumScores(text, upper, listOf(
            Rule(Regex("\\bELECTION\\s+COMMISSION\\b"), 4.0f),
            Rule(Regex("\\bELECTOR\\b"), 2.5f),
            Rule(Regex("\\bEPIC\\b"), 2.5f),
            Rule(Regex("\\bVOTER\\b"), 2.0f),
            Rule(Regex("\\b[A-Z]{3}\\d{7}\\b", RegexOption.MULTILINE), 3.5f, ignoreCase = false),
            Rule(Regex("Constituency"), 1.5f),
            Rule(Regex("\\bAssembly\\b"), 0.8f)
        ))

        // ── Aadhaar ─────────────────────────────────────────────────────────
        scores[DocumentType.AADHAAR] = sumScores(text, upper, listOf(
            Rule(Regex("\\bAADHAAR\\b|\\bAADHAR\\b"), 4.0f),
            Rule(Regex("\\bUIDAI\\b"), 3.5f),
            Rule(Regex("UNIQUE\\s+IDENTIFICATION"), 3.0f),
            Rule(Regex("आधार"), 4.0f),
            Rule(Regex("\\b\\d{4}\\s\\d{4}\\s\\d{4}\\b"), 3.5f),
            Rule(Regex("\\b\\d{12}\\b"), 2.0f),
            Rule(Regex("\\bGovt\\s+of\\s+India\\b"), 0.5f),
            Rule(Regex("\\bDOB\\b"), 0.3f),
            Rule(Regex("VID"), 1.0f)
        ))

        val best = scores.maxByOrNull { it.value } ?: return DocumentType.UNKNOWN
        return if (best.value >= 3.0f) best.key else DocumentType.UNKNOWN
    }

    private fun sumScores(text: String, upper: String, rules: List<Rule>): Float {
        var total = 0f
        for (rule in rules) {
            val haystack = if (rule.ignoreCase) upper else text
            val matches = rule.pattern.findAll(haystack).count()
            if (matches > 0) total += rule.weight * (1f + 0.15f * (matches - 1).coerceAtMost(3))
        }
        return total
    }
}
