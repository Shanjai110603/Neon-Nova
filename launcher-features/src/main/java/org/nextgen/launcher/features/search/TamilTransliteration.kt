package org.nextgen.launcher.features.search

/**
 * Romanises Tamil script so that Tamil and Latin spellings of an app name can find each other.
 */
object TamilTransliteration {

    private const val PULLI = '்'

    private val VOWELS = mapOf(
        'அ' to "a", 'ஆ' to "aa", 'இ' to "i", 'ஈ' to "ee", 'உ' to "u", 'ஊ' to "oo",
        'எ' to "e", 'ஏ' to "e", 'ஐ' to "ai", 'ஒ' to "o", 'ஓ' to "o", 'ஔ' to "au"
    )

    private val VOWEL_SIGNS = mapOf(
        'ா' to "aa", 'ி' to "i", 'ீ' to "ee", 'ு' to "u", 'ூ' to "oo",
        'ெ' to "e", 'ே' to "e", 'ை' to "ai", 'ொ' to "o", 'ோ' to "o", 'ௌ' to "au"
    )

    private val CONSONANTS = mapOf(
        'க' to "k", 'ங' to "ng", 'ச' to "ch", 'ஞ' to "ny", 'ட' to "t", 'ண' to "n",
        'த' to "th", 'ந' to "n", 'ப' to "p", 'ம' to "m", 'ய' to "y", 'ர' to "r",
        'ல' to "l", 'வ' to "v", 'ழ' to "zh", 'ள' to "l", 'ற' to "r", 'ன' to "n",
        'ஜ' to "j", 'ஷ' to "sh", 'ஸ' to "s", 'ஹ' to "h"
    )

    /** Tamil writes voiced and unvoiced stops with one letter; between vowels they are usually voiced. */
    private val VOICED = mapOf('க' to "g", 'ச' to "s", 'ட' to "d", 'த' to "dh", 'ப' to "b")

    private val LATIN_TO_TAMIL_COMMON = mapOf(
        "camera" to "கேமரா",
        "kamera" to "கேமரா",
        "padam" to "படம்",
        "vanakkam" to "வணக்கம்",
        "settings" to "அமைப்புகள்",
        "phone" to "தொலைபேசி",
        "contacts" to "தொடர்புகள்",
        "files" to "கோப்புகள்",
        "calc" to "கால்குலேட்டர்",
        "calculator" to "கால்குலேட்டர்",
        "browser" to "உலாவி",
        "notes" to "குறிப்புகள்"
    )

    fun containsTamil(text: String): Boolean = text.any { it in '\u0B80'..'\u0BFF' }

    /** Returns the normalised text followed by every alternative spelling worth searching for. */
    fun getTransliteratedVariants(query: String): List<String> {
        val q = query.trim().lowercase()
        val variants = linkedSetOf(q)
        LATIN_TO_TAMIL_COMMON[q]?.let(variants::add)

        if (containsTamil(q)) {
            LATIN_TO_TAMIL_COMMON.filterValues { it == q }.keys.let(variants::addAll)
            for (voiced in listOf(false, true)) {
                val roman = romanise(q, voiced)
                variants += roman
                // People rarely type long vowels: "aa" is usually just "a".
                variants += roman.replace("aa", "a").replace("ee", "i").replace("oo", "u")
            }
        }
        return variants.toList()
    }

    private fun romanise(text: String, voiced: Boolean): String = buildString {
        // Joins two-part vowel signs that some keyboards type as separate characters.
        val s = text.replace("\u0BC6\u0BBE", "\u0BCA").replace("\u0BC7\u0BBE", "\u0BCB").replace("\u0BC6\u0BD7", "\u0BCC")
        for ((i, c) in s.withIndex()) {
            val next = s.getOrNull(i + 1)
            val base = CONSONANTS[c]
            when {
                base != null -> {
                    val previous = s.getOrNull(i - 1)
                    val betweenVowels = previous != null && previous != PULLI && next != PULLI &&
                        (previous in CONSONANTS || previous in VOWELS || previous in VOWEL_SIGNS)
                    append(if (voiced && betweenVowels) VOICED[c] ?: base else base)
                    if (next != PULLI && next !in VOWEL_SIGNS) append('a')
                }
                c in VOWELS -> append(VOWELS[c])
                c in VOWEL_SIGNS -> append(VOWEL_SIGNS[c])
                c != PULLI -> append(c)
            }
        }
    }
}
