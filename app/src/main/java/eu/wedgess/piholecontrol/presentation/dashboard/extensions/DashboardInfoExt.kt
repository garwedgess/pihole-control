package eu.wedgess.piholecontrol.presentation.dashboard.extensions

import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.DashboardInfoEntity
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.presentation.compose.RefreshStatus
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.compose.toUIResult
import eu.wedgess.piholecontrol.presentation.dashboard.DashboardContract
import eu.wedgess.piholecontrol.presentation.dashboard.model.LineChartInfo
import eu.wedgess.piholecontrol.presentation.dashboard.model.OverTimeLineChartInfo
import eu.wedgess.piholecontrol.utils.UiText

/** The screen appears when every part has its first answer, and is as old as its oldest part. */
fun DashboardInfoEntity.toUIResult(onRetry: () -> Unit): UIResult<DashboardContract.UiState> {
    val parts = listOf(summary, queriesOverTime, clientQueriesOverTime)
    val oldestUpdate = parts.mapNotNull { it.lastSuccess?.freshness }.minByOrNull { it.lastSuccessfulRefresh }
    return when {
        parts.any { it.isWaitingForFirstAnswer } -> UIResult.Loading(ResultType.Loading.WithTitle())

        oldestUpdate == null -> summary.toUIResult(UiText.StringResource(R.string.dashboard_error_title), onRetry) {
            UIResult.Loaded(toUiState())
        }

        else -> UIResult.Loaded(
            data = toUiState(),
            refreshStatus = RefreshStatus(
                freshness = oldestUpdate,
                hasFailed = parts.any { it.failure != null },
                isRetrying = parts.any { it.isRetrying },
                onRetry = onRetry
            )
        )
    }
}

private val Refreshed<*>.isWaitingForFirstAnswer get() = lastSuccess == null && failure == null

private fun DashboardInfoEntity.toUiState() = DashboardContract.UiState(
    summary = summary.lastSuccess?.value,
    overtimeLineChart = queriesOverTime.lastSuccess?.value?.let {
        OverTimeLineChartInfo(
            permittedChartInfo = LineChartInfo.PermittedQueriesOverLineChart(it.permitted),
            blockedChartInfo = LineChartInfo.BlockedQueriesOverLineChart(it.blocked)
        )
    },
    clientQueriesOverTime = clientQueriesOverTime.lastSuccess?.value?.map { LineChartInfo.ClientsOverLineChart(it) }
)
