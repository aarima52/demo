package com.example.luxuryhotelmanager.scanner.parser

import com.example.luxuryhotelmanager.data.entity.DocumentType
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData

/**
 * Indian Passport parser.
 *
 * Front data page (Indian passports) contains:
 *   – Type / Code / Passport No. (e.g. K1234567)
 *   – Surname / Given Names
 *   – Nationality / Sex / DOB / Place of Birth / Date of Issue / Date of Expiry
 *
 * Two MRZ lines (Machine Readable Zone) at the bottom encode the same data
 * in ICAO 9303 format.  We try MRZ first because it's much more reliable
 * than parsing the printed labels.
 */
object PassportParser {

    // Permissive passport number: letter + 7 digits OR letter + space + 7 digits
    private val passportRegex = Regex("""[A-Z]\s?\d{7}""")
    private val mrzLine1Regex = Regex("""P<[A-Z]{3}[A-Z<]+""")
    private val mrzLine2Regex = Regex("""[A-Z0-9<]{40,44}""")

    private val expiryRegex = Regex(
        """(?:Date\s*of\s*Expiry|Expiry|Valid\s*Till|Valid\s*Upto)[:\s]*(.+)""",
        RegexOption.IGNORE_CASE
    )
    private val issueRegex = Regex(
        """(?:Date\s*of\s*Issue|Issue\s*Date|Issued|DOI)[:\s]*(.+)""",
        RegexOption.IGNORE_CASE
    )
    private val nameRegex = Regex(
        """(?:Given\s*Name(?:s)?|Surname|Name|First\s*Name|Last\s*Name)\s*[:\-/]?\s*(.+)""",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawText: String): ExtractedIdData {
        val cleaned = OcrPostProcessor.cleanText(rawText)
        val mrz1 = mrzLine1Regex.find(cleaned)?.value
        val mrz2 = mrzLine2Regex.find(cleaned)?.value
        if (mrz1 != null && mrz2 != null && mrz2.length >= 28) {
            return parseMrz(mrz1, mrz2, rawText, cleaned)
        }

        // Fallback: printed-label parsing.
        val passportNumber = passportRegex.find(cleaned)?.value?.replace(" ", "") ?: ""

        // Try labeled name lines, falling back to "Surname" + "Given Names" pattern.
        var name = nameRegex.findAll(cleaned)
            .mapNotNull { match ->
                val v = match.groupValues[1].trim().lineSequence().firstOrNull()?.trim() ?: return@mapNotNull null
                val cleanedName = v.replace(Regex("[^A-Za-z\\s.]"), "").trim()
                if (cleanedName.length > 2 && cleanedName.split(Regex("\\s+")).size >= 1) cleanedName else null
            }
            .joinToString(" ")
            .let { OcrPostProcessor.cleanName(it) }

        val dob = OcrPostProcessor.extractDate(cleaned)
        val gender = OcrPostProcessor.extractGender(cleaned)
        val expiry = expiryRegex.find(cleaned)?.let { OcrPostProcessor.extractDate(it.groupValues[1]) } ?: ""
        val issue = issueRegex.find(cleaned)?.let { OcrPostProcessor.extractDate(it.groupValues[1]) } ?: ""

        val confidence = run {
            var s = 0f
            if (passportNumber.isNotBlank()) s += 0.35f
            if (name.isNotBlank()) s += 0.25f
            if (dob.isNotBlank()) s += 0.15f
            if (expiry.isNotBlank()) s += 0.15f
            if (gender.isNotBlank()) s += 0.10f
            s.coerceIn(0f, 1f)
        }

        return ExtractedIdData(
            documentType = DocumentType.PASSPORT, documentNumber = passportNumber,
            fullName = name, dob = dob, gender = gender, nationality = "Indian",
            rawText = rawText, passportNumber = passportNumber,
            expiryDate = expiry, issueDate = issue,
            confidenceScore = confidence,
            fieldConfidences = mapOf(
                "passportNumber" to if (passportNumber.isNotBlank()) 1.0f else 0f,
                "documentNumber" to if (passportNumber.isNotBlank()) 1.0f else 0f,
                "fullName"       to if (name.isNotBlank()) 0.9f else 0f,
                "dob"            to if (dob.isNotBlank()) 0.9f else 0f,
                "expiryDate"     to if (expiry.isNotBlank()) 1.0f else 0f
            )
        )
    }

    private fun parseMrz(line1: String, line2: String, rawText: String, cleaned: String): ExtractedIdData {
        return try {
            val nameField = line1.substring(5).replace("<<", " ").replace("<", " ").trim()
            val parts = nameField.split(Regex("\\s{2,}"), limit = 2)
            val surname = parts[0].trim()
            val givenName = parts.getOrElse(1) { "" }.trim()
            val fullName = OcrPostProcessor.cleanName("$givenName $surname")
            val passportNumber = line2.substring(0, 9).replace("<", "").trim()
            val nationality = if (line2.length >= 13 && line2.substring(10, 13) == "IND") "Indian"
                else line2.substring(10, minOf(13, line2.length))
            val dobRaw = if (line2.length >= 19) line2.substring(13, 19) else ""
            val dob = mrzDate(dobRaw)
            val gender = when (line2.getOrNull(20)) {
                'M' -> "Male"
                'F' -> "Female"
                else -> ""
            }
            val expiryRaw = if (line2.length >= 27) line2.substring(21, 27) else ""
            val expiry = mrzDate(expiryRaw)
            val issue = issueRegex.find(cleaned)?.let { OcrPostProcessor.extractDate(it.groupValues[1]) } ?: ""

            val confidence = run {
                var s = 0f
                if (passportNumber.length in 8..9) s += 0.4f
                if (fullName.isNotBlank()) s += 0.25f
                if (dob.isNotBlank()) s += 0.15f
                if (expiry.isNotBlank()) s += 0.15f
                if (gender.isNotBlank()) s += 0.05f
                s.coerceIn(0f, 1f)
            }
            ExtractedIdData(
                documentType = DocumentType.PASSPORT, documentNumber = passportNumber,
                fullName = fullName, dob = dob, gender = gender, nationality = nationality,
                rawText = rawText, passportNumber = passportNumber,
                expiryDate = expiry, issueDate = issue,
                confidenceScore = confidence,
                fieldConfidences = mapOf(
                    "passportNumber" to (if (passportNumber.length in 8..9) 1.0f else 0.5f),
                    "documentNumber" to (if (passportNumber.length in 8..9) 1.0f else 0.5f),
                    "fullName"       to (if (fullName.isNotBlank()) 0.95f else 0f),
                    "dob"            to (if (dob.isNotBlank()) 0.95f else 0f),
                    "expiryDate"     to (if (expiry.isNotBlank()) 1.0f else 0f)
                )
            )
        } catch (_: Exception) {
            ExtractedIdData(DocumentType.PASSPORT, rawText = rawText)
        }
    }

    private fun mrzDate(raw: String): String {
        if (raw.length != 6 || raw.any { !it.isDigit() }) return ""
        val yy = raw.substring(0, 2).toIntOrNull() ?: return ""
        val mm = raw.substring(2, 4)
        val dd = raw.substring(4, 6)
        val year = if (yy > 50) "19${raw.substring(0, 2)}" else "20${raw.substring(0, 2)}"
        return "$dd/$mm/$year"
    }
}
