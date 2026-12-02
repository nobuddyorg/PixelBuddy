package io.github.nobuddyorg.pixelbuddy.core.data.apps

import io.github.nobuddyorg.pixelbuddy.core.search.AppSearch
import java.text.Collator
import java.util.Locale

/**
 * Locale-aware sorting and alphabet sections. Diacritics are folded for sections (Ä → A), and everything that
 * doesn't start with a Latin letter (digits, symbols, emoji, other scripts) goes to [OTHER_SECTION].
 */
class AppSorter(
    private val locale: Locale,
) {
    private val collator: Collator = Collator.getInstance(locale).apply { strength = Collator.TERTIARY }

    /** Names in the order of the apps in [sort]: those in the [OTHER_SECTION] last; for group names too (#91). */
    val labelOrder: Comparator<String> =
        compareBy<String> { sectionOf(it) == OTHER_SECTION }.thenComparator { a, b -> collator.compare(a, b) }

    fun sort(apps: Collection<LauncherApp>): List<AppListEntry> =
        apps
            .map { AppListEntry(it, sectionOf(it.label)) }
            .sortedWith(
                compareBy<AppListEntry> { it.section == OTHER_SECTION }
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
        val first = label.trimStart().firstOrNull() ?: return OTHER_SECTION
        val folded = AppSearch.fold(first.toString()).firstOrNull()?.uppercaseChar() ?: return OTHER_SECTION
        return if (folded in 'A'..'Z') folded.toString() else OTHER_SECTION
    }

    companion object {
        const val OTHER_SECTION = "#"
    }
}
