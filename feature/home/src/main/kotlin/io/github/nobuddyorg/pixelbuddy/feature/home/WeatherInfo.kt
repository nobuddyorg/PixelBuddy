package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.weather.Freshness
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherCondition
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherReport
import io.github.nobuddyorg.pixelbuddy.core.weather.displayDegrees
import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Weather in the info line: a pixel glyph and the temperature. Dimmed once the report is 3 hours old and gone
 * after 12 ([Freshness]). [onClickLabel] says what a tap does (refresh or open an app); a long press
 * [onLongClick]: its settings (#105).
 */
@Composable
internal fun WeatherInfo(
    report: WeatherReport,
    fahrenheit: Boolean,
    now: Instant,
    onClickLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val freshness = Freshness.of(report, now)
    val longClickLabel = stringResource(R.string.home_open_its_settings)
    if (freshness == Freshness.Hidden) return
    val degrees = displayDegrees(report.temperatureCelsius, fahrenheit)
    val description =
        stringResource(
            if (fahrenheit) R.string.home_weather_fahrenheit else R.string.home_weather_celsius,
            stringResource(report.condition.label),
            degrees,
        )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
            modifier
                // A 48 dp touch target, though the text is small.
                .heightIn(min = 48.dp)
                .alpha(if (freshness == Freshness.Dimmed) 0.5f else 1f)
                .combinedClickable(onLongClick = onLongClick, onClick = onClick)
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    onClick(label = onClickLabel) {
                        onClick()
                        true
                    }
                    if (onLongClick != null) {
                        onLongClick(label = longClickLabel) {
                            onLongClick()
                            true
                        }
                    }
                },
    ) {
        WeatherGlyph(report.condition)
        BasicText("$degrees°", style = PixelText.small.copy(color = PixelBuddyTheme.style.text))
    }
}

/**
 * A 7 × 7 pixel glyph, every pixel the same whole number of screen pixels; [smooth] draws the same symbol in smooth
 * shapes, as big.
 */
@Composable
internal fun WeatherGlyph(
    condition: WeatherCondition,
    modifier: Modifier = Modifier,
    color: Color = PixelBuddyTheme.style.text,
    smooth: Boolean = PixelBuddyTheme.style.smoothSymbols,
) {
    val rows = WeatherGlyphs.of(condition)
    val cell = with(LocalDensity.current) { max(1, 2.dp.toPx().roundToInt()) }
    val side = with(LocalDensity.current) { (cell * GLYPH_SIZE).toDp() }
    if (smooth) {
        Canvas(modifier.size(side)) { smoothWeather(condition, color) }
        return
    }
    Canvas(modifier.size(side)) {
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == '#') {
                    drawRect(
                        color,
                        Offset((x * cell).toFloat(), (y * cell).toFloat()),
                        Size(cell.toFloat(), cell.toFloat()),
                    )
                }
            }
        }
    }
}

private const val GLYPH_SIZE = 7

/** [condition] in smooth shapes over the whole canvas: lines with round ends, filled clouds. */
private fun DrawScope.smoothWeather(
    condition: WeatherCondition,
    color: Color,
) {
    val s = size.minDimension
    val line = s / 10f
    when (condition) {
        WeatherCondition.ClearDay -> {
            sun(Offset(s / 2, s / 2), s * 0.2f, s * 0.31f, s * 0.47f, line, color)
        }

        WeatherCondition.ClearNight -> {
            val moon =
                Path().apply {
                    op(
                        Path().apply { addOval(Rect(Offset(s * 0.46f, s / 2), s * 0.38f)) },
                        Path().apply { addOval(Rect(Offset(s * 0.68f, s * 0.38f), s * 0.32f)) },
                        PathOperation.Difference,
                    )
                }
            drawPath(moon, color)
        }

        WeatherCondition.PartlyCloudy -> {
            sun(Offset(s * 0.34f, s * 0.34f), s * 0.14f, s * 0.22f, s * 0.32f, line * 0.8f, color)
            cloud(Offset(s * 0.12f, s * 0.36f), s * 0.88f, color)
        }

        WeatherCondition.Cloudy -> {
            cloud(Offset(0f, s * 0.2f), s, color)
        }

        WeatherCondition.Fog -> {
            listOf(0.22f to 0.94f, 0.5f to 0.84f, 0.78f to 0.7f).forEachIndexed { i, (y, end) ->
                val start = if (i == 1) 0.16f else 0.06f
                drawLine(color, Offset(s * start, s * y), Offset(s * end, s * y), line * 1.2f, StrokeCap.Round)
            }
        }

        WeatherCondition.Rain -> {
            cloud(Offset(0f, 0f), s, color)
            listOf(0.26f, 0.5f, 0.74f).forEach { x ->
                drawLine(color, Offset(s * x, s * 0.7f), Offset(s * (x - 0.1f), s * 0.94f), line, StrokeCap.Round)
            }
        }

        WeatherCondition.Snow -> {
            val center = Offset(s / 2, s / 2)
            repeat(SNOW_ARMS) { i ->
                val angle = i * PI / SNOW_ARMS
                val d = Offset((cos(angle) * s * 0.44f).toFloat(), (sin(angle) * s * 0.44f).toFloat())
                drawLine(color, center - d, center + d, line, StrokeCap.Round)
            }
        }

        WeatherCondition.Thunder -> {
            cloud(Offset(0f, 0f), s, color)
            val bolt =
                Path().apply {
                    moveTo(s * 0.56f, s * 0.56f)
                    lineTo(s * 0.3f, s * 0.8f)
                    lineTo(s * 0.48f, s * 0.8f)
                    lineTo(s * 0.38f, s)
                    lineTo(s * 0.7f, s * 0.72f)
                    lineTo(s * 0.52f, s * 0.72f)
                    lineTo(s * 0.62f, s * 0.56f)
                    close()
                }
            drawPath(bolt, color)
        }
    }
}

/** A round sun at [center]: a disc of [radius], rays from [from] to [to]. */
private fun DrawScope.sun(
    center: Offset,
    radius: Float,
    from: Float,
    to: Float,
    line: Float,
    color: Color,
) {
    drawCircle(color, radius, center)
    repeat(SUN_RAYS) { i ->
        val angle = i * 2 * PI / SUN_RAYS
        val dx = cos(angle).toFloat()
        val dy = sin(angle).toFloat()
        drawLine(color, center + Offset(dx * from, dy * from), center + Offset(dx * to, dy * to), line, StrokeCap.Round)
    }
}

/** A filled cloud [width] wide, its top left at [topLeft]; it is about 0.55 × [width] high. */
private fun DrawScope.cloud(
    topLeft: Offset,
    width: Float,
    color: Color,
) {
    val w = width
    drawCircle(color, w * 0.19f, topLeft + Offset(w * 0.3f, w * 0.33f))
    drawCircle(color, w * 0.24f, topLeft + Offset(w * 0.58f, w * 0.26f))
    drawRoundRect(
        color,
        topLeft = topLeft + Offset(w * 0.06f, w * 0.3f),
        size = Size(w * 0.88f, w * 0.24f),
        cornerRadius = CornerRadius(w * 0.12f),
    )
}

private const val SUN_RAYS = 8
private const val SNOW_ARMS = 3

internal val WeatherCondition.label: Int
    get() =
        when (this) {
            WeatherCondition.ClearDay -> R.string.weather_clear
            WeatherCondition.ClearNight -> R.string.weather_clear_night
            WeatherCondition.PartlyCloudy -> R.string.weather_partly_cloudy
            WeatherCondition.Cloudy -> R.string.weather_cloudy
            WeatherCondition.Fog -> R.string.weather_fog
            WeatherCondition.Rain -> R.string.weather_rain
            WeatherCondition.Snow -> R.string.weather_snow
            WeatherCondition.Thunder -> R.string.weather_thunder
        }

/** Pixel art for each condition, 7 × 7. */
internal object WeatherGlyphs {
    fun of(condition: WeatherCondition): List<String> =
        when (condition) {
            WeatherCondition.ClearDay -> SUN
            WeatherCondition.ClearNight -> MOON
            WeatherCondition.PartlyCloudy -> PARTLY_CLOUDY
            WeatherCondition.Cloudy -> CLOUD
            WeatherCondition.Fog -> FOG
            WeatherCondition.Rain -> RAIN
            WeatherCondition.Snow -> SNOW
            WeatherCondition.Thunder -> THUNDER
        }

    private val SUN = listOf("#..#..#", ".#...#.", "..###..", "#.###.#", "..###..", ".#...#.", "#..#..#")
    private val MOON = listOf("..###..", ".##....", "##.....", "##.....", "##.....", ".##....", "..###..")
    private val PARTLY_CLOUDY = listOf("#.#....", ".#.##..", "#.#####", ".######", "#######", ".......", ".......")
    private val CLOUD = listOf(".......", ".##.##.", "#######", "#######", ".#####.", ".......", ".......")
    private val FOG = listOf(".......", "#######", ".......", ".######", ".......", "######.", ".......")
    private val RAIN = listOf(".##.##.", "#######", ".#####.", ".......", ".#.#.#.", "#.#.#..", ".......")
    private val SNOW = listOf("#..#..#", ".#.#.#.", "..###..", "#######", "..###..", ".#.#.#.", "#..#..#")
    private val THUNDER = listOf(".##.##.", "#######", ".#####.", "...#...", "..##...", ".##....", ".#.....")
}
