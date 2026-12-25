package eu.wedgess.piholecontrol.presentation.statistics.tabs.upstreams.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.usecases.statistics.FetchUpstreamDestinationsUseCase
import eu.wedgess.piholecontrol.presentation.base.EventDrivenViewModel
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.compose.toUIResult
import eu.wedgess.piholecontrol.presentation.statistics.common.components.donutchart.model.DonutChartDataCollection
import eu.wedgess.piholecontrol.presentation.statistics.common.components.donutchart.model.UpstreamDestinationsChartData
import eu.wedgess.piholecontrol.presentation.statistics.common.components.donutchart.model.toLegend
import eu.wedgess.piholecontrol.presentation.statistics.tabs.upstreams.UpstreamDestinationsContract
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class UpstreamDestinationsViewModel @Inject constructor(
    fetchUpstreamDestinationsUseCase: FetchUpstreamDestinationsUseCase
) : EventDrivenViewModel<UpstreamDestinationsContract.Event>, ViewModel() {

    private val selectedIndexFlow = MutableStateFlow(-1)

    val uiResult =
        fetchUpstreamDestinationsUseCase().combine(selectedIndexFlow) { destinations, selectedIndex ->
            destinations.toUIResult(
                errorTitle = UiText.StringResource(R.string.upstream_destinations_error),
                onRetry = fetchUpstreamDestinationsUseCase::retry
            ) { slices ->
                val chartData = slices.map { UpstreamDestinationsChartData(it.destination, it.percentage) }
                UIResult.Loaded(
                    UpstreamDestinationsContract.UiState(
                        donutChartDataCollection = DonutChartDataCollection(chartData),
                        legendData = chartData.toLegend(selectedIndex)
                    )
                )
            }
        }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                UIResult.Loading(ResultType.Loading.WithTitle())
            )

    override fun onEvent(event: UpstreamDestinationsContract.Event) {
        when (event) {
            is UpstreamDestinationsContract.Event.OnLegendItemSelected -> selectedIndexFlow.update {
                event.index
            }
        }
    }
}
