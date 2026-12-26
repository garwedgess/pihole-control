package eu.wedgess.piholecontrol.presentation.dashboard.view.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import eu.wedgess.piholecontrol.domain.model.OverTimeEntity
import eu.wedgess.piholecontrol.presentation.compose.ThemePreview
import eu.wedgess.piholecontrol.presentation.dashboard.model.ChartTimeline
import eu.wedgess.piholecontrol.presentation.dashboard.model.LineChartInfo
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import eu.wedgess.piholecontrol.utils.rememberClockFormat
import eu.wedgess.piholecontrol.utils.vico.rememberMarker
import eu.wedgess.piholecontrol.utils.vico.seriesNamesKey
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun LineChart(
    data: Iterable<LineChartInfo>,
    modifier: Modifier = Modifier
) {
    // Vico rejects empty series, which a Pi-hole without any recent queries returns
    val series = remember(data) { data.filter { it.samples.isNotEmpty() } }
    val samples = remember(series) { series.map { it.samples } }
    val timeline = remember(samples) { ChartTimeline.of(samples.firstOrNull().orEmpty()) }
    val colors = series.map { it.color() }
    val names = series.map { it.title.asString() }
    val clockFormat = rememberClockFormat()

    val chartModelProducer = remember { CartesianChartModelProducer() }

    LaunchedEffect(samples, timeline, names) {
        chartModelProducer.runTransaction {
            if (samples.isNotEmpty()) {
                lineModel {
                    samples.forEach { ofOneSeries ->
                        series(
                            x = ofOneSeries.map { it.timestamp },
                            y = ofOneSeries.map { it.hits }
                        )
                    }
                }
            }
            extras {
                it[timelineKey] = timeline
                it[seriesNamesKey] = names
            }
        }
    }

    ProvideVicoTheme(rememberM3VicoTheme(lineCartesianLayerColors = colors)) {
        CartesianChartHost(
            modifier = modifier,
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    lineProvider = LineCartesianLayer.LineProvider.series(
                        colors.map { color ->
                            LineCartesianLayer.rememberLine(
                                fill = LineCartesianLayer.LineFill.single(Fill(color)),
                                areaFill = LineCartesianLayer.AreaFill.single(
                                    Fill(
                                        Brush.verticalGradient(
                                            listOf(
                                                color.copy(alpha = 0.9f),
                                                color.copy(alpha = 0.5f),
                                                color.copy(alpha = 0.2f)
                                            )
                                        )
                                    )
                                )
                            )
                        }
                    )
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    tick = null,
                    itemPlacer = remember {
                        HorizontalAxis.ItemPlacer.aligned(
                            spacing = { it[timelineKey].stepsBetweenLabels(HORIZONTAL_AXIS_LABEL_COUNT) },
                            addExtremeLabelPadding = false
                        )
                    },
                    guideline = null,
                    valueFormatter = remember(clockFormat) {
                        CartesianValueFormatter { _, timestamp, _ -> clockFormat.format(timestamp.roundToLong()) }
                    }
                ),
                startAxis = VerticalAxis.rememberStart(
                    itemPlacer = remember { VerticalAxis.ItemPlacer.count({ VERTICAL_AXIS_LABEL_COUNT }) },
                    tick = null,
                    guideline = null,
                    horizontalLabelPosition = VerticalAxis.HorizontalLabelPosition.Inside,
                    valueFormatter = remember {
                        CartesianValueFormatter { _, value, _ -> value.roundToInt().toString() }
                    }
                ),
                marker = rememberMarker(clockFormat),
                getXStep = { model, _, _ -> model.extraStore[timelineKey].stepSeconds.toDouble() }
            ),
            modelProducer = chartModelProducer,
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
            animateIn = false
        )
    }
}

/** Changes together with the samples that it describes. */
private val timelineKey = ExtraStore.Key<ChartTimeline>()
private const val HORIZONTAL_AXIS_LABEL_COUNT = 6
private const val VERTICAL_AXIS_LABEL_COUNT = 5

@ThemePreview
@Composable
private fun LineChartPreview() {
    PiHoleControlTheme {
        Surface {
            LineChart(
                modifier = Modifier.fillMaxSize(),
                data = listOf(
                    LineChartInfo.PermittedQueriesOverLineChart(
                        entity = listOf(
                            OverTimeEntity(1525546500, 84),
                            OverTimeEntity(1525547100, 154),
                            OverTimeEntity(1525547700, 50)
                        )
                    ),
                    LineChartInfo.BlockedQueriesOverLineChart(
                        entity = listOf(
                            OverTimeEntity(1525546500, 30),
                            OverTimeEntity(1525547100, 64),
                            OverTimeEntity(1525547700, 10)
                        )
                    )
                )
            )
        }
    }
}
