package eu.wedgess.piholecontrol.presentation.dashboard

import eu.wedgess.piholecontrol.domain.model.SummaryEntity
import eu.wedgess.piholecontrol.presentation.dashboard.model.LineChartInfo
import eu.wedgess.piholecontrol.presentation.dashboard.model.OverTimeLineChartInfo

interface DashboardContract {

    /** A part is null when it was never loaded and the last attempt failed. */
    data class UiState(
        val summary: SummaryEntity?,
        val overtimeLineChart: OverTimeLineChartInfo?,
        val clientQueriesOverTime: List<LineChartInfo.ClientsOverLineChart>?
    )
}
