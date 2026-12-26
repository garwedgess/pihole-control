package eu.wedgess.piholecontrol.presentation.statistics.tabs.querytypes.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.statistics.FetchQueryTypesUseCase
import eu.wedgess.piholecontrol.presentation.base.EventDrivenViewModel
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.compose.stateOfSelectedPiHole
import eu.wedgess.piholecontrol.presentation.compose.toUIResult
import eu.wedgess.piholecontrol.presentation.statistics.common.components.donutchart.model.DonutChartDataCollection
import eu.wedgess.piholecontrol.presentation.statistics.common.components.donutchart.model.QueryTypeChartData
import eu.wedgess.piholecontrol.presentation.statistics.common.components.donutchart.model.toLegend
import eu.wedgess.piholecontrol.presentation.statistics.tabs.querytypes.QueryTypesContract
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class QueryTypesViewModel @Inject constructor(
    fetchQueryTypesUseCase: FetchQueryTypesUseCase,
    observeActiveUserUseCase: ObserveActiveUserUseCase
) : EventDrivenViewModel<QueryTypesContract.Event>, ViewModel() {

    private val selectedIndexFlow = MutableStateFlow(-1)

    val uiResult =
        fetchQueryTypesUseCase().combine(selectedIndexFlow) { queryTypes, selectedIndex ->
            queryTypes.toUIResult(
                errorTitle = UiText.StringResource(R.string.query_types_error),
                onRetry = fetchQueryTypesUseCase::retry
            ) { slices ->
                val chartData = slices.map { QueryTypeChartData(it.type, it.percentage) }
                UIResult.Loaded(
                    QueryTypesContract.UiState(
                        donutChartDataCollection = DonutChartDataCollection(chartData),
                        legendData = chartData.toLegend(selectedIndex)
                    )
                )
            }
        }
            .stateOfSelectedPiHole(
                viewModelScope,
                observeActiveUserUseCase(),
                UIResult.Loading(ResultType.Loading.WithTitle())
            )

    override fun onEvent(event: QueryTypesContract.Event) {
        when (event) {
            is QueryTypesContract.Event.OnLegendItemSelected -> selectedIndexFlow.update {
                event.index
            }
        }
    }
}
