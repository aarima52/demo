package com.example.luxuryhotelmanager.scanner.parser

import com.example.luxuryhotelmanager.data.entity.DocumentType
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData

/**
 * Improved Aadhaar card parser with multiple extraction strategies,
 * contextual OCR correction, and high accuracy for real-world scan quality.
 *
 * Front side: name, DOB, gender, photo, Aadhaar number, QR.
 * Back side : full address ending with a 6-digit PIN.
 */
object AadhaarParser {

    // Aadhaar number: 12 digits in 4-4-4 groups (spaces or hyphens optional).
    private val aadhaarRegex = Regex("""\b(\d{4}[\s\-]?\d{4}[\s\-]?\d{4})\b""")
    // VID (Virtual ID) — 16 digits — sometimes scanned instead of Aadhaar number.
    private val vidRegex = Regex("""\b(\d{4}\s?\d{4}\s?\d{4}\s?\d{4})\b""")

    // Name with explicit label. Captures up to first newline or trailing colon.
    private val nameLabelRegex = Regex(
        """(?:(?:^|\n)\s*(?:Name|नाम|To|नाम:)\s*[:\-]?\s*)([A-Za-z][A-Za-z\s\.]{2,40})""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)
    )

    // DOB with label
    private val dobLabelRegex = Regex(
        """(?:DOB|Date\s*of\s*Birth|D\.O\.B|जन्म\s*(?:तिथि|दिन)|Born)\s*[:\-/]?\s*(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{2,4}|\d{4})""",
        RegexOption.IGNORE_CASE
    )
    // DOB without label (any date)
    private val dobAnyRegex = Regex("""\b(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{4})\b""")
    // Year of birth
    private val yobRegex = Regex(
        """(?:Year\s*of\s*Birth|YOB)\s*[:\-]?\s*(\d{4})""",
        RegexOption.IGNORE_CASE
    )

    // Father / Husband / Guardian
    private val parentRegex = Regex(
        """(?:S[/\\]O|Son of|D[/\\]O|Daughter of|W[/\\]O|Wife of|C[/\\]O|Father|Husband|Guardian|पिता|पति|अभिभावक)\s*[:\-]?\s*([A-Za-z][A-Za-z\s\.]{2,45})""",
        RegexOption.IGNORE_CASE
    )

    // Address block: captures everything between "Address" label and the PIN.
    private val addressLabelRegex = Regex(
        """(?:Address|पता|Addr(?:ess)?)\s*[:\-]?\s*([\s\S]*?)(?=\b[1-9]\d{5}\b)""",
        RegexOption.IGNORE_CASE
    )
    private val pinRegex = Regex("""\b([1-9][0-9]{5})\b""")
    private val phoneRegex = Regex("""\b(\+?91[-\s]?)?([6-9]\d{9})\b""")

    // Lines we never treat as a name candidate.
    private val NAME_BLACKLIST = setOf(
        "GOVERNMENT", "INDIA", "UNIQUE", "IDENTIFICATION", "AUTHORITY",
        "MALE", "FEMALE", "DOB", "DATE", "BIRTH", "ADDRESS", "ENROLLMENT",
        "AADHAAR", "ISSUED", "DOWNLOAD", "VALID", "PROOF", "INCOME", "ENROLMENT",
        "TO", "GUARDIAN", "MOBILE", "PHONE", "VID", "REPUBLIC", "GOVT",
        "RESIDENT", "PROGRAMME", "CARD", "INFORMATION", "REGISTRATION",
        "ELECTORAL", "ELECTOR", "ELECTRONIC", "PERMANENT", "ACCOUNT",
        "TRANSGENDER", "OTHER", "SON", "DAUGHTER", "WIFE", "FATHER",
        "HUSBAND", "AUTH"
    )

    fun parse(rawText: String): ExtractedIdData {
        val baseClean = OcrPostProcessor.cleanText(rawText)
        // Apply contextual correction to a copy for digit-heavy fields like
        // the Aadhaar number, but preserve the original lines for the name
        // and address extraction (where we don't want digit/letter swaps).
        val numbersCleaned = OcrPostProcessor.contextCorrect(baseClean)
        val cleaned = fixAadhaarOcrErrors(baseClean)

        val lines = cleaned.split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.length > 1 }

        // 1. Aadhaar number — use the digit-corrected copy.
        val aadhaarNumber = extractAadhaarNumber(numbersCleaned)

        // 2. Name (4 strategies)
        val name = extractName(cleaned, lines)

        // 3. DOB
        val dob = extractDob(cleaned)

        // 4. Gender
        val gender = OcrPostProcessor.extractGender(cleaned)

        // 5. Address + PIN
        val (address, pinCode) = extractAddressAndPin(cleaned, lines)

        // 6. Parent / father / guardian name
        val parentName = parentRegex.find(cleaned)?.groupValues?.get(1)
            ?.let { OcrPostProcessor.cleanName(it) } ?: ""

        // 7. Phone (rare on Aadhaar but printed on some derivatives)
        val phone = phoneRegex.find(cleaned)?.let { it.groupValues[2] } ?: ""

        // 8. Confidence
        val confidence = computeConfidence(aadhaarNumber, name, dob, gender, address)

        return ExtractedIdData(
            documentType = DocumentType.AADHAAR,
            documentNumber = aadhaarNumber,
            fullName = name,
            dob = dob,
            gender = gender,
            address = address,
            nationality = "Indian",
            fatherName = parentName,
            rawText = rawText,
            aadhaarNumber = aadhaarNumber,
            pinCode = pinCode,
            parentName = parentName,
            mobileNumber = phone,
            confidenceScore = confidence,
            fieldConfidences = mapOf(
                "aadhaarNumber" to if (aadhaarNumber.replace(" ", "").length == 12) 1.0f else 0.0f,
                "fullName"      to if (name.isNotBlank() && name.length > 3) 0.9f else 0.3f,
                "dob"           to if (dob.isNotBlank()) 0.95f else 0.0f,
                "gender"        to if (gender.isNotBlank()) 1.0f else 0.0f,
                "address"       to if (address.isNotBlank()) 0.85f else 0.0f,
                "pinCode"       to if (pinCode.length == 6) 1.0f else 0.0f
            )
        )
    }

    // ── Number extraction ─────────────────────────────────────────────────

    private fun extractAadhaarNumber(text: String): String {
        // First try the strict 12-digit 4-4-4 pattern.
        aadhaarRegex.find(text)?.groupValues?.get(1)?.let { raw ->
            val compact = raw.replace(Regex("[\\s\\-]"), "")
            if (compact.length == 12) return compact.chunked(4).joinToString(" ")
        }
        // Fallback: find any 12 consecutive digits (no separators).
        Regex("""\b(\d{12})\b""").find(text)?.groupValues?.get(1)?.let { v ->
            return v.chunked(4).joinToString(" ")
        }
        // VID — 16 digits in 4-4-4-4 — recognized but NOT used as Aadhaar #.
        return ""
    }

    // ── OCR error correction (Aadhaar-specific) ───────────────────────────

    private fun fixAadhaarOcrErrors(text: String): String {
        return text
            // Common label corruptions
            .replace(Regex("""[Gg]overn?ment\s+of\s+India"""), "Govt. of India")
            .replace("Goverment", "Government")
            .replace(Regex("""\bAadhar\b""", RegexOption.IGNORE_CASE), "Aadhaar")
            .replace(Regex("""D\.?O\.?B\.?"""), "DOB")
            // Fix vertical bar inside likely names (UPPER|LETTER → I)
            .replace(Regex("""(?<=[A-Z])\|(?=[A-Z])"""), "I")
            // FEMA-LE / MA-LE artifacts caused by Devanagari diacritic clashes
            .replace(Regex("""F\s*EMALE""", RegexOption.IGNORE_CASE), "FEMALE")
            .replace(Regex("""\bMA\s+LE\b""", RegexOption.IGNORE_CASE), "MALE")
    }

    // ── Name extraction ───────────────────────────────────────────────────

    private fun extractName(cleaned: String, lines: List<String>): String {
        // Strategy 1: labeled "Name:"
        nameLabelRegex.find(cleaned)?.groupValues?.get(1)?.trim()?.let { rawName ->
            val n = OcrPostProcessor.cleanName(rawName)
            if (n.length > 3 && n.split(" ").size >= 2) return n
        }

        // Strategy 2: All-caps or title-case line (2–5 words, pure alpha) before DOB
        val dobLineIdx = lines.indexOfFirst { l ->
            l.contains("DOB", ignoreCase = true) ||
            l.contains("Date of Birth", ignoreCase = true) ||
            l.contains("Year of Birth", ignoreCase = true) ||
            l.contains("जन्म", ignoreCase = true)
        }
        val searchUntil = if (dobLineIdx > 0) minOf(dobLineIdx, lines.size) else lines.size

        for (i in 0 until searchUntil) {
            val l = lines[i]
            if (isNameCandidate(l)) {
                val candidate = OcrPostProcessor.cleanName(l)
                if (candidate.length > 3) return candidate
            }
        }

        // Strategy 3: Line right before DOB line (1-3 lines up)
        if (dobLineIdx > 0) {
            for (offset in 1..3) {
                val idx = dobLineIdx - offset
                if (idx < 0) break
                val prev = lines[idx]
                if (isNameCandidate(prev)) {
                    val candidate = OcrPostProcessor.cleanName(prev)
                    if (candidate.length > 3 && candidate.split(" ").size >= 2) return candidate
                }
            }
        }

        // Strategy 4: any line after "To " (Aadhaar PVC letters address blocks)
        val toIdx = lines.indexOfFirst { it.startsWith("To ", ignoreCase = true) || it == "To" }
        if (toIdx >= 0 && toIdx + 1 < lines.size) {
            val next = OcrPostProcessor.cleanName(lines[toIdx + 1])
            if (next.length > 3 && next.split(" ").size >= 2) return next
        }

        // Strategy 5: line right after first parent line ("S/O ...") — sometimes the
        // holder's name appears immediately after S/O in PDF Aadhaar layouts.
        val parentIdx = lines.indexOfFirst { l ->
            l.contains(Regex("""\b(S/O|D/O|W/O|C/O)\b""", RegexOption.IGNORE_CASE))
        }
        if (parentIdx > 0) {
            val prev = lines[parentIdx - 1]
            if (isNameCandidate(prev)) {
                val candidate = OcrPostProcessor.cleanName(prev)
                if (candidate.length > 3) return candidate
            }
        }

        return ""
    }

    private fun isNameCandidate(line: String): Boolean {
        if (line.isBlank()) return false
        val words = line.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size !in 2..5) return false
        if (words.any { w -> w.length < 2 && w != "." }) return false
        if (words.any { w -> !w.all { c -> c.isLetter() || c == '.' || c == '\'' || c == '-' } }) return false
        val upper = words.map { it.uppercase() }
        if (upper.any { it in NAME_BLACKLIST }) return false
        if (line.contains(Regex("""\d"""))) return false
        // At least one capitalized word
        return words.any { it[0].isUpperCase() }
    }

    // ── DOB extraction ────────────────────────────────────────────────────

    private fun extractDob(cleaned: String): String {
        // Labeled match first (most reliable)
        dobLabelRegex.find(cleaned)?.groupValues?.get(1)?.let { v ->
            return normalizeDob(v.trim())
        }
        // Year of birth (older Aadhaar layouts)
        yobRegex.find(cleaned)?.groupValues?.get(1)?.let { return it }
        // Any date in text (last resort)
        dobAnyRegex.find(cleaned)?.groupValues?.get(1)?.let { return normalizeDob(it) }
        return ""
    }

    /** Normalize date to DD/MM/YYYY; expand 2-digit year heuristically. */
    private fun normalizeDob(raw: String): String {
        val v = raw.replace(Regex("[\\-\\.]"), "/")
        val parts = v.split("/")
        if (parts.size == 3) {
            val (d, m, y) = parts
            val day = d.padStart(2, '0')
            val month = m.padStart(2, '0')
            val year = when (y.length) {
                2 -> {
                    val yy = y.toIntOrNull() ?: return v
                    val full = if (yy > 30) 1900 + yy else 2000 + yy
                    full.toString()
                }
                else -> y
            }
            return "$day/$month/$year"
        }
        return v
    }

    // ── Address + PIN ─────────────────────────────────────────────────────

    private fun extractAddressAndPin(cleaned: String, lines: List<String>): Pair<String, String> {
        val pin = pinRegex.find(cleaned)?.groupValues?.get(1) ?: ""

        // Try labeled address block (captures until first 6-digit PIN)
        addressLabelRegex.find(cleaned)?.let { m ->
            val addrPart = m.groupValues[1]
                .replace("\n", ", ")
                .replace(Regex(",\\s*,"), ",")
                .trim().trimEnd(',', ' ')
            if (addrPart.length > 10) {
                val full = if (pin.isNotBlank()) "$addrPart, $pin" else addrPart
                return Pair(full, pin)
            }
        }

        // Collect lines after "Address" until PIN code found
        val addrStartIdx = lines.indexOfFirst {
            it.contains("address", ignoreCase = true) ||
            it.contains("पता", ignoreCase = true) ||
            it.contains("Addr", ignoreCase = true)
        }
        if (addrStartIdx >= 0) {
            val addrLines = mutableListOf<String>()
            for (i in addrStartIdx + 1 until lines.size) {
                val l = lines[i]
                if (l.replace(" ", "").matches(Regex("""\d{12}"""))) break
                if (l.matches(Regex("""\d{4}\s\d{4}\s\d{4}"""))) break
                if (l.uppercase().matches(Regex("""(NAME|DOB|GENDER|DATE\s*OF\s*BIRTH).*"""))) break
                addrLines.add(l)
                if (l.contains(Regex("""\b[1-9]\d{5}\b"""))) break
            }
            if (addrLines.isNotEmpty()) {
                val addr = addrLines.joinToString(", ").replace(Regex(",\\s*,"), ",").trim().trimEnd(',', ' ')
                return Pair(addr, pin)
            }
        }

        return Pair("", pin)
    }

    // ── Confidence ───────────────────────────────────────────────────────

    private fun computeConfidence(
        aadhaar: String, name: String, dob: String,
        gender: String, address: String
    ): Float {
        var score = 0f
        if (aadhaar.replace(" ", "").length == 12) score += 0.35f
        if (name.isNotBlank() && name.length > 3)  score += 0.25f
        if (dob.isNotBlank())                       score += 0.20f
        if (gender.isNotBlank())                    score += 0.10f
        if (address.isNotBlank())                   score += 0.10f
        return score.coerceIn(0f, 1f)
    }
}
