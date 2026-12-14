package com.findyourself.app

import java.security.MessageDigest
import java.text.Normalizer

/**
 * Keyword/site matching without ever storing or displaying a readable list.
 *
 * Both the built-in seed terms and the user's personal additions exist only
 * as SHA-256 hashes of their normalized form. The UI can add an item,
 * count items, and answer "blocked / not blocked" for an item the user
 * types — it can never enumerate the list.
 */
object Blocklist {

    private val arabicFold = mapOf(
        'إ' to 'ا', 'أ' to 'ا', 'آ' to 'ا', 'ة' to 'ه',
        'ى' to 'ي', 'ؤ' to 'و', 'ئ' to 'ي', 'ـ' to ' '
    )
    private val leet = mapOf(
        '0' to 'o', '1' to 'i', '3' to 'e', '4' to 'a',
        '5' to 's', '7' to 't', '@' to 'a', '$' to 's'
    )

    /**
     * Canonical form used for hashing: lowercase, Arabic letter folding,
     * diacritic stripping, leetspeak folding, and removal of every
     * non-alphanumeric character (so dotted/spaced spellings collapse).
     */
    fun normalize(raw: String): String {
        var s = raw.lowercase()
        s = s.map { arabicFold[it] ?: it }.joinToString("")
        s = Normalizer.normalize(s, Normalizer.Form.NFD)
        s = s.filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        s = s.map { leet[it] ?: it }.joinToString("")
        return s.filter { it.isLetterOrDigit() }
    }

    fun hashOf(raw: String): String {
        val normalized = normalize(raw)
        if (normalized.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** True if [raw] (a word or site the user typed) is blocked. */
    fun isBlocked(raw: String, personalHashes: Set<String>): Boolean {
        val h = hashOf(raw)
        if (h.isEmpty()) return false
        if (h in SeedHashes.hashes || h in personalHashes) return true
        // Site input like "www.example.com/path": also scan token
        // concatenations so a blocked site name matches inside a full URL
        // the user pastes, even when separators split it into labels.
        return textContainsBlocked(raw, personalHashes)
    }

    /**
     * Scans visible screen text. Tokenizes, then hashes each token and
     * concatenations of up to 16 adjacent tokens (catches spaced-out
     * spellings like "p o r n"). Returns true on the first match.
     */
    fun textContainsBlocked(text: String, personalHashes: Set<String>): Boolean {
        if (text.isBlank()) return false
        val tokens = tokenize(text)
        if (tokens.isEmpty()) return false
        val normalized = tokens.map { normalize(it) }.filter { it.isNotEmpty() }
        for (i in normalized.indices) {
            val sb = StringBuilder()
            for (j in i until minOf(i + 16, normalized.size)) {
                sb.append(normalized[j])
                if (sb.length > 32) break
                val h = sha256Hex(sb.toString())
                if (h in SeedHashes.hashes || h in personalHashes) return true
            }
        }
        return false
    }

    fun tokenize(text: String): List<String> =
        text.split(Regex("[^\\p{L}\\p{N}@$]+")).filter { it.isNotEmpty() }

    private fun sha256Hex(s: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
