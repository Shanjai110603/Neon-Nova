package org.nextgen.launcher.features.commands

/**
 * Natural language command parser extracting intent, target entity, and parameters.
 */
class CommandParser(
    private val commandRegistry: CommandRegistry
) {
    data class ParsedCommand(
        val command: LauncherCommand,
        val confidence: Float,
        val parameters: Map<String, String>
    )

    fun parse(input: String): ParsedCommand? {
        val clean = input.trim().lowercase()
        if (clean.isBlank()) return null

        var bestMatch: LauncherCommand? = null
        var highestScore = 0f
        val params = mutableMapOf<String, String>()

        for (cmd in commandRegistry.getAllCommands()) {
            for (kw in cmd.keywords) {
                val score = calculateKeywordSimilarity(clean, kw)
                if (score > highestScore) {
                    highestScore = score
                    bestMatch = cmd

                    // Extract parameters (e.g. "switch profile to work" -> profile: work)
                    if (clean.contains("profile") || clean.contains("mode")) {
                        val parts = clean.split("to", "mode", "profile", "set").map { it.trim() }.filter { it.isNotBlank() }
                        if (parts.isNotEmpty()) {
                            params["target"] = parts.last()
                        }
                    } else if (clean.startsWith("open") || clean.startsWith("launch")) {
                        params["target"] = clean.removePrefix("open").removePrefix("launch").trim()
                    }
                }
            }
        }

        return if (bestMatch != null && highestScore >= 0.60f) {
            ParsedCommand(bestMatch, highestScore, params)
        } else {
            null
        }
    }

    private fun calculateKeywordSimilarity(input: String, keyword: String): Float {
        if (input == keyword) return 1.0f
        if (input.startsWith(keyword) || keyword.startsWith(input)) return 0.85f
        if (input.contains(keyword)) return 0.75f

        val inputWords = input.split(" ")
        val kwWords = keyword.split(" ")
        val overlap = inputWords.intersect(kwWords.toSet()).size
        return if (overlap > 0) 0.65f + (overlap.toFloat() / kwWords.size) * 0.2f else 0f
    }
}
