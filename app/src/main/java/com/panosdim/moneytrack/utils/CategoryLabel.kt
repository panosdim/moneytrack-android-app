package com.panosdim.moneytrack.utils

/** The API and Room store the icon and name in one category string. */
data class CategoryLabel(val icon: String, val name: String) {
    fun toStoredString(): String = if (icon.isBlank()) name.trim() else "${icon.trim()} ${name.trim()}"
}

/** Splits a leading emoji from both legacy adjacent labels and space-separated labels. */
fun parseCategoryLabel(stored: String): CategoryLabel {
    val value = stored.trim()
    if (value.isEmpty()) return CategoryLabel("", "")

    val first = value.codePointAt(0)
    if (!isEmojiStart(first, value)) return CategoryLabel("", value)

    var end = Character.charCount(first)
    var joinNext = false
    var regionalIndicators = if (first in 0x1F1E6..0x1F1FF) 1 else 0
    while (end < value.length) {
        val next = value.codePointAt(end)
        val isFlagPair = regionalIndicators == 1 && next in 0x1F1E6..0x1F1FF
        val isContinuation = joinNext || next == 0x200D || next == 0xFE0E ||
            next == 0xFE0F || next == 0x20E3 || next in 0x1F3FB..0x1F3FF ||
            isFlagPair || next == 0xE007F || next in 0xE0020..0xE007E
        if (!isContinuation) break
        end += Character.charCount(next)
        joinNext = next == 0x200D
        if (isFlagPair) regionalIndicators++
    }
    return CategoryLabel(value.substring(0, end), value.substring(end).trimStart())
}

private fun isEmojiStart(codePoint: Int, value: String): Boolean =
    codePoint in 0x1F000..0x1FAFF || codePoint in 0x2600..0x27BF ||
        codePoint in 0x2194..0x21AA || codePoint in 0x2300..0x23FF ||
        codePoint in 0x25AA..0x25FE || codePoint in 0x2934..0x2935 ||
        codePoint == 0x00A9 || codePoint == 0x00AE || codePoint == 0x3030 ||
        codePoint == 0x303D || codePoint == 0x2122 || codePoint == 0x2139 ||
        (codePoint in 0x30..0x39 && value.startsWith("${Character.toChars(codePoint).concatToString()}\uFE0F\u20E3")) ||
        (codePoint in 0x30..0x39 && value.startsWith("${Character.toChars(codePoint).concatToString()}\u20E3")) ||
        (codePoint == 0x23 || codePoint == 0x2A) && value.drop(1).let {
            it.startsWith("\u20E3") || it.startsWith("\uFE0F\u20E3")
        }

fun categoryDisplayName(stored: String): String = parseCategoryLabel(stored).name
fun categoryDisplayIcon(stored: String): String = parseCategoryLabel(stored).icon
