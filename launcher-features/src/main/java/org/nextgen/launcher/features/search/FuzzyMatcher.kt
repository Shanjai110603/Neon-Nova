package org.nextgen.launcher.features.search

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

        // 6. Typo tolerance: Levenshtein distance for close strings
        if (q.length >= 3) {
            val dist = levenshteinDistance(t.take(q.length + 2), q)
            if (dist <= 1) return 40.0f
            if (q.length >= 5 && dist <= 2) return 30.0f
        }

        return 0f
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }

        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j

        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = min(
                    dp[i - 1][j] + 1, // deletion
                    min(
                        dp[i][j - 1] + 1, // insertion
                        dp[i - 1][j - 1] + cost // substitution
                    )
                )
            }
        }
        return dp[s1.length][s2.length]
    }
}
