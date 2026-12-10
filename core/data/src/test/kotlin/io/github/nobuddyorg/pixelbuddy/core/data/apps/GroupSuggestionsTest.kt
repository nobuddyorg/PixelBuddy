package io.github.nobuddyorg.pixelbuddy.core.data.apps

import android.content.pm.ApplicationInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Groups suggested from the categories apps name (#91). */
@RunWith(AndroidJUnit4::class)
class GroupSuggestionsTest {
    private fun categorized(
        label: String,
        category: AppCategory,
    ) = launcherApp(label).copy(category = category)

    private val chess = categorized("Chess", AppCategory.Games)
    private val sudoku = categorized("Sudoku", AppCategory.Games)
    private val tetris = categorized("Tetris", AppCategory.Games)
    private val signal = categorized("Signal", AppCategory.Social)
    private val mail = categorized("Mail", AppCategory.Social)
    private val maps = categorized("Maps", AppCategory.Maps)
    private val notes = categorized("Notes", AppCategory.None)
    private val calculator = categorized("Calculator", AppCategory.None)
    private val apps = listOf(chess, mail, maps, notes, calculator, signal, sudoku, tetris)

    private fun suggest(
        groups: GroupSettings = GroupSettings(),
        list: List<LauncherApp> = apps,
    ) = GroupSuggestions.of(list, groups) { it.name }

    @Test
    fun `a category with two apps or more in no group is suggested, most apps first, its apps in list order`() {
        val suggestions = suggest()

        assertEquals(
            listOf(
                GroupSuggestion(AppCategory.Games, "Games", listOf(chess.key, sudoku.key, tetris.key)),
                GroupSuggestion(AppCategory.Social, "Social", listOf(mail.key, signal.key)),
            ),
            suggestions,
        )
        // Apps without a category and one alone suggest nothing.
        assertEquals(GroupIcon.Games, suggestions.first().icon)
        assertEquals(GroupIcon.Chat, suggestions.last().icon)
    }

    @Test
    fun `apps in a group aren't suggested again, nor a group the user has, whatever the case`() {
        val chats = AppGroup("chats", "Chats", GroupIcon.Chat, listOf(signal.key))
        // Only one of the social apps is left: no suggestion for it.
        assertEquals(listOf(AppCategory.Games), suggest(GroupSettings(listOf(chats))).map { it.category })

        val games = AppGroup("mine", "  games ", GroupIcon.Folder)
        assertEquals(listOf(AppCategory.Social), suggest(GroupSettings(listOf(games))).map { it.category })
        // A group a damaged file left without an id doesn't count: it isn't shown.
        val broken = AppGroup("", "Games", apps = listOf(chess.key, sudoku.key))
        assertEquals(2, suggest(GroupSettings(listOf(broken))).size)
    }

    @Test
    fun `a tie keeps the categories' order, and picked suggestions become groups with their apps`() {
        val tied = suggest(list = listOf(maps, signal, mail, categorized("Navi", AppCategory.Maps)))
        assertEquals(listOf(AppCategory.Social, AppCategory.Maps), tied.map { it.category })

        val group = tied.first().toGroup()
        assertTrue(group.id.isNotBlank())
        assertNotEquals(group.id, tied.first().toGroup().id)
        assertEquals("Social", group.name)
        assertEquals(GroupIcon.Chat, group.icon)
        assertEquals(listOf(signal.key, mail.key), group.apps)

        val added = GroupSuggestions.add(tied, GroupSettings())
        assertEquals(listOf("Social", "Maps"), added.groups.map { it.name })
        assertEquals(emptyList(), GroupSuggestions.of(listOf(maps, signal, mail), added) { it.name })
    }

    @Test
    fun `a suggestion picked twice before the first was stored, or taken meanwhile, adds nothing`() {
        val games = suggest().first()

        val once = GroupSuggestions.add(listOf(games), GroupSettings())
        assertEquals(once, GroupSuggestions.add(listOf(games), once))
        assertEquals(1, GroupSuggestions.add(listOf(games, games), GroupSettings()).groups.size)
        // A group called like it, or one app of it in a group by now.
        val named = GroupSettings(listOf(AppGroup("g", "GAMES")))
        assertEquals(named, GroupSuggestions.add(listOf(games), named))
        val holding = GroupSettings(listOf(AppGroup("c", "Chess", apps = listOf(chess.key))))
        assertEquals(holding, GroupSuggestions.add(listOf(games), holding))
    }

    @Test
    fun `an app's category comes from what it declares, an old game's from its flag`() {
        fun category(
            value: Int,
            flags: Int = 0,
        ) = AppCategory.of(
            ApplicationInfo().apply {
                category = value
                this.flags = flags
            },
        )

        assertEquals(AppCategory.Games, category(ApplicationInfo.CATEGORY_GAME))
        assertEquals(AppCategory.Audio, category(ApplicationInfo.CATEGORY_AUDIO))
        assertEquals(AppCategory.Video, category(ApplicationInfo.CATEGORY_VIDEO))
        assertEquals(AppCategory.Images, category(ApplicationInfo.CATEGORY_IMAGE))
        assertEquals(AppCategory.Social, category(ApplicationInfo.CATEGORY_SOCIAL))
        assertEquals(AppCategory.News, category(ApplicationInfo.CATEGORY_NEWS))
        assertEquals(AppCategory.Maps, category(ApplicationInfo.CATEGORY_MAPS))
        assertEquals(AppCategory.Productivity, category(ApplicationInfo.CATEGORY_PRODUCTIVITY))
        assertEquals(AppCategory.None, category(ApplicationInfo.CATEGORY_UNDEFINED))
        // Accessibility (API 31) has no group to suggest.
        assertEquals(AppCategory.None, category(ACCESSIBILITY))
        @Suppress("DEPRECATION") // What older games declare instead of a category.
        val game = ApplicationInfo.FLAG_IS_GAME
        assertEquals(AppCategory.Games, category(ApplicationInfo.CATEGORY_UNDEFINED, flags = game))
        assertEquals(AppCategory.Games, category(ApplicationInfo.CATEGORY_GAME, flags = game))
    }

    private companion object {
        /** ApplicationInfo.CATEGORY_ACCESSIBILITY, which is newer than the oldest Android PixelBuddy runs on. */
        const val ACCESSIBILITY = 8
    }
}
