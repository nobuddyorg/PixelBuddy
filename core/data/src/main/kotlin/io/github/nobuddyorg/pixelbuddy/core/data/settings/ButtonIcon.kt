package io.github.nobuddyorg.pixelbuddy.core.data.settings

import kotlinx.serialization.Serializable

/**
 * The pixel icons the floating button can show (#382): 8 × 8 [pixels], `X` for a pixel, like a group's symbols. The
 * first ones stand for the actions ([of]), the last ones only for themselves. Stored in the settings: don't rename.
 */
@Serializable
enum class ButtonIcon(
    val pixels: List<String>,
) {
    /** The button's own, when a tap does nothing. */
    Dot(
        listOf(
            "........",
            "..XXXX..",
            ".XXXXXX.",
            ".XXXXXX.",
            ".XXXXXX.",
            ".XXXXXX.",
            "..XXXX..",
            "........",
        ),
    ),
    Search(
        listOf(
            ".XXXX...",
            "X....X..",
            "X....X..",
            "X....X..",
            "X....X..",
            ".XXXXX..",
            "......XX",
            ".......X",
        ),
    ),
    Lines(
        listOf(
            "X.XXXXXX",
            "........",
            "X.XXXXXX",
            "........",
            "X.XXXXXX",
            "........",
            "X.XXXXXX",
            "........",
        ),
    ),
    Bell(
        listOf(
            "...XX...",
            "..XXXX..",
            ".XXXXXX.",
            ".XXXXXX.",
            ".XXXXXX.",
            "XXXXXXXX",
            "........",
            "...XX...",
        ),
    ),
    Sliders(
        listOf(
            "..X.....",
            "XXXXXXXX",
            "..X.....",
            "........",
            ".....X..",
            "XXXXXXXX",
            ".....X..",
            "........",
        ),
    ),
    Gear(
        listOf(
            "X..XX..X",
            ".XXXXXX.",
            ".XX..XX.",
            "XX....XX",
            "XX....XX",
            ".XX..XX.",
            ".XXXXXX.",
            "X..XX..X",
        ),
    ),
    Lock(
        listOf(
            "..XXXX..",
            ".X....X.",
            ".X....X.",
            "XXXXXXXX",
            "XXX..XXX",
            "XXX..XXX",
            "XXXXXXXX",
            "........",
        ),
    ),
    Power(
        listOf(
            "...XX...",
            ".X.XX.X.",
            "X..XX..X",
            "X..XX..X",
            "X......X",
            "X......X",
            ".X....X.",
            "..XXXX..",
        ),
    ),
    Camera(
        listOf(
            "..XXX...",
            "XXXXXXXX",
            "XX....XX",
            "X..XX..X",
            "X..XX..X",
            "XX....XX",
            "XXXXXXXX",
            "........",
        ),
    ),
    Cartridge(
        listOf(
            "XXXXXXXX",
            "X......X",
            "X.XXXX.X",
            "X.XXXX.X",
            "X......X",
            "XXXXXXXX",
            ".X.XX.X.",
            ".X.XX.X.",
        ),
    ),
    Sparkle(
        listOf(
            "...X....",
            "...X....",
            "..XXX...",
            "XXXXXXX.",
            "..XXX...",
            "...X..X.",
            "...X.XXX",
            "......X.",
        ),
    ),
    Tiles(
        listOf(
            "XXX..XXX",
            "XXX..XXX",
            "XXX..XXX",
            "........",
            "........",
            "XXX..XXX",
            "XXX..XXX",
            "XXX..XXX",
        ),
    ),
    Window(
        listOf(
            "XXXXXXXX",
            "X.X....X",
            "XXXXXXXX",
            "X......X",
            "X......X",
            "X......X",
            "XXXXXXXX",
            "........",
        ),
    ),
    Heart(
        listOf(
            ".XX..XX.",
            "XXXXXXXX",
            "XXXXXXXX",
            "XXXXXXXX",
            ".XXXXXX.",
            "..XXXX..",
            "...XX...",
            "........",
        ),
    ),
    Paw(
        listOf(
            "..X..X..",
            "..X..X..",
            "X......X",
            "X.XXXX.X",
            "..XXXX..",
            ".XXXXXX.",
            ".XX..XX.",
            "........",
        ),
    ),
    ;

    companion object {
        /** The icon of [action]. */
        fun of(action: GestureAction): ButtonIcon =
            when (action) {
                GestureAction.Nothing -> Dot
                GestureAction.Search -> Search
                GestureAction.AllApps -> Lines
                GestureAction.Notifications -> Bell
                GestureAction.QuickSettings -> Sliders
                GestureAction.Settings -> Gear
                GestureAction.Lock -> Lock
                GestureAction.PowerMenu -> Power
                GestureAction.Screenshot -> Camera
                GestureAction.Cartridges -> Cartridge
                GestureAction.Surprise -> Sparkle
                GestureAction.Group -> Tiles
                GestureAction.App -> Window
            }
    }
}
