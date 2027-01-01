package org.nextgen.launcher.features.search

import kotlinx.coroutines.CancellationException

/**
 * Runs every provider and ranks the combined results. Apps are filtered by the providers' own source,
 * so hidden apps never reach this class.
 */
class UniversalSearchEngine(private val providers: List<SearchProvider>) {

    suspend fun query(text: String): List<SearchResult> {
        if (text.isBlank()) return emptyList()
        return providers.flatMap { provider ->
            try {
                provider.search(text)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList() // one failing provider must not break search
            }
        }.sortedByDescending { it.score }
    }
}
