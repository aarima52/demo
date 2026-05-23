package com.example.luxuryhotelmanager.scanner.pipeline

import com.example.luxuryhotelmanager.data.entity.DocumentType

/**
 * Field-level confidence scorer. Combines regex validation (strong signal),
 * length heuristics (weak signal), and document-type context.
 */
object OcrConfidenceScorer {
    data class FieldConfidence(
        val fieldName: String, val value: String,
        val confidence: Float, val source: String
    ) {
        val isHighConfidence get() = confidence >= 0.8f
        val isMediumConfidence get() = confidence in 0.5f..0.8f
        val isLowConfidence get() = confidence < 0.5f
    }

    data class DocumentConfidence(
        val overallScore: Float,
        val fieldConfidences: Map<String, FieldConfidence>,
        val warnings: List<String>
    )

    fun scoreDocument(
        documentType: DocumentType,
        fullName: String, dob: String, gender: String, address: String,
        documentNumber: String, aadhaarNumber: String, passportNumber: String,
        licenseNumber: String, pinCode: String, nationality: String,
        expiryDate: String, issueDate: String, parentName: String
    ): DocumentConfidence {
        val fields = mutableMapOf<String, FieldConfidence>()
        val warnings = mutableListOf<String>()

        fields["fullName"] = sf("fullName", fullName, ::vName)
        fields["dob"] = sf("dob", dob, ::vDob)
        fields["gender"] = sf("gender", gender, ::vGender)
        fields["address"] = sf("address", address, ::vAddr)
        fields["documentNumber"] = sf("documentNumber", documentNumber) { vDocNum(it, documentType) }
        fields["pinCode"] = sf("pinCode", pinCode, ::vPin)
        fields["nationality"] = sf("nationality", nationality, ::vNat)
        fields["parentName"] = sf("parentName", parentName, ::vName)

        when (documentType) {
            DocumentType.AADHAAR -> {
                fields["aadhaarNumber"] = sf("aadhaarNumber", aadhaarNumber, ::vAadhaar)
                if (aadhaarNumber.isEmpty()) warnings.add("Aadhaar number not detected")
            }
            DocumentType.PASSPORT -> {
                fields["passportNumber"] = sf("passportNumber", passportNumber, ::vPassport)
                fields["expiryDate"] = sf("expiryDate", expiryDate, ::vDob)
                fields["issueDate"]  = sf("issueDate", issueDate, ::vDob)
            }
            DocumentType.DRIVING_LICENSE -> {
                fields["licenseNumber"] = sf("licenseNumber", licenseNumber, ::vDL)
                fields["expiryDate"]    = sf("expiryDate", expiryDate, ::vDob)
                fields["issueDate"]     = sf("issueDate", issueDate, ::vDob)
            }
            DocumentType.PAN -> {
                // Use the document number itself with PAN-specific validator.
                fields["documentNumber"] = sf("documentNumber", documentNumber, ::vPan)
            }
            DocumentType.VOTER_ID -> {
                fields["documentNumber"] = sf("documentNumber", documentNumber, ::vVoter)
            }
            else -> { /* nothing */ }
        }

        // Warnings for missing / low-confidence required fields.
        fields.filter { it.value.isLowConfidence && it.value.value.isNotEmpty() }
            .forEach { warnings.add("${it.key}: low confidence — verify") }
        fields.filter { it.value.value.isEmpty() && it.key in listOf("fullName", "documentNumber") }
            .forEach { warnings.add("${it.key}: not detected — manual entry required") }

        // Overall = mean of confidences for non-empty fields.
        val scored = fields.filter { it.value.value.isNotEmpty() }
        val overall = if (scored.isNotEmpty()) scored.values.map { it.confidence }.average().toFloat() else 0f
        return DocumentConfidence(overall.coerceIn(0f, 1f), fields, warnings)
    }

    private fun sf(n: String, v: String, validator: (String) -> Float): FieldConfidence {
        if (v.isBlank()) return FieldConfidence(n, v, 0f, "empty")
        val s = validator(v)
        val source = when { s >= 0.8f -> "regex"; s >= 0.5f -> "ocr"; else -> "low" }
        return FieldConfidence(n, v, s, source)
    }

    // ── Validators ──────────────────────────────────────────────────────

    private fun vName(n: String): Float {
        if (n.length < 2) return 0.1f
        val valid = n.matches(Regex("^[A-Za-z\\s.'\\-]+$"))
        val multi = n.trim().split("\\s+".toRegex()).size >= 2
        return when {
            valid && multi && n.length in 4..50 -> 0.95f
            valid && multi -> 0.85f
            valid -> 0.7f
            multi -> 0.55f
            else -> 0.3f
        }
    }

    private fun vDob(d: String): Float {
        if (d.isBlank()) return 0f
        val v = d.trim()
        val full = listOf(Regex("""\d{2}[/\-\.]\d{2}[/\-\.]\d{4}"""), Regex("""\d{4}[/\-\.]\d{2}[/\-\.]\d{2}"""))
        val short = Regex("""\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{4}""")
        val yearOnly = Regex("""^(19|20)\d{2}$""")
        return when {
            full.any { it.matches(v) } -> 0.95f
            short.matches(v) -> 0.88f
            yearOnly.matches(v) -> 0.6f
            else -> 0.25f
        }
    }

    private fun vGender(g: String): Float {
        val v = g.trim().uppercase()
        return if (v in listOf("MALE", "FEMALE", "M", "F", "OTHER", "TRANSGENDER")) 1f else 0.2f
    }

    private fun vAddr(a: String): Float {
        if (a.length < 10) return 0.2f
        val hasComma = a.contains(",")
        val hasPin = a.contains(Regex("""\d{6}"""))
        return when {
            hasComma && hasPin -> 0.9f
            hasComma || hasPin -> 0.7f
            a.length > 30 -> 0.55f
            a.length > 20 -> 0.45f
            else -> 0.3f
        }
    }

    private fun vDocNum(n: String, t: DocumentType): Float = when (t) {
        DocumentType.AADHAAR -> vAadhaar(n)
        DocumentType.PASSPORT -> vPassport(n)
        DocumentType.DRIVING_LICENSE -> vDL(n)
        DocumentType.PAN -> vPan(n)
        DocumentType.VOTER_ID -> vVoter(n)
        else -> if (n.length >= 4) 0.5f else 0.1f
    }

    private fun vAadhaar(n: String): Float {
        val c = n.replace(Regex("[\\s-]"), "")
        return when {
            c.matches(Regex("""\d{12}""")) -> 0.95f
            c.length == 12 -> 0.6f
            else -> 0.2f
        }
    }
    private fun vPassport(n: String): Float = when {
        n.matches(Regex("""[A-Z]\d{7}""")) -> 0.95f
        n.matches(Regex("""[A-Za-z]\d{6,7}""")) -> 0.75f
        else -> 0.2f
    }
    private fun vDL(n: String): Float {
        val c = n.replace(Regex("[\\s-]"), "")
        return when {
            c.matches(Regex("""[A-Z]{2}\d{2}(?:19|20)\d{2}\d{7}""")) -> 0.95f
            c.matches(Regex("""[A-Z]{2}\d{13}""")) -> 0.85f
            c.matches(Regex("""[A-Za-z]{2}[\d]+""")) && c.length in 12..16 -> 0.65f
            else -> 0.2f
        }
    }
    private fun vPan(n: String): Float = when {
        n.matches(Regex("""[A-Z]{5}\d{4}[A-Z]""")) -> 0.95f
        n.matches(Regex("""[A-Za-z]{5}\d{4}[A-Za-z]""")) -> 0.7f
        else -> 0.2f
    }
    private fun vVoter(n: String): Float = when {
        n.matches(Regex("""[A-Z]{3}\d{7}""")) -> 0.95f
        n.matches(Regex("""[A-Za-z]{3}\d{6,7}""")) -> 0.7f
        else -> 0.2f
    }
    private fun vPin(p: String): Float {
        val c = p.replace(Regex("\\s"), "")
        return when {
            c.matches(Regex("""[1-9]\d{5}""")) -> 0.95f
            c.matches(Regex("""\d{6}""")) -> 0.7f
            else -> 0.1f
        }
    }
    private fun vNat(n: String): Float {
        val v = n.trim().uppercase()
        return when {
            v in listOf("INDIAN", "INDIA", "IND") -> 1f
            v.length >= 3 -> 0.7f
            else -> 0.2f
        }
    }
}
