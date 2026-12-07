package io.github.nobuddyorg.pixelbuddy.core.data.settings

import kotlinx.serialization.json.Json
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Size and spacing of the media controls (#25). */
class MediaLookTest {
    @Test
    fun `nothing is set by default, so the media controls look as before`() {
        val look = NotificationSettings().mediaLook

        assertEquals(MediaLook(), look)
        assertEquals(0, look.count)
        assertEquals(40, look.art)
        assertEquals(18, look.button)
        assertNull(look.text)
        // As they show: from the date's letters to the cover, and from it to the first favorite's icon.
        assertEquals(24, look.gapTop)
        assertEquals(24, look.gapBottom)
    }

    @Test
    fun `set values are used and counted`() {
        val look = MediaLook(artDp = 64, buttonDp = 27, textSp = 16, gapTopDp = 0, gapBottomDp = 24)

        assertEquals(64, look.art)
        assertEquals(27, look.button)
        assertEquals(16, look.text)
        assertEquals(0, look.gapTop)
        assertEquals(24, look.gapBottom)
        assertEquals(5, look.count)
    }

    @Test
    fun `values out of range from a damaged file are brought into it`() {
        val look = MediaLook(artDp = 1000, buttonDp = 1, textSp = 99, gapTopDp = -5, gapBottomDp = 500)

        assertEquals(MediaLook.ART_DP.last, look.art)
        assertEquals(MediaLook.BUTTON_DP.first, look.button)
        assertEquals(MediaLook.TEXT_SP.last, look.text)
        assertEquals(0, look.gapTop)
        assertEquals(MediaLook.GAP_BOTTOM_DP.last, look.gapBottom)
    }

    @Test
    fun `stored settings without them read as automatic, and set ones survive a round trip`() {
        val json = Json { ignoreUnknownKeys = true }
        assertEquals(
            NotificationSettings(media = true),
            json.decodeFromString<NotificationSettings>("""{"media":true}"""),
        )

        val set = NotificationSettings(media = true, mediaLook = MediaLook(artDp = 56, gapBottomDp = 8))
        assertEquals(set, json.decodeFromString<NotificationSettings>(json.encodeToString(set)))
    }
}
