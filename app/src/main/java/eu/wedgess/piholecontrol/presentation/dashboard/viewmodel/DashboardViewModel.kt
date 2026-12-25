package eu.wedgess.piholecontrol.presentation.dashboard.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.dashboard.FetchDashboardInfoUseCase
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.compose.stateOfSelectedPiHole
import eu.wedgess.piholecontrol.presentation.dashboard.extensions.toUIResult
import kotlinx.coroutines.flow.map
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    fetchDashboardInfoUseCase: FetchDashboardInfoUseCase,
    observeActiveUserUseCase: ObserveActiveUserUseCase
) : ViewModel() {

    val uiResult = fetchDashboardInfoUseCase()
        .map { it.toUIResult(onRetry = fetchDashboardInfoUseCase::retry) }
        .stateOfSelectedPiHole(
            viewModelScope,
            observeActiveUserUseCase(),
            UIResult.Loading(ResultType.Loading.WithTitle())
        )
}
