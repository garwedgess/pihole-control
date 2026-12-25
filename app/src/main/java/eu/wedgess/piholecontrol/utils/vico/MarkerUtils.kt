package eu.wedgess.piholecontrol.utils.vico

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerDimensions
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerMargins
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.DefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.LineCartesianLayerMarkerTarget
import com.patrykandpatrick.vico.compose.common.DashedShape
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Insets
import com.patrykandpatrick.vico.compose.common.LayeredComponent
import com.patrykandpatrick.vico.compose.common.component.ShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import eu.wedgess.piholecontrol.utils.ClockFormat
import java.text.DecimalFormat
import kotlin.math.roundToLong

/** What each series is called, in their order. */
val seriesNamesKey = ExtraStore.Key<List<String>>()

/** For charts whose x values are times in epoch seconds. */
@Composable
fun rememberMarker(clockFormat: ClockFormat): CartesianMarker {
    val valueFormatter = remember(clockFormat) {
        DefaultCartesianMarker.ValueFormatter { context, targets ->
            val pattern = DecimalFormat("#.##;-#.##")
            val seriesNames = context.model.extraStore.getOrNull(seriesNamesKey).orEmpty()
            val timestamp = targets.firstOrNull()?.x ?: return@ValueFormatter ""
            val time = clockFormat.format(timestamp.roundToLong())
            val points = targets
                .filterIsInstance<LineCartesianLayerMarkerTarget>()
                .flatMap { it.points }

            buildAnnotatedString {
                if (points.size > ONE_LINE_POINT_LIMIT) {
                    append(time)
                    append(" ")
                    points.forEachIndexed { index, point ->
                        if (index > 0) {
                            append("\n")
                        }
                        appendPointLabel(point, seriesNames, pattern)
                    }
                } else {
                    append(time)
                    append(if (points.size > 1) " (" else " ")
                    points.forEachIndexed { index, point ->
                        if (index > 0) {
                            append(" : ")
                        }
                        appendPointLabel(point, seriesNames, pattern)
                    }
                    if (points.size > 1) {
                        append(")")
                    }
                }
            }
        }
    }
    val labelBackground = rememberShapeComponent(
        fill = Fill(MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(LABEL_CORNER_PERCENT)
    )
    val indicatorHoleFill = Fill(MaterialTheme.colorScheme.surface)
    val indicator: (Color) -> LayeredComponent = remember(indicatorHoleFill) {
        fun(color: Color): LayeredComponent =
            LayeredComponent(
                back = ShapeComponent(
                    fill = Fill(color.copy(alpha = INDICATOR_GLOW_ALPHA)),
                    shape = CircleShape
                ),
                front = LayeredComponent(
                    back = ShapeComponent(
                        fill = Fill(color.copy(alpha = INDICATOR_OUTER_ALPHA)),
                        shape = CircleShape
                    ),
                    front = ShapeComponent(
                        fill = indicatorHoleFill,
                        shape = CircleShape,
                        strokeFill = Fill(color),
                        strokeThickness = INDICATOR_STROKE_THICKNESS
                    ),
                    padding = Insets(INDICATOR_RING_PADDING)
                ),
                padding = Insets(INDICATOR_GLOW_PADDING)
            )
    }

    val label = rememberTextComponent(
        MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontFamily = FontFamily.Monospace
        ),
        lineCount = LABEL_LINE_COUNT,
        padding = Insets(LABEL_HORIZONTAL_PADDING, LABEL_VERTICAL_PADDING),
        background = labelBackground
    )
    val guideline = rememberLineComponent(
        fill = Fill(MaterialTheme.colorScheme.onSurface.copy(alpha = GUIDELINE_ALPHA)),
        thickness = GUIDELINE_THICKNESS,
        shape = DashedShape(
            dashLength = GUIDELINE_DASH_LENGTH,
            gapLength = GUIDELINE_GAP_LENGTH,
            fitStrategy = DashedShape.FitStrategy.Fixed
        )
    )

    return remember(label, valueFormatter, indicator, guideline) {
        TopOverlayCartesianMarker(
            DefaultCartesianMarker(
                label = label,
                valueFormatter = valueFormatter,
                labelPosition = DefaultCartesianMarker.LabelPosition.Top,
                indicator = indicator,
                indicatorSize = INDICATOR_SIZE,
                guideline = guideline
            )
        )
    }
}

private class TopOverlayCartesianMarker(
    private val marker: DefaultCartesianMarker
) : CartesianMarker {
    override fun drawUnderLayers(
        context: CartesianDrawingContext,
        targets: List<CartesianMarker.Target>
    ) {
        marker.drawUnderLayers(context, targets)
    }

    override fun drawOverLayers(
        context: CartesianDrawingContext,
        targets: List<CartesianMarker.Target>
    ) {
        marker.drawOverLayers(context, targets)
    }

    override fun updateLayerMargins(
        context: CartesianMeasuringContext,
        layerMargins: CartesianLayerMargins,
        layerDimensions: CartesianLayerDimensions,
        model: CartesianChartModel
    ) = Unit
}

private fun AnnotatedString.Builder.appendPointLabel(
    point: LineCartesianLayerMarkerTarget.Point,
    seriesNames: List<String>,
    pattern: DecimalFormat
) {
    withStyle(SpanStyle(color = point.color)) {
        append(pattern.format(point.entry.y))
        val label = seriesNames.getOrNull(point.entry.seriesIndex)
        if (label != null) {
            append(" ")
            append(label)
        }
    }
}

private const val ONE_LINE_POINT_LIMIT = 2
private const val LABEL_LINE_COUNT = 3
private const val LABEL_CORNER_PERCENT = 50
private const val GUIDELINE_ALPHA = .2f
private const val INDICATOR_GLOW_ALPHA = .18f
private const val INDICATOR_OUTER_ALPHA = .3f
private val LABEL_HORIZONTAL_PADDING = 12.dp
private val LABEL_VERTICAL_PADDING = 8.dp
private val GUIDELINE_THICKNESS = 2.dp
private val GUIDELINE_DASH_LENGTH = 6.dp
private val GUIDELINE_GAP_LENGTH = 5.dp
private val INDICATOR_SIZE = 36.dp
private val INDICATOR_GLOW_PADDING = 5.dp
private val INDICATOR_RING_PADDING = 5.dp
private val INDICATOR_STROKE_THICKNESS = 4.dp
