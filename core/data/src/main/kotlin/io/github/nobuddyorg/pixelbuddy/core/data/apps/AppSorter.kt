package io.github.nobuddyorg.pixelbuddy.core.data.apps

import io.github.nobuddyorg.pixelbuddy.core.search.AppSearch
import java.text.Collator
import java.util.Locale

/**
 * Locale-aware sorting and alphabet sections. Diacritics are folded for sections (Ä → A), and everything that
 * doesn't start with a Latin letter (digits, symbols, emoji, other scripts) goes to [OTHER_SECTION]. The sections run
 * from A to Z like the rail, the other one last; the locale orders the names inside a section, so Czech's "Ch", which
 * comes after H there, stays under C.
 */
class AppSorter(
    private val locale: Locale,
) {
    private val collator: Collator = Collator.getInstance(locale).apply { strength = Collator.TERTIARY }

    /** Names in the order of the apps in [sort], section by section; for group names too (#91). */
    val labelOrder: Comparator<String> =
        compareBy(SECTION_ORDER, ::sectionOf).thenComparator { a, b -> collator.compare(a, b) }

    fun sort(apps: Collection<LauncherApp>): List<AppListEntry> =
        apps
            .map { AppListEntry(it, sectionOf(it.label)) }
            .sortedWith(
                compareBy(SECTION_ORDER) { it: AppListEntry -> it.section }
                    .thenComparator { a, b -> collator.compare(a.app.label, b.app.label) }
                    .thenBy { it.app.key.packageName }
                    .thenBy { it.app.key.activityName }
                    .thenBy { it.app.key.userSerial },
            )

    /**
     * The first letter folded like the search folds it (#152): Ø → O, Æ → A, Ł → L, and uppercased the same in every
     * locale, so Turkish "imo" is under I, not İ in the other section. The locale only orders the names.
     */
    fun sectionOf(label: String): String {
        val name = label.trimStart()
        if (name.isEmpty()) return OTHER_SECTION
        // The whole letter, also one outside the BMP.
        val first = name.substring(0, name.offsetByCodePoints(0, 1))
        val folded = AppSearch.fold(first).firstOrNull()?.uppercaseChar() ?: return OTHER_SECTION
        return if (folded in 'A'..'Z') folded.toString() else OTHER_SECTION
    }

    companion object {
        const val OTHER_SECTION = "#"

        /** A to Z, then the [OTHER_SECTION], which would come first by its character. */
        private val SECTION_ORDER: Comparator<String> = compareBy({ it == OTHER_SECTION }, { it })
    }
}
