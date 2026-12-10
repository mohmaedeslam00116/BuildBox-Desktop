package com.buildbox.desktop

/**
 * TOOL-06: Redact sensitive tokens and credentials before displaying or copying
 * tool outputs, error details, or diagnostic traces.
 */
object HarnessSecretRedactor {
    private val patterns = listOf(
        Regex("""gh[pousr]_[A-Za-z0-9_]{16,}""") to "[REDACTED_GH_TOKEN]",
        Regex("""github_pat_[A-Za-z0-9_]{20,}""") to "[REDACTED_GH_PAT]",
        Regex("""sk-[A-Za-z0-9_-]{16,}""") to "[REDACTED_API_KEY]",
        Regex("""AIza[0-9A-Za-z\-_]{20,}""") to "[REDACTED_GOOGLE_KEY]",
        Regex("""(?i)(Bearer\s+)[A-Za-z0-9\-._~+/]+=*""") to "$1[REDACTED_TOKEN]"
    )

    fun redact(text: String): String {
        if (text.isBlank()) return text
        var result = text
        for ((regex, replacement) in patterns) {
            result = regex.replace(result, replacement)
        }
        return result
    }
}
