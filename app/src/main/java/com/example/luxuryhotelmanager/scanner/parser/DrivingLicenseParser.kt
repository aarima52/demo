package com.example.luxuryhotelmanager.scanner.parser

import com.example.luxuryhotelmanager.data.entity.DocumentType
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData

/**
 * Driving License parser — handles Indian DL formats with state code prefixes.
 *
 * Extracts: DL number, Name, DOB, Address, Issue/Expiry dates, Blood Group.
 *
 * Indian DL numbers follow `SS-RR-YYYY-NNNNNNN` where:
 *   SS – two-letter state code   (e.g. MH, KA, TN)
 *   RR – two-digit RTO code      (01–99)
 *   YYYY – year of issue
 *   NNNNNNN – 7-digit serial
 * Some states omit dashes or spaces.
 */
object DrivingLicenseParser {

    // Tight regex (with year-of-issue 19xx/20xx).
    private val dlRegexTight = Regex("""[A-Z]{2}[\-\s]?\d{2}[\-\s]?(?:19|20)\d{2}[\-\s]?\d{7}""")
    // Looser variant where year may be just 2 digits or layout collapsed.
    private val dlRegexLoose = Regex("""[A-Z]{2}[\-\s]?\d{2}[\-\s]?\d{4,11}""")
    // Combined fallback
    private val dlRegexAny = Regex("""[A-Z]{2}\d{2}[\d\s\-]{4,15}""")

    private val nameLabelRegex = Regex(
        """(?:Name|नाम)\s*[:\-]?\s*([A-Za-z][A-Za-z\s\.]{2,40})""",
        RegexOption.IGNORE_CASE
    )
    private val dobLabelRegex = Regex(
        """(?:DOB|Date\s*of\s*Birth|D\.O\.B|जन्म\s*तिथि)\s*[:\-/]?\s*(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{2,4})""",
        RegexOption.IGNORE_CASE
    )
    private val issueDateRegex = Regex(
        """(?:Issue\s*Date|DOI|Date\s*of\s*Issue|Issued\s*On)\s*[:\-]?\s*(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{2,4})""",
        RegexOption.IGNORE_CASE
    )
    private val expiryDateRegex = Regex(
        """(?:Valid\s*(?:Upto|Till|Until|Through)|Expiry|Expiration|COV(?:\s*Valid)?|Until)\s*[:\-]?\s*(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{2,4})""",
        RegexOption.IGNORE_CASE
    )
    private val addressLabelRegex = Regex(
        """(?:Address|Add\.?|Addr\.?|पता)\s*[:\-]?\s*([\s\S]*?)(?=\b[1-9]\d{5}\b|(?:Blood|BG|DOI|Valid|Class|Vehicle|Issue|COV)\b|${'$'})""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)
    )
    private val bloodGroupRegex = Regex(
        """(?:Blood\s*(?:Group)?|B\.?G\.?)\s*[:\-]?\s*(A|B|AB|O)\s*([\+\-])""",
        RegexOption.IGNORE_CASE
    )
    private val pinRegex = Regex("""\b([1-9][0-9]{5})\b""")

    fun parse(rawText: String): ExtractedIdData {
        val cleaned = OcrPostProcessor.contextCorrect(OcrPostProcessor.cleanText(rawText))
        val lines = cleaned.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

        // 1. DL number — multiple strategies in order of specificity.
        val dlNumber = (
            dlRegexTight.find(cleaned)
                ?: dlRegexLoose.find(cleaned)
                ?: dlRegexAny.find(cleaned)
            )?.value?.replace(Regex("[\\s\\-]"), "") ?: ""

        // 2. Name (labeled). Fallback: first all-caps line before "S/O" or "DOB".
        var name = nameLabelRegex.find(cleaned)?.groupValues?.get(1)?.trim()
            ?.replace(Regex("[^a-zA-Z\\s.]"), "")
            ?.let { OcrPostProcessor.cleanName(it) }
            ?.takeIf { it.length > 3 } ?: ""

        if (name.isBlank()) {
            // Look at first 5 lines for a capital-only 2-4 word name candidate.
            val candidate = lines.take(8).firstOrNull { l ->
                val words = l.split(Regex("\\s+")).filter { it.isNotEmpty() }
                words.size in 2..4 &&
                    words.all { w -> w.length >= 2 && w.all { c -> c.isLetter() || c == '.' } } &&
                    !l.contains(Regex("""\d""")) &&
                    !l.uppercase().contains(Regex("""LICEN[CS]E|DRIVING|TRANSPORT|GOVERNMENT|INDIA""")) &&
                    words.any { it[0].isUpperCase() }
            }
            if (candidate != null) name = OcrPostProcessor.cleanName(candidate)
        }

        // 3. DOB / Issue / Expiry
        val dob = dobLabelRegex.find(cleaned)?.groupValues?.get(1)?.replace(Regex("[\\-\\.]"), "/") ?: ""
        val issueDate = issueDateRegex.find(cleaned)?.groupValues?.get(1)?.replace(Regex("[\\-\\.]"), "/") ?: ""
        val expiryDate = expiryDateRegex.find(cleaned)?.groupValues?.get(1)?.replace(Regex("[\\-\\.]"), "/") ?: ""

        // 4. Gender
        val gender = OcrPostProcessor.extractGender(cleaned)

        // 5. Address
        val (address, pinCode) = extractAddress(cleaned, lines)

        // 6. Blood group
        val bloodGroup = bloodGroupRegex.find(cleaned)?.let {
            it.groupValues[1].uppercase() + it.groupValues[2]
        } ?: ""

        val confidence = run {
            var s = 0f
            if (dlNumber.isNotBlank()) s += 0.35f
            if (name.isNotBlank())     s += 0.25f
            if (dob.isNotBlank())      s += 0.20f
            if (address.isNotBlank())  s += 0.20f
            s.coerceIn(0f, 1f)
        }

        return ExtractedIdData(
            documentType    = DocumentType.DRIVING_LICENSE,
            documentNumber  = dlNumber,
            licenseNumber   = dlNumber,
            fullName        = name,
            dob             = dob,
            gender          = gender,
            address         = if (bloodGroup.isNotBlank() && address.isNotBlank())
                "$address (Blood: $bloodGroup)" else address,
            nationality     = "Indian",
            pinCode         = pinCode,
            issueDate       = issueDate,
            expiryDate      = expiryDate,
            rawText         = rawText,
            confidenceScore = confidence,
            fieldConfidences = mapOf(
                "dlNumber"      to if (dlNumber.isNotBlank()) 1.0f else 0f,
                "documentNumber" to if (dlNumber.isNotBlank()) 1.0f else 0f,
                "fullName"      to if (name.isNotBlank()) 0.9f else 0f,
                "dob"           to if (dob.isNotBlank()) 0.9f else 0f,
                "address"       to if (address.isNotBlank()) 0.85f else 0f,
                "expiryDate"    to if (expiryDate.isNotBlank()) 1.0f else 0f
            )
        )
    }

    private fun extractAddress(cleaned: String, lines: List<String>): Pair<String, String> {
        val pin = pinRegex.find(cleaned)?.groupValues?.get(1) ?: ""

        addressLabelRegex.find(cleaned)?.groupValues?.get(1)?.let { raw ->
            val addr = raw.replace("\n", ", ")
                .replace(Regex(",\\s*,"), ",").trim().trimEnd(',', ' ')
            if (addr.length > 5) {
                val full = if (pin.isNotBlank() && !addr.contains(pin)) "$addr, $pin" else addr
                return Pair(full, pin)
            }
        }

        val addrKeywords = setOf(
            "NAGAR", "ROAD", "STREET", "COLONY", "LANE", "MARG",
            "SECTOR", "WARD", "MOHALLA", "VILLAGE", "TOWN", "DIST", "DISTRICT",
            "PINCODE", "POST", "TEHSIL"
        )
        val addrLines = lines.filter { l ->
            val upper = l.uppercase()
            addrKeywords.any { upper.contains(it) } || l.contains(Regex("""\b[1-9]\d{5}\b"""))
        }
        if (addrLines.isNotEmpty()) {
            val addr = addrLines.joinToString(", ").trim()
            return Pair(addr, pin)
        }

        return Pair("", pin)
    }
}
