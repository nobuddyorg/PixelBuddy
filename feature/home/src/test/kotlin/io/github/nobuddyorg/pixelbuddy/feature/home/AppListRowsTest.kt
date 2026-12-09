package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeList
import io.github.nobuddyorg.pixelbuddy.core.data.apps.ListSection
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.test.assertEquals

/** The rows of the list of all apps with groups (#91). */
@RunWith(AndroidJUnit4::class)
class AppListRowsTest {
    private val sorter = AppSorter(Locale.GERMANY)
    private val signal = launcherApp("Signal")
    private val threema = launcherApp("Threema")
    private val maps = launcherApp("Maps")
    private val visible = sorter.sort(listOf(signal, threema, maps))
    private val chats = AppGroup("chats", "Chats", apps = listOf(signal.key, threema.key))

    private fun sections(appsInList: Boolean = false): List<ListSection> {
        val settings = GroupSettings(listOf(chats), appsInList = appsInList)
        return HomeList.arrange(visible, HomeList.groups(visible, settings, sorter), settings, sorter)
    }

    @Test
    fun `a closed group is one row, an open one has its apps under it`() {
        assertEquals(
            listOf("section/■", "group/chats", "section/M", "app/" + maps.key.id),
            listRows(sections(), open = emptySet()).map { it.key },
        )
        val open = listRows(sections(), open = setOf("chats"))
        assertEquals(
            listOf(
                "section/■",
                "group/chats",
                "groupapp/chats/" + signal.key.id,
                "groupapp/chats/" + threema.key.id,
                "section/M",
                "app/" + maps.key.id,
            ),
            open.map { it.key },
        )
        assertEquals(true, (open[1] as ListRow.Group).open)
        assertEquals(signal, (open[2] as ListRow.GroupApp).app)
    }

    @Test
    fun `an app in its group and among the letters has two rows of its own`() {
        val rows = listRows(sections(appsInList = true), open = setOf("chats", "gone"))

        assertEquals(rows.size, rows.map { it.key }.distinct().size)
        val signals = rows.filter { (it as? ListRow.App)?.app == signal || (it as? ListRow.GroupApp)?.app == signal }
        assertEquals(2, signals.size)
    }

    @Test
    fun `each section starts at its label, after the open groups' apps`() {
        assertEquals(mapOf("■" to 0, "M" to 2), sectionStarts(listRows(sections(), emptySet())))
        assertEquals(mapOf("■" to 0, "M" to 4), sectionStarts(listRows(sections(), setOf("chats"))))
        assertEquals(listOf("■", "M"), sectionStarts(listRows(sections(), emptySet())).keys.toList())
    }
}
