package com.panosdim.moneytrack.ui.categories

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class NamedEmoji(val emoji: String, val name: String)

/** Unicode emoji-test.txt contains fully-qualified emoji and their English short names. */
private val emojiLine = Regex("^([^\\s]+)\\s+E[0-9.]+\\s+(.+)$")

internal fun parseEmojiCatalog(lines: Sequence<String>): List<NamedEmoji> = lines.mapNotNull { line ->
    if (!line.contains("; fully-qualified")) return@mapNotNull null
    val comment = line.substringAfter('#', "").trim()
    val match = emojiLine.matchEntire(comment) ?: return@mapNotNull null
    NamedEmoji(match.groupValues[1], match.groupValues[2])
}.toList()

internal suspend fun loadEmojiCatalog(context: Context): List<NamedEmoji> = withContext(Dispatchers.IO) {
    context.assets.open("emoji-test.txt").bufferedReader().useLines(::parseEmojiCatalog)
}

internal fun searchEmoji(catalog: List<NamedEmoji>, query: String): List<NamedEmoji> {
    val words = query.trim().lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    return catalog.asSequence()
        .filter { entry -> words.all { entry.name.lowercase(Locale.ROOT).contains(it) } }
        .take(120)
        .toList()
}
