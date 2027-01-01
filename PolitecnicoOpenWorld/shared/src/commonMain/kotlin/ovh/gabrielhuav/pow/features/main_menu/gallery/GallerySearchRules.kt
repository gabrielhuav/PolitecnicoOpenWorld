package ovh.gabrielhuav.pow.features.main_menu.gallery

private const val COMBINING_DIACRITICAL_START = '\u0300'
private const val COMBINING_DIACRITICAL_END = '\u036F'
private val WHITESPACE_REGEX = Regex("\\s+")

private val DIACRITICS_MAP: Map<Char, Char> = mapOf(
    'á' to 'a', 'à' to 'a', 'ä' to 'a', 'â' to 'a', 'ã' to 'a',
    'é' to 'e', 'è' to 'e', 'ë' to 'e', 'ê' to 'e',
    'í' to 'i', 'ì' to 'i', 'ï' to 'i', 'î' to 'i',
    'ó' to 'o', 'ò' to 'o', 'ö' to 'o', 'ô' to 'o', 'õ' to 'o',
    'ú' to 'u', 'ù' to 'u', 'ü' to 'u', 'û' to 'u',
    'ñ' to 'n', 'ç' to 'c',
)

internal fun normalizeGallerySearch(text: String): String {
    val folded = buildString(text.length) {
        for (ch in text.trim().lowercase()) {
            if (ch in COMBINING_DIACRITICAL_START..COMBINING_DIACRITICAL_END) continue
            append(DIACRITICS_MAP[ch] ?: ch)
        }
    }
    return folded.split(WHITESPACE_REGEX).joinToString(" ")
}

internal fun matchesGallerySearch(title: String, query: String): Boolean {
    val normalizedQuery = normalizeGallerySearch(query)
    if (normalizedQuery.isEmpty()) return true
    return normalizeGallerySearch(title).contains(normalizedQuery)
}