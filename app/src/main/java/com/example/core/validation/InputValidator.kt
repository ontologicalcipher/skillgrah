package com.example.core.validation

/**
 * Mirrors SKILLGRAH Flask backend input rules (app/services/__init__.py) for responsive UX.
 * Note: Client validation never replaces authoritative Flask server-side validation.
 */
object InputValidator {

    private val EMAIL_REGEX = Regex("^[^@\\s]{1,64}@[^@\\s]+\\.[^@\\s]+$")
    private val PHONE_ALLOWED_REGEX = Regex("^\\+?[\\d\\-\\s()]+$")
    private val MARKUP_SCHEME_REGEX = Regex("(?i)(?:javascript|data|vbscript):\\S+")

    val ALLOWED_EVIDENCE_MIME_TYPES = setOf(
        "image/jpeg",
        "image/png",
        "image/webp",
        "application/pdf"
    )
    const val MAX_EVIDENCE_BYTES = 5L * 1024L * 1024L // 5 MB limit

    fun isValidEmail(raw: String): Boolean = EMAIL_REGEX.matches(raw.trim())

    /**
     * Exact parity with Flask contact_key(): returns lowercase email or canonical +91XXXXXXXXXX.
     */
    fun normalizeContactKey(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        if (EMAIL_REGEX.matches(value)) return value.lowercase()
        if (!PHONE_ALLOWED_REGEX.matches(value)) return null
        var digits = value.filter { it.isDigit() }
        if (digits.length == 11 && digits.startsWith("0")) digits = digits.drop(1)
        if (digits.length == 12 && digits.startsWith("91")) digits = digits.drop(2)
        return if (digits.length == 10 && digits[0] in "6789") "+91$digits" else null
    }

    fun hasUnsafeMarkup(value: String): Boolean =
        value.contains('<') || value.contains('>') || MARKUP_SCHEME_REGEX.containsMatchIn(value)

    fun validateField(
        raw: String,
        label: String,
        minLen: Int = 1,
        maxLen: Int = 200,
        required: Boolean = true,
        rejectMarkup: Boolean = false
    ): String? {
        val v = raw.trim()
        if (v.isEmpty()) return if (required) "$label is required." else null
        if (v.length !in minLen..maxLen) return "$label must be $minLen to $maxLen characters."
        if (rejectMarkup && hasUnsafeMarkup(v)) return "$label contains invalid markup."
        return null
    }

    fun validatePassword(raw: String): String? =
        if (raw.length < 12) "Password must be at least 12 characters." else null

    /** Public registration strictly allows only 'learner' or 'trainer' (mentor), never 'admin'. */
    fun isAllowedPublicRegistrationRole(apiRole: String): Boolean =
        apiRole == "learner" || apiRole == "trainer"

    fun validateEvidenceFile(mimeType: String?, sizeBytes: Long): String? {
        if (mimeType == null || mimeType !in ALLOWED_EVIDENCE_MIME_TYPES) {
            return "Only JPG, PNG, WebP, or PDF files are accepted."
        }
        if (sizeBytes <= 0L) return "Selected file appears empty."
        if (sizeBytes > MAX_EVIDENCE_BYTES) return "File exceeds the 5 MB limit."
        return null
    }
}
