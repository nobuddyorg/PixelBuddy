package io.github.nobuddyorg.pixelbuddy.feature.home

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchTransitionTest {
    private val threshold = 168f

    @Test
    fun `up to the swipe threshold a pull changes nothing, then it goes on evenly from there`() {
        // Inside the dead zone: nothing at all.
        listOf(-5f, 0f, 10f, 100f, threshold).forEach { px ->
            assertEquals(0f, SearchTransition.pullProgress(px, threshold), "at $px")
            assertEquals(0f, SearchTransition.pastThreshold(px, threshold), "at $px")
            assertEquals(0f, SearchTransition.searchAlpha(SearchTransition.pullProgress(px, threshold)), "at $px")
            assertEquals(1f, SearchTransition.homeAlpha(SearchTransition.pullProgress(px, threshold)), "at $px")
        }
        // From there on, continuous: a third of the way one swipe distance further, all of it at three.
        assertEquals(0.01f / (3 * threshold), SearchTransition.pullProgress(threshold + 0.01f, threshold), 0.000001f)
        assertEquals(1f / 3f, SearchTransition.pullProgress(2 * threshold, threshold), 0.0001f)
        assertEquals(1f, SearchTransition.pullProgress(4 * threshold, threshold))
        assertEquals(1f, SearchTransition.pullProgress(10 * threshold, threshold))
        assertEquals(42f, SearchTransition.pastThreshold(threshold + 42f, threshold))
        val pulls = (0..100).map { it * 8f }
        val progress = pulls.map { SearchTransition.pullProgress(it, threshold) }
        assertEquals(progress.sorted(), progress)
        progress.zipWithNext { a, b -> assertTrue(b - a <= 8f / (3 * threshold) + 0.0001f, "$a then $b") }
    }

    @Test
    fun `the search shows only past the threshold`() {
        assertEquals(0f, SearchTransition.searchAlpha(SearchTransition.pullProgress(threshold, threshold)))
        assertTrue(SearchTransition.searchAlpha(SearchTransition.pullProgress(threshold + 20f, threshold)) > 0f)
    }

    @Test
    fun `the search fades in early and then quickly completes`() {
        val steps = (0..30).map { it / 30f }
        val search = steps.map(SearchTransition::searchAlpha)

        // Above an even fade all the way (#112): more than half there a third of the way.
        steps.drop(1).dropLast(1).forEach { assertTrue(SearchTransition.searchAlpha(it) > it, "at $it") }
        assertTrue(SearchTransition.searchAlpha(1f / 3f) > 0.5f)
        assertEquals(search.sorted(), search)
        // Ease-out: each step adds less than the one before.
        val gains = search.zipWithNext { a, b -> b - a }
        gains.zipWithNext { a, b -> assertTrue(b <= a + 0.000001f, "$a then $b") }
    }

    @Test
    fun `during a pull the search rises exactly with the finger`() {
        val span = threshold * SearchTransition.PULL_SPAN

        assertEquals(span, SearchTransition.panelOffset(0f, span))
        assertEquals(0f, SearchTransition.panelOffset(1f, span))
        // Up to the threshold it stays where it is; from there each pixel the finger pulls up, the search comes a pixel
        // closer, until it is in place.
        listOf(0f, 10f, 168f).forEach { px ->
            assertEquals(span, SearchTransition.panelOffset(SearchTransition.pullProgress(px, threshold), span))
        }
        listOf(169f, 300f, 503f, 671f).forEach { px ->
            val cover = SearchTransition.pullProgress(px, threshold)
            assertEquals(span - (px - threshold), SearchTransition.panelOffset(cover, span), 0.01f)
        }
        assertEquals(0f, SearchTransition.panelOffset(SearchTransition.pullProgress(900f, threshold), span))
        assertEquals(span, SearchTransition.panelOffset(-0.5f, span))
    }

    @Test
    fun `home and the search mirror each other`() {
        val steps = (0..20).map { it / 20f }

        steps.forEach { assertEquals(1f, SearchTransition.homeAlpha(it) + SearchTransition.searchAlpha(it), 0.000001f) }
        assertEquals(1f, SearchTransition.homeAlpha(0f))
        assertEquals(0f, SearchTransition.searchAlpha(0f))
        assertEquals(0f, SearchTransition.homeAlpha(1f))
        assertEquals(1f, SearchTransition.searchAlpha(1f))
        val home = steps.map(SearchTransition::homeAlpha)
        assertEquals(home.sortedDescending(), home)
        // Clamped outside 0 to 1.
        assertEquals(1f, SearchTransition.homeAlpha(-0.5f))
        assertEquals(0f, SearchTransition.searchAlpha(-0.5f))
        assertEquals(0f, SearchTransition.homeAlpha(1.5f))
        assertEquals(1f, SearchTransition.searchAlpha(1.5f))
    }

    @Test
    fun `the blocks carry on at the finger's speed, within the default and the fastest pace`() {
        // No speed: the default pace, the whole screen in 280 ms, only the rest of the way after a pull.
        assertEquals(280, SearchTransition.revealMillis(from = 0f, speed = 0f))
        assertEquals(140, SearchTransition.revealMillis(from = 0.5f, speed = 0f))
        // Five screens a second: the remaining 0.8 in 160 ms.
        assertEquals(160, SearchTransition.revealMillis(from = 0.2f, speed = 5f))
        // However fast the fling, no quicker than 120 ms for the whole screen.
        assertEquals(120, SearchTransition.revealMillis(from = 0f, speed = 1000f))
        assertEquals(72, SearchTransition.revealMillis(from = 0.4f, speed = 1000f))
        // Already at the top, or past it: nothing left to do.
        assertEquals(0, SearchTransition.revealMillis(from = 1f, speed = 3f))
        assertEquals(0, SearchTransition.revealMillis(from = 1.2f, speed = 3f))
        // Downwards counts as no speed.
        assertEquals(280, SearchTransition.revealMillis(from = 0f, speed = -3f))
    }

    @Test
    fun `a swipe acts past the distance, or when quick in its own direction`() {
        fun end(
            distance: Float,
            velocity: Float,
        ) = SearchTransition.swipeEnd(distance, velocity, threshold = 64f, minVelocity = 1500f)

        assertEquals(SwipeEnd.Up, end(-70f, 0f))
        assertEquals(SwipeEnd.Down, end(70f, 0f))
        assertEquals(SwipeEnd.Up, end(-20f, -2000f))
        assertEquals(SwipeEnd.Down, end(20f, 2000f))
        // Short and slow, quick the other way, or quick without moving: nothing.
        assertEquals(SwipeEnd.None, end(-20f, -1000f))
        assertEquals(SwipeEnd.None, end(-20f, 2000f))
        assertEquals(SwipeEnd.None, end(20f, -2000f))
        assertEquals(SwipeEnd.None, end(0f, -5000f))
    }

    @Test
    fun `short of the threshold nothing on home moves or lights, from the click on home's lead comes in`() {
        // Home looks as at rest for the whole first stretch: no nudge, no glow, no scale, nothing of the search.
        listOf(-10f, 0f, 1f, 20f, threshold / 2, threshold - 0.01f).forEach { px ->
            val lead = SearchTransition.leadTarget(px, threshold)
            val cover = SearchTransition.pullProgress(px, threshold)
            assertEquals(0f, lead, "at $px")
            assertEquals(0f, SearchTransition.glow(lead, cover), "at $px")
            SearchRise.entries.forEach { rise ->
                assertEquals(0f, SearchTransition.homeLift(rise, lead, cover, 42f, 63f, grid = 10.5f), "$rise at $px")
                assertEquals(1f, SearchTransition.homeScale(rise, cover), "$rise at $px")
            }
            assertEquals(1f, SearchTransition.homeAlpha(cover), "at $px")
            assertEquals(0f, SearchTransition.searchAlpha(cover), "at $px")
        }
        // At the threshold, with the click, all of it: the nudge and the glow come in from there.
        assertEquals(1f, SearchTransition.leadTarget(threshold, threshold))
        assertEquals(1f, SearchTransition.leadTarget(5 * threshold, threshold))
        assertEquals(1f, SearchTransition.glow(SearchTransition.leadTarget(threshold, threshold), 0f))
        assertEquals(42f, SearchTransition.homeLift(SearchRise.Smooth, 1f, 0f, 42f, 63f, grid = 10.5f))
        // Quickly, not at once: well under the reveal over the whole screen.
        assertTrue(SearchTransition.LEAD_MILLIS in 120..180)
        assertTrue(SearchTransition.LEAD_MILLIS < SearchTransition.REVEAL_MILLIS)
    }

    @Test
    fun `the glow along the bottom comes in with home's lead and goes as the wall rises`() {
        assertEquals(0f, SearchTransition.glow(0f, 0f))
        assertEquals(0.5f, SearchTransition.glow(0.5f, 0f))
        assertEquals(1f, SearchTransition.glow(1f, 0f))
        assertTrue(SearchTransition.glow(1f, 0.05f) in 0.1f..0.9f)
        assertEquals(0f, SearchTransition.glow(1f, 0.2f))
        assertEquals(0f, SearchTransition.glow(1f, 1f))
    }

    @Test
    fun `home gives a little as its lead comes in, like a rubber band, then lifts with the wall`() {
        val nudge = 42f
        val lift = 63f

        fun lift(
            rise: SearchRise,
            lead: Float,
            cover: Float,
        ) = SearchTransition.homeLift(rise, lead, cover, nudge, lift, grid = 10.5f)

        // At rest nothing, the lead in the whole nudge, covered the nudge and the lift.
        assertEquals(0f, lift(SearchRise.Smooth, 0f, 0f))
        assertEquals(nudge, lift(SearchRise.Smooth, 1f, 0f))
        assertEquals(nudge + lift, lift(SearchRise.Smooth, 1f, 1f))
        // A rubber band: it gives more at first, less and less as the lead comes in.
        val leads = (0..20).map { lift(SearchRise.Smooth, it / 20f, 0f) }
        assertEquals(leads.sorted(), leads)
        val gains = leads.zipWithNext { a, b -> b - a }
        gains.zipWithNext { a, b -> assertTrue(b <= a + 0.0001f, "$a then $b") }
        assertTrue(lift(SearchRise.Smooth, 0.5f, 0f) > nudge / 2)
        // Opened by a tap, without a pull, home lifts as smoothly with the wall alone.
        val covers = (0..20).map { lift(SearchRise.Smooth, 0f, it / 20f) }
        assertEquals(covers.sorted(), covers)
        assertEquals(nudge + lift, covers.last())
    }

    @Test
    fun `the pixel look lifts home in steps of the grid, without animations it stays`() {
        (0..40).forEach { step ->
            val lead = step / 40f
            val px = SearchTransition.homeLift(SearchRise.Pixel, lead, lead / 2, 42f, 63f, grid = 10.5f)
            assertEquals(0f, px % 10.5f, 0.001f, "at $lead")
            assertTrue(px <= SearchTransition.homeLift(SearchRise.Mixed, lead, lead / 2, 42f, 63f, 10.5f))
            assertEquals(0f, SearchTransition.homeLift(SearchRise.Still, lead, lead / 2, 42f, 63f, 10.5f))
        }
        assertEquals(
            SearchTransition.homeLift(SearchRise.Smooth, 0.3f, 0f, 42f, 63f, 10.5f),
            SearchTransition.homeLift(SearchRise.Mixed, 0.3f, 0f, 42f, 63f, 10.5f),
        )
    }

    @Test
    fun `only the clean look shrinks home, a little`() {
        assertEquals(1f, SearchTransition.homeScale(SearchRise.Smooth, 0f))
        assertEquals(1f - SearchTransition.HOME_SHRINK, SearchTransition.homeScale(SearchRise.Smooth, 1f))
        assertTrue(SearchTransition.HOME_SHRINK <= 0.1f)
        listOf(SearchRise.Pixel, SearchRise.Mixed, SearchRise.Still).forEach {
            assertEquals(1f, SearchTransition.homeScale(it, 0.7f))
        }
    }
}
