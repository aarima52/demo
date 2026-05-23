package com.example.luxuryhotelmanager.scanner.parser

import com.example.luxuryhotelmanager.data.entity.DocumentType
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData

/**
 * Voter ID (EPIC) parser — handles both front and back sides.
 *
 * Front: EPIC number, Elector name, Father/Husband name, Gender, Age or DOB.
 * Back : House No, Street, Village/Town, District, State, PIN.
 *
 * Caller already joins front+back into a single rawText.
 */
object VoterIdParser {

    private val epicRegex = Regex("""\b([A-Z]{3}[0-9]{7})\b""")
    private val epicLooseRegex = Regex("""\b([A-Za-z]{3}\d{6,8})\b""")

    private val electorNameRegex = Regex(
        """(?:Elector'?s?\s*Name|Name\s*of\s*Elector|Name)\s*[:\-]?\s*([A-Za-z][A-Za-z\s\.]{2,40})""",
        RegexOption.IGNORE_CASE
    )
    private val relationRegex = Regex(
        """(?:Father'?s?\s*Name|Husband'?s?\s*Name|Mother'?s?\s*Name|Guardian'?s?\s*Name|S[/\\]O|D[/\\]O|W[/\\]O|H[/\\]O)\s*[:\-]?\s*([A-Za-z][A-Za-z\s\.]{2,40})""",
        RegexOption.IGNORE_CASE
    )

    private val dobLabelRegex = Regex(
        """(?:DOB|Date\s*of\s*Birth|D\.O\.B|जन्म\s*तिथि)\s*[:\-]?\s*(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{2,4}|\d{4})""",
        RegexOption.IGNORE_CASE
    )
    private val ageLabelRegex = Regex(
        """(?:Age(?:\s*as\s*on)?|आयु)\s*[:\-]?\s*(\d{1,3})""",
        RegexOption.IGNORE_CASE
    )
    private val anyDateRegex = Regex("""\b(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{4})\b""")

    private val addressLabelRegex = Regex(
        """(?:Address|Permanent\s*Address|Residential\s*Address|पता)\s*[:\-]?\s*([\s\S]*?)(?=\b[1-9]\d{5}\b|${'$'})""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)
    )

    private val houseRegex      = Regex("""(?:House\s*(?:No\.?)?|H\.?\s*No\.?|Flat\s*No\.?|H#)\s*[:\-]?\s*([A-Za-z0-9/\-]+)""", RegexOption.IGNORE_CASE)
    private val streetRegex     = Regex("""(?:Street|Lane|Road|Marg|Nagar|Colony|Mohalla|Ward)\s*[:\-]?\s*(.+)""", RegexOption.IGNORE_CASE)
    private val villageRegex    = Regex("""(?:Village|Gram|Town|City|Vill\.?)\s*[:\-]?\s*(.+)""", RegexOption.IGNORE_CASE)
    private val postOfficeRegex = Regex("""(?:Post\s*(?:Office)?|P\.?O\.?)\s*[:\-]?\s*(.+)""", RegexOption.IGNORE_CASE)
    private val districtRegex   = Regex("""(?:District|Dist\.?|Zila)\s*[:\-]?\s*(.+)""", RegexOption.IGNORE_CASE)
    private val stateRegex      = Regex("""(?:State|Rajya)\s*[:\-]?\s*(.+)""", RegexOption.IGNORE_CASE)
    private val pinRegex        = Regex("""\b([1-9][0-9]{5})\b""")

    private val constituencyRegex = Regex(
        """(?:Constituency|Assembly|Vidhan\s*Sabha|Lok\s*Sabha)\s*[:\-]?\s*(.+)""",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawText: String): ExtractedIdData {
        val cleaned = OcrPostProcessor.contextCorrect(OcrPostProcessor.cleanText(rawText))
        val lines   = cleaned.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

        // 1. EPIC number — tight then loose.
        val epicNumber = epicRegex.find(cleaned)?.groupValues?.get(1)
            ?: epicLooseRegex.find(cleaned)?.groupValues?.get(1)?.uppercase() ?: ""

        // 2. Name
        val name = extractName(cleaned, lines)

        // 3. Father / Husband
        val relationName = relationRegex.find(cleaned)?.groupValues?.get(1)
            ?.let { OcrPostProcessor.cleanName(it) } ?: ""

        // 4. DOB / Age
        val dob = extractDob(cleaned)

        // 5. Gender
        val gender = OcrPostProcessor.extractGender(cleaned)

        // 6. Address
        val (address, pinCode) = extractAddress(cleaned, lines)

        // 7. Constituency
        val constituency = constituencyRegex.find(cleaned)?.groupValues?.get(1)
            ?.lineSequence()?.firstOrNull()?.trim() ?: ""

        val confidence = run {
            var s = 0f
            if (epicNumber.isNotBlank()) s += 0.35f
            if (name.isNotBlank())       s += 0.25f
            if (dob.isNotBlank())        s += 0.15f
            if (gender.isNotBlank())     s += 0.10f
            if (address.isNotBlank())    s += 0.15f
            s.coerceIn(0f, 1f)
        }

        return ExtractedIdData(
            documentType    = DocumentType.VOTER_ID,
            documentNumber  = epicNumber,
            fullName        = name,
            dob             = dob,
            gender          = gender,
            address         = if (constituency.isNotBlank() && address.isNotBlank())
                "$address (Constituency: $constituency)" else address,
            nationality     = "Indian",
            fatherName      = relationName,
            parentName      = relationName,
            pinCode         = pinCode,
            rawText         = rawText,
            confidenceScore = confidence,
            fieldConfidences = mapOf(
                "epicNumber"     to if (epicNumber.isNotBlank()) 1.0f else 0f,
                "documentNumber" to if (epicNumber.isNotBlank()) 1.0f else 0f,
                "fullName"       to if (name.isNotBlank())   0.9f else 0f,
                "dob"            to if (dob.isNotBlank())    0.9f else 0f,
                "gender"         to if (gender.isNotBlank()) 1.0f else 0f,
                "address"        to if (address.isNotBlank()) 0.85f else 0f,
                "pinCode"        to if (pinCode.length == 6) 1.0f else 0f
            )
        )
    }

    // ── Name ──────────────────────────────────────────────────────────────

    private fun extractName(cleaned: String, lines: List<String>): String {
        electorNameRegex.find(cleaned)?.groupValues?.get(1)?.trim()?.let {
            val n = OcrPostProcessor.cleanName(it)
            if (n.length > 3) return n
        }
        val skipWords = setOf(
            "ELECTION", "COMMISSION", "INDIA", "VOTER", "IDENTITY", "CARD", "EPIC",
            "ELECTOR", "ASSEMBLY", "CONSTITUENCY", "DISTRICT", "STATE", "MALE",
            "FEMALE", "ADDRESS", "PHOTO", "POLLING", "BOOTH", "SERIAL",
            "PINCODE", "NAME", "FATHER", "HUSBAND", "AGE"
        )
        val relationIdx = lines.indexOfFirst { l ->
            l.contains("Father", ignoreCase = true) || l.contains("Husband", ignoreCase = true) ||
            l.contains("S/O", ignoreCase = true) || l.contains("D/O", ignoreCase = true)
        }
        val searchUntil = if (relationIdx > 0) relationIdx else lines.size
        for (i in 0 until searchUntil) {
            val l = lines[i]
            val words = l.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.size !in 2..5) continue
            if (!words.all { w -> w.all { c -> c.isLetter() || c == '.' } }) continue
            val upper = words.map { it.uppercase() }
            if (upper.any { it in skipWords }) continue
            if (words.all { it[0].isUpperCase() }) {
                val candidate = OcrPostProcessor.cleanName(l)
                if (candidate.length > 3) return candidate
            }
        }
        if (relationIdx > 0) {
            for (offset in 1..3) {
                val idx = relationIdx - offset
                if (idx < 0) break
                val prev = lines[idx]
                val words = prev.split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (words.size in 2..5 && words.all { w -> w.all { c -> c.isLetter() || c == '.' } }) {
                    val candidate = OcrPostProcessor.cleanName(prev)
                    if (candidate.length > 3) return candidate
                }
            }
        }
        return ""
    }

    // ── DOB / Age ─────────────────────────────────────────────────────────

    private fun extractDob(cleaned: String): String {
        dobLabelRegex.find(cleaned)?.groupValues?.get(1)?.let {
            if (it.matches(Regex("""\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{4}"""))) return it.replace(Regex("[\\-\\.]"), "/")
            if (it.matches(Regex("""\d{4}"""))) return it
        }
        ageLabelRegex.find(cleaned)?.groupValues?.get(1)?.toIntOrNull()?.let { age ->
            if (age in 18..120) {
                val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) - age
                return year.toString()
            }
        }
        anyDateRegex.find(cleaned)?.groupValues?.get(1)?.let { return it.replace(Regex("[\\-\\.]"), "/") }
        return ""
    }

    // ── Address ───────────────────────────────────────────────────────────

    private fun extractAddress(cleaned: String, lines: List<String>): Pair<String, String> {
        val pin = pinRegex.find(cleaned)?.groupValues?.get(1) ?: ""

        addressLabelRegex.find(cleaned)?.groupValues?.get(1)?.let { raw ->
            val addr = raw.replace("\n", ", ")
                .replace(Regex(",\\s*,"), ",").trim().trimEnd(',', ' ')
            if (addr.length > 5) {
                val full = if (pin.isNotBlank()) "$addr, $pin" else addr
                return Pair(full, pin)
            }
        }

        val parts = mutableListOf<String>()
        houseRegex.find(cleaned)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }?.let { parts.add("H.No $it") }
        streetRegex.find(cleaned)?.groupValues?.get(1)?.lineSequence()?.firstOrNull()?.trim()
            ?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        villageRegex.find(cleaned)?.groupValues?.get(1)?.lineSequence()?.firstOrNull()?.trim()
            ?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        postOfficeRegex.find(cleaned)?.groupValues?.get(1)?.lineSequence()?.firstOrNull()?.trim()
            ?.takeIf { it.isNotBlank() }?.let { parts.add("P.O. $it") }
        districtRegex.find(cleaned)?.groupValues?.get(1)?.lineSequence()?.firstOrNull()?.trim()
            ?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        stateRegex.find(cleaned)?.groupValues?.get(1)?.lineSequence()?.firstOrNull()?.trim()
            ?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        if (pin.isNotBlank()) parts.add(pin)
        if (parts.isNotEmpty()) return Pair(parts.joinToString(", "), pin)

        val epicIdx = lines.indexOfFirst { l -> Regex("""\b[A-Z]{3}[0-9]{7}\b""").containsMatchIn(l) }
        val startSearch = if (epicIdx >= 0) epicIdx + 1 else lines.size / 2
        val addrLines = mutableListOf<String>()
        for (i in startSearch until lines.size) {
            val l = lines[i]
            val u = l.uppercase()
            if (u.contains("ELECTION") || u.contains("COMMISSION") || u.contains("BOOTH") || u.contains("POLL")) continue
            if (l.length < 3) continue
            addrLines.add(l)
            if (l.contains(Regex("""\b[1-9]\d{5}\b"""))) break
        }
        if (addrLines.isNotEmpty()) {
            val addr = addrLines.joinToString(", ").trim()
            return Pair(addr, pin)
        }
        return Pair("", pin)
    }
}
