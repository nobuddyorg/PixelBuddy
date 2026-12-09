package io.github.nobuddyorg.pixelbuddy.core.search

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/** How a label matched a query, best first. */
public enum class MatchKind {
    /** The whole label, ignoring case, accents, spaces and punctuation. */
    Exact,

    /** The start of the label ("ma" → Maps). */
    Prefix,

    /** The start of a later word ("mail" → Proton Mail, "app" → WhatsApp). */
    WordStart,

    /** Every query word starts a label word, in order ("pro ma" → Proton Mail); for queries with spaces. */
    Words,

    /** The first letters of the label's words ("pm" → Proton Mail). */
    Initials,

    /** Anywhere inside the label (at least two characters, or one Chinese or Japanese character). */
    Contains,

    /**
     * One typo away from the start of a label word ("spotfy" → Spotify): one letter missing, extra, wrong or swapped
     * with its neighbour (#273). Only with `typos` on, for queries of four letters or more, and only when nothing
     * matched otherwise.
     */
    Typo,
}

/** A match of [kind]; [ranges] are the matched characters of the original label, for highlighting. */
public data class Match(
    val kind: MatchKind,
    val ranges: List<IntRange>,
)

/** One search result. */
public data class SearchResult<T>(
    val item: T,
    val match: Match,
    /**
     * The other name of [item] that matched instead of its label (e.g. an app's own name while the user calls it
     * something else, #99); the [match]'s ranges are in this name then. Null: the label matched.
     */
    val alias: String? = null,
)

/**
 * App search: case- and accent-insensitive (`é` = `e`, `ß` = `ss`) matching of labels by prefix, word starts and
 * initials, ranked by how well they match.
 */
public object AppSearch {
    /**
     * [items] whose [label] or one of their [aliases] matches [query], best first, each once with its best match
     * (the label's on a tie). Equal matches keep the order of [items] (already sorted), except that an earlier
     * match position wins, and then a match on the label over one on an alias. A blank query matches nothing.
     *
     * With [typos], a query of [TYPO_MIN_LETTERS] letters or more that matches nothing is tried again allowing one
     * typo, see [MatchKind.Typo]. Off by default: settings, contacts and shortcuts match exactly.
     */
    public fun <T> search(
        items: List<T>,
        query: String,
        aliases: (T) -> List<String> = { emptyList() },
        typos: Boolean = false,
        label: (T) -> String,
    ): List<SearchResult<T>> {
        val prepared = Query.of(query) ?: return emptyList()
        // Each label and alias is folded once, also when the typo pass needs them again.
        val folded = items.map { item -> item to (label(item) to aliases(item)).fold() }
        val exact = best(folded, prepared, ::match)
        val joined = prepared.joined
        if (exact.isNotEmpty() || !typos || joined.codePointCount(0, joined.length) < TYPO_MIN_LETTERS) return exact
        return best(folded, prepared) { label, query -> typo(label, query.joined) }
    }

    /** The shortest query the typo pass is tried for: shorter ones are one typo away from too many names. */
    public const val TYPO_MIN_LETTERS: Int = 4

    private fun Pair<String, List<String>>.fold(): List<Pair<FoldedLabel, String?>> =
        listOf(FoldedLabel.of(first) to null) + second.map { FoldedLabel.of(it) to it }

    private fun <T> best(
        items: List<Pair<T, List<Pair<FoldedLabel, String?>>>>,
        query: Query,
        match: (FoldedLabel, Query) -> Match?,
    ): List<SearchResult<T>> =
        items
            .mapNotNull { (item, names) ->
                names
                    .mapNotNull { (name, alias) -> match(name, query)?.let { SearchResult(item, it, alias) } }
                    .minWithOrNull(ranking)
            }.sortedWith(ranking)

    /**
     * Better kinds first, then earlier match positions, then the label over an alias: the top result, which Enter
     * opens, is one whose name shows the match, not an app renamed away from it (#99).
     */
    private val ranking: Comparator<SearchResult<*>> =
        compareBy({ it.match.kind }, { it.match.ranges[0].first }, { it.alias != null })

    /** How [label] matches [query], or null. */
    public fun match(
        label: String,
        query: String,
    ): Match? = Query.of(query)?.let { match(FoldedLabel.of(label), it) }

    /** The comma-separated words of [text] (a page's search keywords), trimmed, without empty ones (#181). */
    public fun keywords(text: String): List<String> = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }

    /** [text] lower-cased, without accents and with ligatures spelled out, as compared by the search. */
    public fun fold(text: String): String = buildString { text.codePoints().forEach { append(foldCodePoint(it)) } }

    private fun match(
        label: FoldedLabel,
        query: Query,
    ): Match? {
        val text = label.text
        val joined = query.joined
        if (text.isEmpty()) return null
        if (text == joined) return label.match(MatchKind.Exact, 0, joined.length)
        // Spaces in the query mean words: "m a" is Media Archive, not Maps.
        if (query.words.size > 1) return words(label, query)
        return when {
            text.startsWith(joined) -> label.match(MatchKind.Prefix, 0, joined.length)
            else -> wordStart(label, joined) ?: initials(label, joined) ?: contains(label, joined)
        }
    }

    private fun wordStart(
        label: FoldedLabel,
        joined: String,
    ): Match? {
        val start = label.wordStarts.drop(1).firstOrNull { label.text.startsWith(joined, it) } ?: return null
        return label.match(MatchKind.WordStart, start, joined.length)
    }

    private fun words(
        label: FoldedLabel,
        query: Query,
    ): Match? {
        val indices = mutableListOf<Int>()
        var next = 0
        for (word in query.words) {
            val start = label.wordStarts.firstOrNull { it >= next && label.text.startsWith(word, it) } ?: return null
            indices += label.original(start, word.length)
            next = label.wordStarts.firstOrNull { it > start } ?: label.text.length
        }
        return Match(MatchKind.Words, merge(indices))
    }

    private fun initials(
        label: FoldedLabel,
        joined: String,
    ): Match? {
        val letters = joined.codePointCount(0, joined.length)
        if (letters < 2 || letters > label.wordStarts.size) return null
        val initials = buildString { label.wordStarts.forEach { appendCodePoint(label.text.codePointAt(it)) } }
        if (!initials.startsWith(joined)) return null
        val indices =
            label.wordStarts.take(letters).flatMap { start ->
                label.original(start, Character.charCount(label.text.codePointAt(start)))
            }
        return Match(MatchKind.Initials, merge(indices))
    }

    private fun contains(
        label: FoldedLabel,
        joined: String,
    ): Match? {
        // One character is too little inside a word, except a Chinese or Japanese character, which is a word of its
        // own: 信 finds 微信 (#152).
        val one = joined.codePointCount(0, joined.length) < 2
        if (one && Character.UnicodeScript.of(joined.codePointAt(0)) !in WITHOUT_SPACES) return null
        val start = label.text.indexOf(joined)
        return if (start < 0) null else label.match(MatchKind.Contains, start, joined.length)
    }

    /** The first label word whose start, as long as [joined] or one shorter or longer, is one typo away from it. */
    private fun typo(
        label: FoldedLabel,
        joined: String,
    ): Match? {
        for (start in label.wordStarts) {
            for (length in listOf(joined.length, joined.length - 1, joined.length + 1)) {
                val end = start + length
                if (end > label.text.length || length < 1) continue
                // Not in the middle of a letter outside the BMP.
                if (end < label.text.length && Character.isLowSurrogate(label.text[end])) continue
                if (oneTypoApart(label.text.substring(start, end), joined)) {
                    return label.match(MatchKind.Typo, start, length)
                }
            }
        }
        return null
    }
}

/**
 * Whether [a] and [b] are at most one edit apart, counting a swap of two neighbouring letters as one edit (optimal
 * string alignment distance ≤ 1). Compared by UTF-16 units, so a letter outside the BMP counts twice: such labels
 * hardly see typos.
 */
internal fun oneTypoApart(
    a: String,
    b: String,
): Boolean {
    if (abs(a.length - b.length) > 1) return false
    var i = 0
    while (i < a.length && i < b.length && a[i] == b[i]) i++
    if (i == a.length && i == b.length) return true
    return when {
        a.length == b.length -> {
            // A wrong letter, or two swapped.
            val swapped = i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i]
            a.regionMatches(i + 1, b, i + 1, a.length - i - 1) ||
                (swapped && a.regionMatches(i + 2, b, i + 2, a.length - i - 2))
        }

        a.length > b.length -> {
            a.regionMatches(i + 1, b, i, b.length - i)
        }

        else -> {
            b.regionMatches(i + 1, a, i, a.length - i)
        }
    }
}

/** A prepared query: its words, folded, and all of them joined without separators. */
private class Query(
    val words: List<String>,
) {
    val joined: String = words.joinToString("")

    companion object {
        fun of(query: String): Query? {
            val words =
                AppSearch
                    .fold(query)
                    .split(separators)
                    .filter { it.isNotEmpty() }
            return if (words.isEmpty()) null else Query(words)
        }

        private val separators = Regex("[^\\p{L}\\p{N}]+")
    }
}

/**
 * A label folded for comparison: only letters and digits ([text]), where each character came from in the
 * original ([origin]) and where words start ([wordStarts], indices into [text]).
 */
private class FoldedLabel(
    val text: String,
    val origin: IntArray,
    val wordStarts: List<Int>,
) {
    /** The original characters of `text[start, start + length)`. */
    fun original(
        start: Int,
        length: Int,
    ): List<Int> = (start until start + length).map { origin[it] }

    fun match(
        kind: MatchKind,
        start: Int,
        length: Int,
    ) = Match(kind, merge(original(start, length)))

    companion object {
        fun of(label: String): FoldedLabel {
            val text = StringBuilder()
            val origin = ArrayList<Int>()
            val wordStarts = ArrayList<Int>()
            var previous: Int? = null
            var index = 0
            // By code points, so letters outside the BMP (CJK Extension B, …) are kept too (#273).
            while (index < label.length) {
                val char = label.codePointAt(index)
                val units = Character.charCount(char)
                if (Character.isLetterOrDigit(char)) {
                    val folded = foldCodePoint(char)
                    var first = true
                    folded.codePoints().filter { Character.isLetterOrDigit(it) }.forEach { kept ->
                        if (first && startsWord(previous, char)) wordStarts += text.length
                        first = false
                        val start = text.length
                        text.appendCodePoint(kept)
                        // Every unit of the original letter is covered, so a highlight never splits a pair.
                        for (unit in start until text.length) origin += index + minOf(unit - start, units - 1)
                    }
                }
                previous = char
                index += units
            }
            return FoldedLabel(text.toString(), origin.toIntArray(), wordStarts)
        }

        /** After a separator, at a lower-to-upper case change ("WhatsApp") and between letters and digits. */
        private fun startsWord(
            previous: Int?,
            char: Int,
        ): Boolean =
            previous == null ||
                !Character.isLetterOrDigit(previous) ||
                (Character.isUpperCase(char) && Character.isLowerCase(previous)) ||
                (Character.isDigit(char) != Character.isDigit(previous))
    }
}

private val combiningMarks = Regex("\\p{Mn}+")

/** Scripts written without spaces, where one character can be a word: Chinese and Japanese. */
private val WITHOUT_SPACES =
    setOf(Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA)

/** [char] folded: ASCII only lower-cased, as decomposing changes nothing there (#273). */
private fun foldCodePoint(char: Int): String =
    when {
        char < 0x80 -> Char(char).lowercaseChar().toString()
        Character.isBmpCodePoint(char) -> foldChar(Char(char))
        else -> foldText(String(Character.toChars(char)))
    }

private fun foldText(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(combiningMarks, "").lowercase(Locale.ROOT)

private fun foldChar(char: Char): String =
    when (char) {
        'ß', 'ẞ' -> {
            "ss"
        }

        'æ', 'Æ' -> {
            "ae"
        }

        'œ', 'Œ' -> {
            "oe"
        }

        'ø', 'Ø' -> {
            "o"
        }

        'ł', 'Ł' -> {
            "l"
        }

        'đ', 'Đ' -> {
            "d"
        }

        'ı' -> {
            "i"
        }

        else -> {
            foldText(char.toString())
        }
    }

/** Sorted indices as ranges of consecutive indices. */
private fun merge(indices: List<Int>): List<IntRange> {
    val result = mutableListOf<IntRange>()
    for (index in indices.distinct().sorted()) {
        val last = result.lastOrNull()
        if (last != null &&
            last.last + 1 == index
        ) {
            result[result.lastIndex] = last.first..index
        } else {
            result += index..index
        }
    }
    return result
}
