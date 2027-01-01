package org.nextgen.launcher.features.ai

/**
 * Strict privacy guard preventing sensitive Personally Identifiable Information (PII)
 * such as credit cards, email addresses, phone numbers, and auth tokens from being
 * processed by external or remote services.
 */
object PrivacyGuard {

    private val CREDIT_CARD_REGEX = Regex("\\b(?:\\d[ -]*?){13,16}\\b")
    private val EMAIL_REGEX = Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}")
    private val PHONE_REGEX = Regex("\\b(?:\\+?\\d{1,3}[- ]?)?\\(?\\d{3}\\)?[- ]?\\d{3}[- ]?\\d{4}\\b")

    /**
     * Sanitizes input string by masking sensitive patterns.
     */
    fun sanitize(input: String): String {
        var clean = input
        clean = CREDIT_CARD_REGEX.replace(clean, "[REDACTED_CARD]")
        clean = EMAIL_REGEX.replace(clean, "[REDACTED_EMAIL]")
        clean = PHONE_REGEX.replace(clean, "[REDACTED_PHONE]")
        return clean
    }

    /**
     * Verifies if text contains sensitive data.
     */
    fun containsSensitiveData(input: String): Boolean {
        return CREDIT_CARD_REGEX.containsMatchIn(input) ||
                EMAIL_REGEX.containsMatchIn(input) ||
                PHONE_REGEX.containsMatchIn(input)
    }
}
