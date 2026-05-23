package com.example.luxuryhotelmanager.scanner.parser

import com.example.luxuryhotelmanager.data.entity.DocumentType
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData

/**
 * PAN Card parser.
 *
 * PAN cards have: PAN number (AAAAA9999A), Name, Father's Name, DOB.
 * Note: PAN cards do NOT have address or gender — we skip those.
 *
 * Modern PAN layouts label fields explicitly; legacy cards print the holder
 * name and father name in ALL CAPS on consecutive lines.
 */
object PanCardParser {

    private val panRegex = Regex("""\b([A-Z]{5}[0-9]{4}[A-Z])\b""")
    private val panLooseRegex = Regex("""\b([A-Za-z]{5}\d{4}[A-Za-z])\b""")

    private val dobLabelRegex = Regex(
        """(?:Date\s*of\s*Birth|DOB|D\.O\.B|जन्म)\s*[:\-/]?\s*(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{2,4})""",
        RegexOption.IGNORE_CASE
    )
    private val anyDateRegex = Regex("""\b(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{4})\b""")

    private val nameLabelRegex = Regex(
        """(?:^|\n)\s*Name\s*[:\-]?\s*([A-Za-z][A-Za-z\s\.]{2,40})""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)
    )
    private val fatherLabelRegex = Regex(
        """(?:Father'?s?\s*Name|Father|पिता\s*का\s*नाम)\s*[:\-]?\s*([A-Za-z][A-Za-z\s\.]{2,40})""",
        RegexOption.IGNORE_CASE
    )

    private val skipWords = setOf(
        "INCOME", "TAX", "DEPARTMENT", "INDIA", "PERMANENT", "ACCOUNT", "NUMBER",
        "CARD", "GOVERNMENT", "ISSUED", "SIGNATURE", "SIGN", "PHOTO", "VALID",
        "NAME", "FATHER", "DATE", "BIRTH", "NAMEFATHERS"
    )

    fun parse(rawText: String): ExtractedIdData {
        val cleaned = OcrPostProcessor.contextCorrect(OcrPostProcessor.cleanText(rawText))
        val lines = cleaned.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

        // 1. PAN number — strict pattern first, loose fallback (then upper-case it).
        val panNumber = panRegex.find(cleaned)?.groupValues?.get(1)
            ?: panLooseRegex.find(cleaned)?.groupValues?.get(1)?.uppercase() ?: ""

        // 2. DOB — labeled first, else any date.
        val dobLabeled = dobLabelRegex.find(cleaned)?.groupValues?.get(1)
            ?.replace(Regex("[\\-\\.]"), "/")
        val dob = dobLabeled
            ?: anyDateRegex.find(cleaned)?.groupValues?.get(1)?.replace(Regex("[\\-\\.]"), "/")
            ?: ""

        // 3. Labeled name extraction.
        var name = extractLabeledName(nameLabelRegex, cleaned) ?: ""
        var fatherName = extractLabeledName(fatherLabelRegex, cleaned) ?: ""

        // 4. Fallback: ALL-CAPS lines that aren't blacklisted.
        if (name.isEmpty() || fatherName.isEmpty()) {
            val candidates = lines.filter { l ->
                val words = l.split(Regex("\\s+")).filter { it.isNotEmpty() }
                words.size in 2..5 &&
                    words.all { w -> w.all { c -> c.isUpperCase() || c == '.' } } &&
                    words.none { w -> w.uppercase() in skipWords } &&
                    !l.contains(Regex("""\d""")) &&
                    l != panNumber
            }
            if (name.isEmpty() && candidates.isNotEmpty()) name = OcrPostProcessor.cleanName(candidates[0])
            if (fatherName.isEmpty() && candidates.size > 1) fatherName = OcrPostProcessor.cleanName(candidates[1])
        }

        // 5. Final fallback: when "Name" appears on its own line and the value is on the next.
        if (name.isEmpty() || fatherName.isEmpty()) {
            for (i in lines.indices) {
                val l = lines[i]
                if (l.equals("name", ignoreCase = true) && i + 1 < lines.size && name.isEmpty()) {
                    val next = lines[i + 1].replace(Regex("[^a-zA-Z ]"), "").trim()
                    if (next.length > 3) name = OcrPostProcessor.cleanName(next)
                }
                if (l.contains("father", ignoreCase = true) && fatherName.isEmpty() && i + 1 < lines.size) {
                    val next = lines[i + 1].replace(Regex("[^a-zA-Z ]"), "").trim()
                    if (next.length > 3) fatherName = OcrPostProcessor.cleanName(next)
                }
            }
        }

        val confidence = run {
            var s = 0f
            if (panNumber.isNotBlank()) s += 0.40f
            if (name.isNotBlank())      s += 0.30f
            if (dob.isNotBlank())       s += 0.20f
            if (fatherName.isNotBlank()) s += 0.10f
            s.coerceIn(0f, 1f)
        }

        return ExtractedIdData(
            documentType    = DocumentType.PAN,
            documentNumber  = panNumber,
            fullName        = name,
            dob             = dob,
            gender          = "",
            address         = "",
            nationality     = "Indian",
            fatherName      = fatherName,
            parentName      = fatherName,
            rawText         = rawText,
            confidenceScore = confidence,
            fieldConfidences = mapOf(
                "panNumber"      to if (panNumber.isNotBlank()) 1.0f else 0f,
                "documentNumber" to if (panNumber.isNotBlank()) 1.0f else 0f,
                "fullName"       to if (name.isNotBlank()) 0.9f else 0f,
                "dob"            to if (dob.isNotBlank()) 0.9f else 0f
            )
        )
    }

    private fun extractLabeledName(regex: Regex, text: String): String? {
        return regex.find(text)?.groupValues?.get(1)
            ?.replace(Regex("[^a-zA-Z\\s.]"), "")?.trim()
            ?.takeIf { it.length > 2 }
            ?.let { OcrPostProcessor.cleanName(it) }
    }
}
