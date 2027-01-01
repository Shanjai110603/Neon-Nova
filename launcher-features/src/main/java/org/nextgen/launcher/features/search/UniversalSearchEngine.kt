package org.nextgen.launcher.features.search

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Universal search engine coordinating multiple providers with ranking,
 * exclusion lists, and recent history.
 */
class UniversalSearchEngine(
    private val providers: List<SearchProvider>
) {
    private val _searchResults = MutableStateFlow<List<SearchResult>>(emptyList())
    val searchResults: StateFlow<List<SearchResult>> = _searchResults.asStateFlow()

    private val searchHistory = mutableListOf<String>()
    private val excludedPackages = mutableSetOf<String>()

    fun setExcludedPackages(packages: Set<String>) {
        excludedPackages.clear()
        excludedPackages.addAll(packages)
    }

    suspend fun query(text: String) {
        if (text.isBlank()) {
            _searchResults.value = emptyList()
            return
        }

        val aggregated = mutableListOf<SearchResult>()
        for (provider in providers) {
            try {
                val results = provider.search(text)
                for (r in results) {
                    // Check exclusion filter
                    if (r.id.startsWith("app:")) {
                        val pkg = r.id.removePrefix("app:").substringBefore("/")
                        if (excludedPackages.contains(pkg)) continue
                    }
                    aggregated.add(r)
                }
            } catch (_: Exception) {
                // Provider failure isolation
            }
        }

        // Sort globally by score
        aggregated.sortByDescending { it.score }
        _searchResults.value = aggregated

        // Add to history if non-empty
        if (text.length >= 2 && !searchHistory.contains(text)) {
            searchHistory.add(0, text)
            if (searchHistory.size > 20) searchHistory.removeAt(searchHistory.lastIndex)
        }
    }

    fun getRecentSearches(): List<String> = searchHistory.toList()

    fun clearHistory() {
        searchHistory.clear()
    }
}
