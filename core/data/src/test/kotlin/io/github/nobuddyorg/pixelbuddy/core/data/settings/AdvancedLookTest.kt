package io.github.nobuddyorg.pixelbuddy.core.data.settings

import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Exact sizes, spacing and colours (#110). */
class AdvancedLookTest {
    @Test
    fun `nothing is set by default, so home looks as the steps and defaults say`() {
        assertEquals(AdvancedLook(), Appearance().advanced)
        assertEquals(0, AdvancedLook().count)
        assertEquals(HomeLook(), Appearance().look)
    }

    @Test
    fun `without exact values the look follows the steps`() {
        val look =
            Appearance(
                clockSize = SizeStep.Large,
                textSize = SizeStep.Small,
                infoSize = SizeStep.ExtraSmall,
                iconSize = IconSize.Large,
                railSize = RailSize.ExtraLarge,
            ).look

        assertEquals(96, look.clockHeightDp)
        assertEquals(0.85f, look.textScale)
        assertEquals(17, look.textSp)
        assertEquals(0.7f, look.infoScale)
        assertEquals(10, look.infoSp)
        assertEquals(56, look.iconDp)
        assertEquals(30f, look.railSp)
        assertEquals(
            HomeLook(),
            look.copy(clockHeightDp = 72, textScale = 1f, infoScale = 1f, iconDp = 48, railSp = 20f),
        )
    }

    @Test
    fun `exact values replace the steps and the defaults`() {
        val advanced =
            AdvancedLook(
                clockHeightDp = 81,
                textSp = 25,
                infoSp = 21,
                iconDp = 60,
                railSp = 14,
                sideMarginDp = 12,
                rowGapDp = 0,
                iconGapDp = 24,
                headerTopDp = 48,
                headerBottomDp = 4,
                textColour = TextColour.Cream,
                secondaryColour = TextColour.Pink,
                clockColour = TextColour.Cyan,
            )
        val look = Appearance(clockSize = SizeStep.Small, textSize = SizeStep.Large, advanced = advanced).look

        assertEquals(
            HomeLook(
                clockHeightDp = 81,
                textScale = 1.25f,
                infoScale = 1.5f,
                iconDp = 60,
                railSp = 14f,
                sideMarginDp = 12,
                rowGapDp = 0,
                iconGapDp = 24,
                headerTopDp = 48,
                headerBottomDp = 4,
                textArgb = TextColour.Cream.argb,
                secondaryArgb = TextColour.Pink.argb,
                clockArgb = TextColour.Cyan.argb,
            ),
            look,
        )
        assertEquals(25, look.textSp)
        assertEquals(21, look.infoSp)
        assertEquals(13, advanced.count)
    }

    @Test
    fun `the space between the clock and the date is automatic until set, and stays in range`() {
        assertNull(Appearance().look.clockGapDp)
        assertEquals(0, Appearance(advanced = AdvancedLook(clockGapDp = 0)).look.clockGapDp)
        assertEquals(20, Appearance(advanced = AdvancedLook(clockGapDp = 20)).look.clockGapDp)
        assertEquals(64, Appearance(advanced = AdvancedLook(clockGapDp = 500)).look.clockGapDp)
        assertEquals(0, Appearance(advanced = AdvancedLook(clockGapDp = -8)).look.clockGapDp)
        assertEquals(1, AdvancedLook(clockGapDp = 0).count)
    }

    @Test
    fun `the space above and below the cartridge is automatic until set, then within 0 to 64 dp`() {
        assertNull(Appearance().look.cartridgeGapTopDp)
        assertNull(Appearance().look.cartridgeGapBottomDp)
        val set = Appearance(advanced = AdvancedLook(cartridgeGapTopDp = 0, cartridgeGapBottomDp = 20)).look
        assertEquals(0, set.cartridgeGapTopDp)
        assertEquals(20, set.cartridgeGapBottomDp)
        val wild = Appearance(advanced = AdvancedLook(cartridgeGapTopDp = -4, cartridgeGapBottomDp = 500)).look
        assertEquals(0, wild.cartridgeGapTopDp)
        assertEquals(64, wild.cartridgeGapBottomDp)
        assertEquals(2, AdvancedLook(cartridgeGapTopDp = 0, cartridgeGapBottomDp = 0).count)
    }

    @Test
    fun `the clock has the text's colour until it gets its own`() {
        assertEquals(TextColour.White.argb, Appearance().look.clockArgb)
        val yellow = Appearance(advanced = AdvancedLook(textColour = TextColour.Yellow)).look
        assertEquals(TextColour.Yellow.argb, yellow.clockArgb)
        assertEquals(TextColour.Grey.argb, yellow.secondaryArgb)
    }

    @Test
    fun `values out of range are brought into it, so home stays usable`() {
        val huge =
            AdvancedLook(
                clockHeightDp = 4000,
                textSp = 400,
                infoSp = 400,
                iconDp = 500,
                railSp = 99,
                sideMarginDp = 1000,
                rowGapDp = 300,
                iconGapDp = 200,
                headerTopDp = 2000,
                headerBottomDp = 900,
            )
        val tiny =
            AdvancedLook(
                clockHeightDp = 0,
                textSp = 1,
                infoSp = -5,
                iconDp = -3,
                railSp = 0,
                sideMarginDp = 0,
                rowGapDp = -10,
                iconGapDp = 0,
                headerTopDp = 0,
                headerBottomDp = -1,
            )

        val big = Appearance(advanced = huge).look
        assertEquals(
            listOf(128, 32, 24, 80, 32, 64, 32, 40, 120, 64),
            listOf(
                big.clockHeightDp,
                big.textSp,
                big.infoSp,
                big.iconDp,
                big.railSp.toInt(),
                big.sideMarginDp,
                big.rowGapDp,
                big.iconGapDp,
                big.headerTopDp,
                big.headerBottomDp,
            ),
        )
        val small = Appearance(advanced = tiny).look
        assertEquals(
            listOf(32, 12, 8, 24, 8, 8, 0, 4, 24, 0),
            listOf(
                small.clockHeightDp,
                small.textSp,
                small.infoSp,
                small.iconDp,
                small.railSp.toInt(),
                small.sideMarginDp,
                small.rowGapDp,
                small.iconGapDp,
                small.headerTopDp,
                small.headerBottomDp,
            ),
        )
    }

    @Test
    fun `the steps and defaults lie in the ranges, so exact values start where home is`() {
        SizeStep.entries.forEach { step ->
            assertTrue(step.clockHeightDp in AdvancedLook.CLOCK_HEIGHT_DP, "$step")
            assertTrue(Appearance(textSize = step).look.textSp in AdvancedLook.TEXT_SP, "$step")
            assertTrue(Appearance(infoSize = step).look.infoSp in AdvancedLook.INFO_SP, "$step")
        }
        IconSize.entries.forEach { assertTrue(it.dp in AdvancedLook.ICON_DP, "$it") }
        RailSize.entries.forEach { assertTrue(it.sp.toInt() in AdvancedLook.RAIL_SP, "$it") }
        assertTrue(HomeLook.SIDE_MARGIN_DP in AdvancedLook.SIDE_MARGIN_DP)
        assertTrue(HomeLook.ROW_GAP_DP in AdvancedLook.ROW_GAP_DP)
        assertTrue(HomeLook.ICON_GAP_DP in AdvancedLook.ICON_GAP_DP)
        assertTrue(HomeLook.HEADER_TOP_DP in AdvancedLook.HEADER_TOP_DP)
        assertTrue(HomeLook.HEADER_BOTTOM_DP in AdvancedLook.HEADER_BOTTOM_DP)
    }

    @Test
    fun `the space above the clock always holds the moon`() {
        // The moving sky's moon (#81) is 11 sky pixels high, each 1.5 dp rounded to whole screen pixels, and stays
        // above the clock, where there is no text. A status bar that ends within a sky pixel costs one.
        listOf(1f, 1.5f, 2f, 2.625f, 3f, 3.5f, 4f).forEach { density ->
            val skyPixel = maxOf(1, (1.5f * density).roundToInt())
            val rows = (AdvancedLook.HEADER_TOP_DP.first * density / skyPixel).toInt() - 1
            assertTrue(rows >= 11, "density $density: $rows rows")
        }
    }

    private val serializer = SettingsSerializer()

    private suspend fun write(settings: Settings): String =
        ByteArrayOutputStream().also { serializer.writeTo(settings, it) }.toByteArray().decodeToString()

    private suspend fun read(json: String): Settings = serializer.readFrom(json.byteInputStream())

    @Test
    fun `exact values survive a round trip, colours stored by name`() =
        runTest {
            val settings =
                Settings(
                    appearance =
                        Appearance(
                            advanced =
                                AdvancedLook(
                                    iconDp = 52,
                                    rowGapDp = 12,
                                    textColour = TextColour.Lavender,
                                    clockColour = TextColour.Peach,
                                ),
                        ),
                )

            val json = write(settings)

            assertTrue(""""iconDp":52""" in json, json)
            assertTrue(""""textColour":"Lavender"""" in json, json)
            assertTrue(""""clockColour":"Peach"""" in json, json)
            assertEquals(settings, read(json))
        }

    @Test
    fun `files from before #110 have no exact values, unknown colours are automatic`() =
        runTest {
            val old = read("""{"version":1,"appearance":{"clockSize":"Large"}}""")
            assertEquals(AdvancedLook(), old.appearance.advanced)
            assertEquals(96, old.appearance.look.clockHeightDp)

            val newer =
                read(
                    """{"version":1,"appearance":{"advanced":""" +
                        """{"textColour":"Ultraviolet","iconDp":44,"cornerRadiusDp":3}}}""",
                )
            assertNull(newer.appearance.advanced.textColour)
            assertEquals(44, newer.appearance.advanced.iconDp)
        }

    @Test
    fun `a value out of range is kept in the file but brought into range on home`() =
        runTest {
            val settings = read("""{"version":1,"appearance":{"advanced":{"iconDp":500}}}""")

            assertEquals(500, settings.appearance.advanced.iconDp)
            assertEquals(80, settings.appearance.look.iconDp)
        }
}
