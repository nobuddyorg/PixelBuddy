package io.github.nobuddyorg.pixelbuddy.core.data.apps

/**
 * [name] as a name the user gave something is stored: on one line, without spaces around it, without half emojis
 * and at most [maxLength] characters; null if nothing is left. For an app's name (#99) and a group's (#91), also from
 * a file (#21), which may come from anywhere.
 */
internal fun cleanName(
    name: String,
    maxLength: Int,
): String? {
    // A text field that cuts at the limit can keep half an emoji, wherever the cursor was.
    val line = name.replace(LONE_HALVES, "").replace(LINE_BREAKS_AND_CONTROLS, " ").trim()
    // Nor cut between the two halves of one here.
    val end = maxLength - if (line.length > maxLength && line[maxLength - 1].isHighSurrogate()) 1 else 0
    return line.take(end).trimEnd().ifEmpty { null }
}

private val LINE_BREAKS_AND_CONTROLS = Regex("[\\p{Cc}\\p{Zl}\\p{Zp}]+")

/** Halves of a character without the other one (an emoji is two `Char`s); a pair is one code point. */
private val LONE_HALVES = Regex("\\p{Cs}")
