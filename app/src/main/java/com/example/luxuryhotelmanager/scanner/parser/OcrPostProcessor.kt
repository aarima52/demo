package com.example.luxuryhotelmanager.scanner.parser

/**
 * Common helpers for cleaning and normalizing raw OCR text.
 *
 * Includes a **contextual character corrector**: ML Kit sometimes mis-reads
 *  – `O` ↔ `0`,  `I/l` ↔ `1`, `S` ↔ `5`, `B` ↔ `8`, `Z` ↔ `2`, `G` ↔ `6`.
 *
 * The corrector inspects each ambiguous character's neighbors:
 *   • In a run of digits  → coerce letters to digits  (O→0, S→5, B→8, …).
 *   • In a run of letters → coerce digits to letters  (0→O, 5→S, 8→B, …).
 */
object OcrPostProcessor {

    // Same characters mapped both directions; lookup tables shared by both
    // contextual correctors.
    private val LETTER_TO_DIGIT = mapOf(
        'O' to '0', 'o' to '0', 'D' to '0',
        'I' to '1', 'l' to '1', '|' to '1',
        'Z' to '2', 'z' to '2',
        'E' to '3',
        'A' to '4',
        'S' to '5', 's' to '5',
        'G' to '6', 'b' to '6',
        'T' to '7',
        'B' to '8',
        'g' to '9', 'q' to '9'
    )
    private val DIGIT_TO_LETTER = mapOf(
        '0' to 'O',
        '1' to 'I',
        '2' to 'Z',
        '5' to 'S',
        '8' to 'B',
        '6' to 'G'
    )

    // ── Public API ──────────────────────────────────────────────────────────

    fun cleanText(text: String): String {
        return text
            .replace("\r", "")
            .replace("\t", " ")
            // Strip control characters but keep newlines.
            .replace(Regex("[\\x00-\\x09\\x0B-\\x1F]"), "")
            .replace(Regex(" {2,}"), " ")
            // Normalize unicode dashes
            .replace('–', '-').replace('—', '-').replace('−', '-')
            .trim()
    }

    /**
     * Context-aware corrector: scans the text and adjusts ambiguous characters
     * based on their immediate neighborhood (within a 3-char window).
     */
    fun contextCorrect(text: String): String {
        if (text.length < 3) return text
        val out = StringBuilder(text.length)
        for (i in text.indices) {
            val c = text[i]
            // Find nearest non-space chars left and right.
            val left = (i - 1 downTo maxOf(0, i - 2)).map { text[it] }.firstOrNull { !it.isWhitespace() }
            val right = (i + 1..minOf(text.length - 1, i + 2)).map { text[it] }.firstOrNull { !it.isWhitespace() }

            val inDigitRun = (left?.isDigit() == true) && (right?.isDigit() == true)
            val inLetterRun = (left?.isLetter() == true) && (right?.isLetter() == true)

            val replaced = when {
                inDigitRun && LETTER_TO_DIGIT.containsKey(c) -> LETTER_TO_DIGIT[c]!!
                inLetterRun && DIGIT_TO_LETTER.containsKey(c) -> DIGIT_TO_LETTER[c]!!
                else -> c
            }
            out.append(replaced)
        }
        return out.toString()
    }

    // ── Cheap field extractors used by several parsers ─────────────────────

    fun extractDate(text: String): String {
        // Try DD/MM/YYYY, DD-MM-YYYY, DD.MM.YYYY (also 1-digit days/months)
        Regex("""\b(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{4})\b""").find(text)?.groupValues?.get(1)?.let {
            return it.replace(Regex("[\\-\\.]"), "/")
        }
        // Try YYYY only (year of birth)
        Regex("""\b(19[3-9]\d|20[0-3]\d)\b""").find(text)?.groupValues?.get(1)?.let { return it }
        return ""
    }

    /**
     * Fixed `extractGender` — supports MALE at start-of-line and bilingual labels.
     * Returns "" when nothing matches.
     */
    fun extractGender(text: String): String {
        val upper = text.uppercase()
        return when {
            Regex("\\bFEMALE\\b").containsMatchIn(upper) || upper.contains("महिला") -> "Female"
            Regex("\\bMALE\\b").containsMatchIn(upper) || upper.contains("पुरुष") -> "Male"
            Regex("\\bTRANSGENDER\\b").containsMatchIn(upper) || upper.contains("तृतीय") -> "Transgender"
            else -> ""
        }
    }

    fun extractPinCode(text: String): String {
        return Regex("""\b([1-9][0-9]{5})\b""").find(text)?.groupValues?.get(1) ?: ""
    }

    /**
     * Generic name cleaner. Drops digits, punctuation noise (|, ?, *, !),
     * collapses spaces, and converts to Title Case.
     */
    fun cleanName(rawName: String): String {
        if (rawName.isBlank()) return ""
        return rawName
            .replace(Regex("[^A-Za-z\\s.'-]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .split(' ')
            .filter { it.length > 1 || it == "." }
            .joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }
    }
}
