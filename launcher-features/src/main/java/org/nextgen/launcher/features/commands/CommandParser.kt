package org.nextgen.launcher.features.commands

/**
 * Matches typed text to commands by whole words, so "clock" never triggers "lock".
 */
class CommandParser(
    private val commandRegistry: CommandRegistry
) {
    data class ParsedCommand(
        val command: LauncherCommand,
        val confidence: Float,
        val parameters: Map<String, String>
    )

    /** Returns the command the text asks for, or null if it is not a complete command. */
    fun parse(input: String): ParsedCommand? = rank(input).firstOrNull()?.takeIf { it.confidence >= COMPLETE }

    /** Ranked commands to show while typing, including partially typed ones. */
    fun suggest(input: String): List<ParsedCommand> =
        if (input.isBlank()) commandRegistry.getAllCommands().map { ParsedCommand(it, 0f, emptyMap()) } else rank(input)

    private fun rank(input: String): List<ParsedCommand> {
        val words = words(input)
        if (words.isEmpty()) return emptyList()
        return commandRegistry.getAllCommands()
            .map { ParsedCommand(it, score(words, it), it.extractParameters(words)) }
            .filter { it.confidence > 0f }
            .sortedByDescending { it.confidence }
    }

    private fun score(words: List<String>, command: LauncherCommand): Float = command.keywords.maxOf { phrase ->
        val wanted = words(phrase)
        when {
            words == wanted -> 1f
            // "open" only means "open an app" when it starts the sentence.
            command.id == "open_app" -> if (words.first() == phrase) 0.95f else partial(words, wanted)
            words.containsAll(wanted) -> COMPLETE + 0.3f * wanted.size / words.size
            else -> partial(words, wanted)
        }
    }

    /** Score for text still being typed: every word must begin some keyword. */
    private fun partial(words: List<String>, wanted: List<String>): Float =
        if (words.all { typed -> wanted.any { it.startsWith(typed) } }) 0.3f + 0.2f * words.sumOf { it.length } / wanted.sumOf { it.length }
        else 0f

    private fun words(text: String): List<String> =
        text.lowercase().replace("wi-fi", "wifi").split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.isNotEmpty() }

    private companion object {
        const val COMPLETE = 0.6f
    }
}
