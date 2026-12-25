package eu.wedgess.piholecontrol.presentation.statistics.common.components.donutchart.model

import eu.wedgess.piholecontrol.presentation.common.model.LegendData
import java.text.DecimalFormat

/** The legend of a donut chart, in the order of its slices. */
fun List<DonutChartData>.toLegend(selectedIndex: Int): List<LegendData> {
    val percentageFormat = DecimalFormat("#.#")
    return mapIndexed { index, slice ->
        LegendData(
            title = slice.title,
            subTitle = "${percentageFormat.format(slice.percentage)}%",
            isSelected = selectedIndex == index
        )
    }
}
