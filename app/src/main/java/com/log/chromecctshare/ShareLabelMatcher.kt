package com.log.chromecctshare

internal object ShareLabelMatcher {

    private val CJK_SHARE_TOKENS = listOf(
        "分享",
        "傳送連結",
        "共有",
        "공유",
        "แชร์"
    )

    private val WORD_SHARE_REGEX = Regex(
        pattern = """(?i)\b(share|teilen|partager|compartir|condividi|condividere|compartilhar|поделиться|delen|udostępnij|paylaş|bagikan|chia\s+sẻ)\b"""
    )

    private val EXCLUDED_REGEX = Regex(
        pattern = """(?i)\b(screen\s*share|screenshare)\b"""
    )

    fun isShareLabel(
        description: String?,
        hijackAllCustomToolbarButtons: Boolean = false,
        extraKeywordsCsv: String? = null
    ): Boolean {
        val text = description?.trim().orEmpty()
        if (text.isEmpty()) return hijackAllCustomToolbarButtons
        if (hijackAllCustomToolbarButtons) return true
        if (EXCLUDED_REGEX.containsMatchIn(text)) return false

        if (CJK_SHARE_TOKENS.any { token -> text.contains(token) }) {
            return true
        }
        if (WORD_SHARE_REGEX.containsMatchIn(text)) {
            return true
        }

        if (!extraKeywordsCsv.isNullOrBlank()) {
            val extras = extraKeywordsCsv
                .split(',', '，', ';', '\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (extras.any { kw -> text.contains(kw, ignoreCase = true) }) {
                return true
            }
        }
        return false
    }
}
