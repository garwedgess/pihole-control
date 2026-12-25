package eu.wedgess.piholecontrol.presentation.dashboard.model

data class OverTimeLineChartInfo(
    val permittedChartInfo: LineChartInfo.PermittedQueriesOverLineChart,
    val blockedChartInfo: LineChartInfo.BlockedQueriesOverLineChart
)
