package org.nextgen.launcher.features.search

import kotlin.math.abs
import kotlin.math.min

/**
 * High-performance fuzzy string matcher featuring Levenshtein distance,
 * prefix matching, word-boundary scoring, and acronym resolution.
 */
object FuzzyMatcher {

    /**
     * Calculates match score between query and target string.
     * Higher score indicates closer match. Returns 0f if no match.
     */
    fun score(target: String, query: String): Float {
        if (query.isBlank()) return 1.0f
        val t = target.trim().lowercase()
        val q = query.trim().lowercase()

        // 1. Exact match
        if (t == q) return 100.0f

        // 2. Starts with query (prefix bonus)
        if (t.startsWith(q)) return 80.0f + (q.length.toFloat() / t.length) * 10f

        // 3. Word boundary starts with query (e.g. "Chrome Browser" matching "bro")
        val words = t.split(" ", "_", "-", ".")
        for (w in words) {
            if (w.startsWith(q)) return 70.0f + (q.length.toFloat() / w.length) * 10f
        }

        // 4. Acronym match (e.g. "YouTube Music" -> "ytm", "Google Play Store" -> "gps")
        val wordAcronym = words.mapNotNull { it.firstOrNull() }.joinToString("")
        val camelAcronym = target.filter { it.isUpperCase() }.lowercase()
        if (wordAcronym.startsWith(q) || camelAcronym.startsWith(q)) return 65.0f

        // 5. Substring containment
        if (t.contains(q)) return 50.0f + (q.length.toFloat() / t.length) * 10f

        // 6. Typo tolerance: compare with the whole label, each word, and each word's beginning
        if (q.length >= 4) {
            val limit = if (q.length >= 7) 2 else 1
            val distance = (words + t).filter { it.isNotEmpty() }
                .flatMap { listOf(it, it.take(q.length)) }.distinct()
                .filter { abs(it.length - q.length) <= limit }
                .minOfOrNull { editDistance(it, q) }
            if (distance != null && distance <= limit) return 50f - distance * 10f
        }

        return 0f
    }

    /** Levenshtein distance that also counts swapping two neighbouring letters as one edit. */
    private fun editDistance(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = min(min(dp[i - 1][j], dp[i][j - 1]) + 1, dp[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    dp[i][j] = min(dp[i][j], dp[i - 2][j - 2] + 1)
                }
            }
        }
        return dp[a.length][b.length]
    }
}
