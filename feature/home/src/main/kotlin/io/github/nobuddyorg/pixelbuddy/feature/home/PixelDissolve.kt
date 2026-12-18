package io.github.nobuddyorg.pixelbuddy.feature.home

/**
 * The search's backdrop rising in blocks from the bottom: each column a little ahead or behind the next (in Bayer
 * order, so neighbours differ), a ragged skyline. At [progress] 0 nothing is covered, at 1 everything. Pure, so the
 * shape is tested without drawing.
 */
internal object PixelDissolve {
    /** How much of the height the ragged edge spans. */
    const val EDGE = 0.06f

    /** The 1-D Bayer order (bit reversal): no two neighbours are close in height. */
    private val order = intArrayOf(0, 4, 2, 6, 1, 5, 3, 7)

    /** Whether the block in [column] and [row] (0 at the bottom) of [rows] is covered at [progress]. */
    fun covers(
        column: Int,
        row: Int,
        rows: Int,
        progress: Float,
    ): Boolean = progress * (1 + EDGE) > height(row, rows) + EDGE * threshold(column)

    /** Rows from the bottom that are fully covered whatever the column; above them is the edge. */
    fun solidRows(
        rows: Int,
        progress: Float,
    ): Int = (0 until rows).firstOrNull { height(it, rows) + EDGE > progress * (1 + EDGE) } ?: rows

    /** Rows from the bottom that are at least partly covered. */
    fun touchedRows(
        rows: Int,
        progress: Float,
    ): Int = (0 until rows).firstOrNull { height(it, rows) >= progress * (1 + EDGE) } ?: rows

    /** How many blocks of [column] are covered at [progress], from the bottom: where its skyline is (#352). */
    fun columnRows(
        column: Int,
        rows: Int,
        progress: Float,
    ): Int {
        var covered = 0
        while (covered < rows && covers(column, covered, rows, progress)) covered++
        return covered
    }

    private fun height(
        row: Int,
        rows: Int,
    ) = row.toFloat() / rows

    private fun threshold(column: Int) = (order[column % order.size] + 0.5f) / order.size
}
