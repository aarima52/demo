package com.example.luxuryhotelmanager.scanner.pipeline

import com.example.luxuryhotelmanager.data.entity.GuestEntity
import com.example.luxuryhotelmanager.data.repository.GuestRepository

class DuplicateDetector(private val guestRepository: GuestRepository) {
    data class DuplicateResult(val isDuplicate: Boolean, val matchedGuest: GuestEntity?, val matchPercentage: Float, val matchReason: String)

    suspend fun checkDuplicate(documentNumber: String, fullName: String, dob: String): DuplicateResult {
        if (documentNumber.isBlank() && fullName.isBlank()) return DuplicateResult(false, null, 0f, "")
        val all = guestRepository.getAllGuestsSnapshot()
        if (documentNumber.isNotBlank()) {
            val cleaned = documentNumber.replace("[\\s-]".toRegex(), "").uppercase()
            val match = all.find { it.documentNumber.replace("[\\s-]".toRegex(), "").uppercase() == cleaned && cleaned.length >= 4 }
            if (match != null) return DuplicateResult(true, match, 1f, "Same document: $documentNumber")
        }
        if (fullName.isNotBlank() && dob.isNotBlank()) {
            val match = all.find { nameSimilarity(fullName, it.fullName) > 0.85f && it.dob == dob }
            if (match != null) return DuplicateResult(true, match, 0.85f, "Same name+DOB: ${match.fullName}")
        }
        return DuplicateResult(false, null, 0f, "")
    }

    private fun nameSimilarity(a: String, b: String): Float {
        val s1 = a.trim().uppercase(); val s2 = b.trim().uppercase()
        if (s1 == s2) return 1f; if (s1.isEmpty() || s2.isEmpty()) return 0f
        return (1f - levenshtein(s1, s2).toFloat() / maxOf(s1.length, s2.length)).coerceIn(0f, 1f)
    }

    private fun levenshtein(s1: String, s2: String): Int {
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }
        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j
        for (i in 1..s1.length) for (j in 1..s2.length) {
            dp[i][j] = minOf(dp[i-1][j]+1, dp[i][j-1]+1, dp[i-1][j-1] + if (s1[i-1]==s2[j-1]) 0 else 1)
        }
        return dp[s1.length][s2.length]
    }
}
