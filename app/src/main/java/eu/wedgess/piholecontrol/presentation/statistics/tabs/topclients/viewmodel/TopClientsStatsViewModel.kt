package eu.wedgess.piholecontrol.presentation.statistics.tabs.topclients.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.usecases.statistics.FetchTopClientsUseCase
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.compose.toUIResult
import eu.wedgess.piholecontrol.presentation.statistics.tabs.topclients.TopClientStatsContract
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class TopClientsStatsViewModel @Inject constructor(
    fetchTopClientsUseCase: FetchTopClientsUseCase
) : ViewModel() {

    val uiResult = fetchTopClientsUseCase()
        .map { topList ->
            topList.toUIResult(
                errorTitle = UiText.StringResource(R.string.top_clients_error),
                onRetry = fetchTopClientsUseCase::retry
            ) { UIResult.Loaded(TopClientStatsContract.UiState(topQueries = it)) }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            UIResult.Loading(ResultType.Loading.WithTitle())
        )
}
