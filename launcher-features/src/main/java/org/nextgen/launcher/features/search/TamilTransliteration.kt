package org.nextgen.launcher.features.search

/**
 * Phonetic transliteration table for Tamil (தமிழ்) and Tamil-English phonetic queries.
 * Enables users to search in Tamil script or Latin transliteration seamlessly.
 */
object TamilTransliteration {

    private val TAMIL_TO_LATIN = mapOf(
        "அ" to "a", "ஆ" to "aa", "இ" to "i", "ஈ" to "ee", "உ" to "u", "ஊ" to "oo",
        "எ" to "e", "ஏ" to "ae", "ஐ" to "ai", "ஒ" to "o", "ஓ" to "oa", "ஔ" to "au",
        "க" to "ka", "ங" to "nga", "ச" to "cha", "ஞ" to "nya", "ட" to "ta", "ண" to "na",
        "த" to "tha", "ந" to "na", "ப" to "pa", "ம" to "ma", "ய" to "ya", "ர" to "ra",
        "ல" to "la", "வ" to "va", "ழ" to "zha", "ள" to "la", "ற" to "ra", "ன" to "na",
        "க்" to "k", "ச்" to "ch", "ட்" to "t", "த்" to "th", "ப்" to "p", "ம்" to "m"
    )

    private val LATIN_TO_TAMIL_COMMON = mapOf(
        "kamera" to "கேமரா",
        "camera" to "கேமரா",
        "padam" to "படம்",
        "vanakkam" to "வணக்கம்",
        "settings" to "அமைப்புகள்",
        "phone" to "தொலைபேசி",
        "contacts" to "தொடர்புகள்",
        "files" to "கோப்புகள்",
        "calc" to "கால்குலேட்டர்",
        "browser" to "உலாவி",
        "notes" to "குறிப்புகள்"
    )

    /**
     * Translates a Latin search term into Tamil phonetic equivalent or expands query.
     */
    fun getTransliteratedVariants(query: String): List<String> {
        val q = query.trim().lowercase()
        val variants = mutableListOf(q)

        // Check common terms dictionary
        LATIN_TO_TAMIL_COMMON[q]?.let { variants.add(it) }

        // Reverse lookup if Tamil characters entered
        for ((tamil, latin) in TAMIL_TO_LATIN) {
            if (q.contains(tamil)) {
                variants.add(q.replace(tamil, latin))
            }
        }

        return variants.distinct()
    }
}
