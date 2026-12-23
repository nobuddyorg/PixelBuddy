package io.github.nobuddyorg.pixelbuddy.core.search

import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppSearchTest {
    private val apps =
        listOf(
            "1Password",
            "Ärzte",
            "Calendar",
            "Firefox",
            "Mail",
            "Maps",
            "Media Archive",
            "Proton Mail",
            "Spotify",
            "WhatsApp",
            "Straße & Co",
        )

    private fun search(query: String) = AppSearch.search(apps, query) { it }.map { it.item }

    @ParameterizedTest(name = "{0} ~ {1} = {2}")
    @CsvSource(
        "Maps, maps, Exact",
        "Proton Mail, protonmail, Exact",
        "Proton Mail, PROTON-MAIL, Exact",
        "Maps, ma, Prefix",
        "Proton Mail, proton m, Words",
        "Proton Mail, protonm, Prefix",
        "Ärzte, arz, Prefix",
        "Ärzte, ÄRZ, Prefix",
        "Straße & Co, strass, Prefix",
        "Proton Mail, mail, WordStart",
        "WhatsApp, app, WordStart",
        "1Password, pass, WordStart",
        "Proton Mail, pro ma, Words",
        "Media Archive, m a, Words",
        "Proton Mail, pm, Initials",
        "Media Archive, ma, Initials",
        "1Password, 1p, Prefix",
        "WhatsApp, wa, Initials",
        "Firefox, ref, Contains",
        "Spotify, tif, Contains",
        "Firefox, re, Contains",
        // Hiragana, as a Japanese keyboard gives it first, and katakana; full-width and half-width letters.
        "カメラ, かめら, Exact",
        "ひらがな, ヒラ, Prefix",
        "ポケモンGO, も, Contains",
        "ＬＩＮＥ, line, Exact",
        "LINE, ｌｉ, Prefix",
        "ｄポイント, d, Prefix",
        "ｶﾒﾗ, カメラ, Exact",
        // A Korean keyboard's first key.
        "카카오톡, ㅋ, Prefix",
        "Notes™ Pro, notes™ pro, Exact",
        "गूगल न्यूज़, गूगल न्यूज़, Exact",
        "गूगल न्यूज़, न्यू, WordStart",
        "กล้องถ่ายรูป, กล้อง, Prefix",
        "Cafe\u0301teria, café, Prefix",
        // Without a space after the symbol, whose variation selector is a mark.
        "\u2708\uFE0FFlights, fl, Prefix",
    )
    fun `labels match by kind`(
        label: String,
        query: String,
        kind: MatchKind,
    ) {
        assertEquals(kind, AppSearch.match(label, query)?.kind)
    }

    @ParameterizedTest(name = "{0} !~ {1}")
    @CsvSource(
        "Maps, x",
        "Maps, mapss",
        "Firefox, e",
        "Proton Mail, mail proton",
        "Proton Mail, pmx",
        "Proton Mail, p m m",
        "Maps, m a",
        "Proton Mail, mail p",
        "WhatsApp, wap",
        "Calendar, ' '",
        "Calendar, '.-'",
        "'...', a",
        // Marks are no word breaks: inside a Thai word, a Hindi query, after an accent of its own.
        "กล้องถ่ายรูป, อ",
        "गूगल न्यूज़, गाना",
        "Cafe\u0301teria, t",
        "Foo™, footm",
    )
    fun `non-matches`(
        label: String,
        query: String,
    ) {
        assertNull(AppSearch.match(label, query))
    }

    @Test
    fun `results are ranked by match kind, then position, then list order`() {
        assertEquals(listOf("Mail", "Maps", "Proton Mail", "Media Archive"), search("ma"))
        assertEquals(listOf("Mail", "Proton Mail"), search("mai"))
        assertEquals(listOf("Proton Mail", "Spotify"), search("pm").take(1) + search("ti").take(1))
        assertEquals(listOf("Media Archive"), search("m a"))
        assertEquals(listOf("Proton Mail"), search("proton mail"))
    }

    @Test
    fun `among equal matches the earlier position wins over list order`() {
        val results = AppSearch.search(listOf("Grab", "Cabin"), "ab") { it }

        assertEquals(listOf("Cabin", "Grab"), results.map { it.item })
        assertEquals(listOf(MatchKind.Contains, MatchKind.Contains), results.map { it.match.kind })
    }

    @Test
    fun `one Chinese or Japanese character is enough inside a label, one Latin letter isn't (#152)`() {
        val chinese = AppSearch.match("微信", "信")
        assertEquals(MatchKind.Contains, chinese?.kind)
        assertEquals(listOf(1..1), chinese?.ranges)
        assertEquals(MatchKind.Contains, AppSearch.match("ポケモンGO", "モ")?.kind)
        assertNull(AppSearch.match("Firefox", "e"))
    }

    @Test
    fun `a letter outside the BMP that folds to a plain one is highlighted whole`() {
        // Mathematical bold "Maps", two UTF-16 units each letter.
        val bold = "\uD835\uDC0C\uD835\uDC1A\uD835\uDC29\uD835\uDC2C"

        assertEquals(Match(MatchKind.Prefix, listOf(0..3)), AppSearch.match(bold, "ma"))
        assertEquals(Match(MatchKind.WordStart, listOf(3..10)), AppSearch.match("My $bold", "maps"))
    }

    @Test
    fun `an index finds the same as a search, folding the labels once and only for a query`() {
        var read = 0
        val index =
            AppSearch.index(apps, aliases = { listOf(it.reversed()) }) {
                read++
                it
            }

        assertEquals(emptyList(), index.search(" "))
        assertEquals(0, read)
        listOf("ma", "pm", "m a", "sp", "spotfy", "ß", "liam", "zzzz").forEach { query ->
            listOf(false, true).forEach { typos ->
                assertEquals(
                    AppSearch.search(apps, query, aliases = { listOf(it.reversed()) }, typos = typos) { it },
                    index.search(query, typos),
                    "query '$query'",
                )
            }
        }
        assertEquals(apps.size, read)
    }

    @Test
    fun `keywords are split at commas and trimmed (#181)`() {
        assertEquals(listOf("wlan", "internet"), AppSearch.keywords(" wlan, internet ,, "))
        assertEquals(emptyList(), AppSearch.keywords(""))
    }

    @Test
    fun `a blank query matches nothing`() {
        assertEquals(emptyList(), search(""))
        assertEquals(emptyList(), search("  "))
    }

    @Test
    fun `matched characters are given in the original label`() {
        assertEquals(listOf(0..1), AppSearch.match("Maps", "ma")!!.ranges)
        assertEquals(listOf(7..10), AppSearch.match("Proton Mail", "mail")!!.ranges)
        assertEquals(listOf(0..0, 7..7), AppSearch.match("Proton Mail", "pm")!!.ranges)
        assertEquals(listOf(0..2, 7..8), AppSearch.match("Proton Mail", "pro ma")!!.ranges)
        // "ss" comes from the single "ß".
        assertEquals(listOf(0..4), AppSearch.match("Straße", "strass")!!.ranges)
        assertEquals(
            listOf(0..7),
            AppSearch
                .match("Straße & Co", "strasse")!!
                .ranges
                .take(1)
                .map { 0..it.last + 2 },
        )
        assertEquals(listOf(2..4), AppSearch.match("Firefox", "ref")!!.ranges)
        // Separators between matched characters are not highlighted.
        assertEquals(listOf(0..5, 7..7), AppSearch.match("Proton Mail", "protonm")!!.ranges)
    }

    @Test
    fun `folding removes accents and case and spells out ligatures`() {
        assertEquals("arzte", AppSearch.fold("Ärzte"))
        assertEquals("strasse", AppSearch.fold("Straße"))
        assertEquals("aeoeolldi", AppSearch.fold("ÆŒØŁłĐı"))
        assertEquals("ss", AppSearch.fold("ẞ"))
        assertEquals("cafe", AppSearch.fold("Café"))
        assertEquals("cafe", AppSearch.fold("Cafe\u0301"))
        assertEquals("line2", AppSearch.fold("ＬＩＮＥ２"))
        assertEquals("かめら", AppSearch.fold("カメラ"))
        // Not part of a word, so not spelled out.
        assertEquals("a™", AppSearch.fold("A™"))
    }

    // Renamed apps (#99): found by the name the user gave them and by their own.

    private val renamed = listOf("Browser" to "Firefox", "Chat" to "Signal", "Mail" to "Proton Mail")

    private fun searchRenamed(query: String) =
        AppSearch.search(renamed, query, aliases = { listOf(it.second) }) { it.first }

    @Test
    fun `items are found by an alias too, which the result names`() {
        val byLabel = searchRenamed("brow").single()
        val byAlias = searchRenamed("fire").single()

        assertEquals("Browser" to "Firefox", byLabel.item)
        assertNull(byLabel.alias)
        assertEquals("Firefox", byAlias.alias)
        // The ranges are in the alias.
        assertEquals(Match(MatchKind.Prefix, listOf(0..3)), byAlias.match)
    }

    @Test
    fun `an item matched by label and alias comes once, with its best match`() {
        val results = searchRenamed("mail")

        assertEquals(listOf("Mail"), results.map { it.item.first })
        // Exact on the label beats the word start in "Proton Mail".
        assertEquals(MatchKind.Exact, results.single().match.kind)
        assertNull(results.single().alias)

        // A prefix of the alias beats the label's "sig" inside "Design".
        val byBetterAlias =
            AppSearch.search(listOf("Design" to "Signal"), "sig", aliases = { listOf(it.second) }) {
                it.first
            }
        assertEquals("Signal", byBetterAlias.single().alias)
        assertEquals(MatchKind.Prefix, byBetterAlias.single().match.kind)
    }

    @Test
    fun `on a tie the label wins over an alias`() {
        val result = AppSearch.search(listOf("Maps"), "ma", aliases = { listOf("Maps", "Mail") }) { it }.single()

        assertNull(result.alias)
        assertEquals(MatchKind.Prefix, result.match.kind)
    }

    @Test
    fun `between items, the label wins over an alias on a tie too`() {
        // Enter opens the first one: the app whose name shows the match, not one renamed away from it.
        val items = listOf("Browser" to "Firefox", "Files" to null)

        val results = AppSearch.search(items, "f", aliases = { listOfNotNull(it.second) }) { it.first }

        assertEquals(listOf("Files", "Browser"), results.map { it.item.first })
        assertEquals(listOf(null, "Firefox"), results.map { it.alias })
    }

    @Test
    fun `alias matches are ranked with the others`() {
        val items = listOf("Zug" to "Bahn", "Bahnhof" to "Station", "Fahrplan" to "Bahn Info")

        val results = AppSearch.search(items, "bahn", aliases = { listOf(it.second) }) { it.first }

        // Exact (alias "Bahn"), then the prefixes in list order.
        assertEquals(listOf("Zug", "Bahnhof", "Fahrplan"), results.map { it.item.first })
        assertEquals(listOf("Bahn", null, "Bahn Info"), results.map { it.alias })
        assertEquals(emptyList(), AppSearch.search(items, " ", aliases = { listOf(it.second) }) { it.first })
    }

    @Test
    fun `letters outside the BMP are kept, and a highlight covers both of their units (#273)`() {
        // Two CJK Extension B ideographs, two UTF-16 units each.
        val label = "\uD840\uDC00\uD840\uDC01"
        val match = AppSearch.match(label, label)
        assertEquals(MatchKind.Exact, match?.kind)
        assertEquals(listOf(0..3), match?.ranges)
        val second = AppSearch.match("App $label", "\uD840\uDC01")
        assertEquals(MatchKind.Contains, second?.kind)
        assertEquals(listOf(6..7), second?.ranges)
        // Mathematical script letters are letters too: "𝒜pp" folds to them, not to nothing.
        assertEquals(MatchKind.Prefix, AppSearch.match("\uD835\uDC9C\uD835\uDC9Cpp", "\uD835\uDC9C")?.kind)
        assertEquals(listOf(0..1), AppSearch.match("\uD835\uDC9C Bank", "\uD835\uDC9Cb")?.ranges?.take(1))
    }

    @Test
    fun `with typos on, a query one typo away finds the app, after nothing matched otherwise (#273)`() {
        fun typos(query: String) = AppSearch.search(apps, query, typos = true) { it }

        val spotify = typos("spotfy").single()
        assertEquals("Spotify", spotify.item)
        assertEquals(MatchKind.Typo, spotify.match.kind)
        assertEquals(listOf(0..6), spotify.match.ranges)
        assertEquals(listOf("WhatsApp"), typos("whatsaap").map { it.item })
        // Swapped letters, an extra letter, and a later word.
        assertEquals(listOf("Calendar"), typos("claendar").map { it.item })
        assertEquals(listOf("Firefox"), typos("firrefox").map { it.item })
        assertEquals(listOf("Proton Mail"), typos("protn").map { it.item })
        // A normal match leaves the typos out, three letters get none, and off by default.
        assertEquals(listOf(MatchKind.Prefix), typos("spot").map { it.match.kind })
        assertEquals(listOf("Maps"), typos("mapz").map { it.item })
        assertEquals(emptyList(), typos("mqp").map { it.item })
        assertEquals(emptyList(), search("spotfy"))
    }

    @Test
    fun `one typo apart counts one wrong, missing, extra or swapped letter`() {
        assertEquals(true, oneTypoApart("spotify", "spotfy"))
        assertEquals(true, oneTypoApart("spotfy", "spotify"))
        assertEquals(true, oneTypoApart("maps", "mpas"))
        assertEquals(true, oneTypoApart("maps", "mops"))
        assertEquals(true, oneTypoApart("maps", "maps"))
        assertEquals(false, oneTypoApart("maps", "mpsa"))
        assertEquals(false, oneTypoApart("maps", "ma"))
        assertEquals(false, oneTypoApart("maps", "mxpz"))
    }

    @Test
    fun `labels without letters or digits match nothing`() {
        assertNull(AppSearch.match("✈️", "a"))
        assertEquals(MatchKind.Exact, AppSearch.match("✈️ Flights", "flights")?.kind)
    }
}
