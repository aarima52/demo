package com.example.luxuryhotelmanager.scanner.pipeline

import com.example.luxuryhotelmanager.data.entity.DocumentType
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData
import com.example.luxuryhotelmanager.scanner.parser.DocumentParser
import com.example.luxuryhotelmanager.scanner.parser.DocumentTypeDetector

/**
 * Multi-pass validator that:
 *   1. Detects document type from the COMBINED front+back text (more signal).
 *   2. Parses the front and back text independently with the type-specific parser.
 *   3. Confidence-weighted merge: prefers the side with higher OCR confidence
 *      when both produced a value, falls back to the non-blank value otherwise.
 *   4. Cross-validates fields (copies doc number into typed slot, derives PIN
 *      from address, etc.) — same as before but smarter.
 *   5. Normalizes formats (title-case names, four-digit Aadhaar groups, …).
 */
object MultiPassValidator {

    data class ValidationResult(
        val data: ExtractedIdData,
        val passesCompleted: Int,
        val corrections: List<String>,
        val isValid: Boolean
    )

    fun validate(
        frontText: String,
        backText: String,
        frontConfidence: Float = 0.5f,
        backConfidence: Float = 0.5f
    ): ValidationResult {
        val corrections = mutableListOf<String>()

        // Combine and detect type from joined corpus.
        val combined = (frontText + "\n" + backText).trim()
        val type = DocumentTypeDetector.detect(combined)

        val frontData = DocumentParser.parse(frontText, type)
        val backData = if (backText.isNotBlank()) DocumentParser.parse(backText, type) else null

        var merged = if (backData != null) {
            corrections.add("Merged front and back scan data")
            confidenceMerge(frontData, backData, frontConfidence, backConfidence)
        } else {
            frontData
        }

        merged = crossValidate(merged, corrections)
        merged = normalizeFormats(merged, corrections)

        val isValid = merged.fullName.isNotBlank() && merged.documentNumber.isNotBlank()
        return ValidationResult(merged, passesCompleted = 4, corrections = corrections, isValid = isValid)
    }

    // ── Confidence-weighted merge ────────────────────────────────────────────

    private fun confidenceMerge(
        front: ExtractedIdData, back: ExtractedIdData,
        fc: Float, bc: Float
    ): ExtractedIdData {
        // pickWeighted: prefer non-blank; if both non-blank prefer side with
        // higher confidence (or longer value when confidence is tied).
        fun pickWeighted(a: String, b: String, aConf: Float, bConf: Float): String {
            if (a.isBlank()) return b
            if (b.isBlank()) return a
            // If one is a strict superset of the other, take the superset.
            if (a.contains(b, ignoreCase = true) && a.length > b.length + 3) return a
            if (b.contains(a, ignoreCase = true) && b.length > a.length + 3) return b
            return when {
                aConf > bConf + 0.05f -> a
                bConf > aConf + 0.05f -> b
                a.length >= b.length -> a
                else -> b
            }
        }
        return front.copy(
            fullName       = pickWeighted(front.fullName, back.fullName, fc, bc),
            dob            = pickWeighted(front.dob, back.dob, fc, bc),
            gender         = pickWeighted(front.gender, back.gender, fc, bc),
            address        = pickWeighted(front.address, back.address, fc, bc),
            documentNumber = pickWeighted(front.documentNumber, back.documentNumber, fc, bc),
            aadhaarNumber  = pickWeighted(front.aadhaarNumber, back.aadhaarNumber, fc, bc),
            passportNumber = pickWeighted(front.passportNumber, back.passportNumber, fc, bc),
            licenseNumber  = pickWeighted(front.licenseNumber, back.licenseNumber, fc, bc),
            pinCode        = pickWeighted(front.pinCode, back.pinCode, fc, bc),
            nationality    = pickWeighted(front.nationality, back.nationality, fc, bc),
            expiryDate     = pickWeighted(front.expiryDate, back.expiryDate, fc, bc),
            issueDate      = pickWeighted(front.issueDate, back.issueDate, fc, bc),
            parentName     = pickWeighted(front.parentName, back.parentName, fc, bc),
            fatherName     = pickWeighted(front.fatherName, back.fatherName, fc, bc),
            mobileNumber   = pickWeighted(front.mobileNumber, back.mobileNumber, fc, bc),
            frontRawText   = front.rawText,
            backRawText    = back.rawText
        )
    }

    // ── Cross-validation ─────────────────────────────────────────────────────

    private fun crossValidate(data: ExtractedIdData, c: MutableList<String>): ExtractedIdData {
        var r = data
        if (r.aadhaarNumber.isBlank() && r.documentType == DocumentType.AADHAAR) {
            val cl = r.documentNumber.replace(Regex("[\\s-]"), "")
            if (cl.matches(Regex("""\d{12}"""))) {
                r = r.copy(aadhaarNumber = cl.chunked(4).joinToString(" "))
                c.add("Copied doc# to Aadhaar#")
            }
        }
        if (r.passportNumber.isBlank() && r.documentType == DocumentType.PASSPORT &&
            r.documentNumber.matches(Regex("""[A-Z]\d{7}"""))) {
            r = r.copy(passportNumber = r.documentNumber)
            c.add("Copied doc# to Passport#")
        }
        if (r.licenseNumber.isBlank() && r.documentType == DocumentType.DRIVING_LICENSE &&
            r.documentNumber.isNotBlank()) {
            r = r.copy(licenseNumber = r.documentNumber)
            c.add("Copied doc# to License#")
        }
        if (r.pinCode.isBlank() && r.address.isNotBlank()) {
            Regex("""\b[1-9]\d{5}\b""").find(r.address)?.let {
                r = r.copy(pinCode = it.value)
                c.add("Extracted PIN from address")
            }
        }
        // If we still have no documentNumber but a specific typed number is set,
        // surface it so downstream code (returning-guest lookup) finds it.
        if (r.documentNumber.isBlank()) {
            val fallback = listOf(r.aadhaarNumber, r.passportNumber, r.licenseNumber).firstOrNull { it.isNotBlank() }
            if (fallback != null) {
                r = r.copy(documentNumber = fallback.replace(" ", ""))
                c.add("Synthesized doc# from typed number")
            }
        }
        return r
    }

    // ── Normalization ────────────────────────────────────────────────────────

    private fun normalizeFormats(data: ExtractedIdData, c: MutableList<String>): ExtractedIdData {
        var r = data
        if (r.fullName.isNotBlank() && r.fullName == r.fullName.uppercase()) {
            r = r.copy(fullName = titleCase(r.fullName))
            c.add("Normalized name to title case")
        }
        val ng = when (r.gender.trim().uppercase()) {
            "M", "MALE", "पुरुष" -> "Male"
            "F", "FEMALE", "महिला" -> "Female"
            "T", "TRANSGENDER", "OTHER" -> "Other"
            else -> r.gender
        }
        if (ng != r.gender) {
            r = r.copy(gender = ng)
            c.add("Normalized gender")
        }
        val aadCompact = r.aadhaarNumber.replace(" ", "")
        if (aadCompact.length == 12 && !r.aadhaarNumber.contains(" ")) {
            r = r.copy(aadhaarNumber = aadCompact.chunked(4).joinToString(" "))
            c.add("Formatted Aadhaar with spaces")
        }
        // Trim and normalize whitespace in address.
        if (r.address.isNotBlank()) {
            val cleaned = r.address.replace(Regex("\\s+"), " ")
                .replace(Regex(",\\s*,"), ",")
                .trim()
                .trimEnd(',', ' ')
            if (cleaned != r.address) r = r.copy(address = cleaned)
        }
        if (r.nationality.isBlank()) r = r.copy(nationality = "Indian")
        // Phone normalization: strip leading +91 / 91 / 0
        if (r.mobileNumber.isNotBlank()) {
            val digits = r.mobileNumber.filter { it.isDigit() }
            val ten = when {
                digits.length == 10 -> digits
                digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
                digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
                else -> digits
            }
            if (ten.length == 10 && ten[0] in '6'..'9') {
                r = r.copy(mobileNumber = ten)
            }
        }
        return r
    }

    private fun titleCase(text: String): String =
        text.split(Regex("\\s+")).filter { it.isNotEmpty() }
            .joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }
}
