package eu.wedgess.piholecontrol.presentation.dashboard.viewmodel

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.MainDispatcherRule
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.DashboardInfoEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.domain.model.RefreshFailure
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.dashboard.FetchDashboardInfoUseCase
import eu.wedgess.piholecontrol.fakes.notRefreshed
import eu.wedgess.piholecontrol.fakes.refreshed
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.dashboard.DashboardContract
import eu.wedgess.piholecontrol.utils.UiText
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration.Companion.minutes

class DashboardViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val nothingYet = DashboardInfoEntity(Refreshed(), Refreshed(), Refreshed())
    private val everything = DashboardInfoEntity(
        summary = refreshed(mockk(relaxed = true)),
        queriesOverTime = refreshed(mockk(relaxed = true)),
        clientQueriesOverTime = refreshed(listOf(mockk(relaxed = true)))
    )
    private val info = MutableStateFlow(nothingYet)
    private val fetchDashboardInfoUseCase = mockk<FetchDashboardInfoUseCase>(relaxed = true) {
        every { this@mockk() } returns info
    }
    private val selected = MutableStateFlow(Result.success(ConnectionEntity.default))
    private val observeSelected = mockk<ObserveActiveUserUseCase> { every { this@mockk() } returns selected }
    private val viewModel by lazy { DashboardViewModel(fetchDashboardInfoUseCase, observeSelected) }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun dashboardTest(test: suspend TestScope.() -> Unit) = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiResult.collect {} }
        test()
    }

    private val loaded get() = viewModel.uiResult.value as UIResult.Loaded<DashboardContract.UiState>

    @Test
    fun `loading until every part has an answer`() = dashboardTest {
        assertThat(viewModel.uiResult.value).isInstanceOf(UIResult.Loading::class.java)

        info.value = everything.copy(queriesOverTime = Refreshed())
        assertThat(viewModel.uiResult.value).isInstanceOf(UIResult.Loading::class.java)

        info.value = everything
        assertThat(loaded.data.summary).isNotNull()
        assertThat(loaded.data.overtimeLineChart).isNotNull()
        assertThat(loaded.data.clientQueriesOverTime).hasSize(1)
        assertThat(loaded.refreshStatus?.hasFailed).isFalse()
    }

    @Test
    fun `when nothing could be read the reason is given, and retry reads everything`() = dashboardTest {
        val unreachable = notRefreshed(PiHoleRequestException.Unreachable(IOException()))
        info.value = DashboardInfoEntity(unreachable, unreachable, unreachable)

        val error = (viewModel.uiResult.value as UIResult.Error).errorType
            as ResultType.Error.WithTitleAndSubTitleAndRetry
        assertThat(error.title).isEqualTo(UiText.StringResource(R.string.dashboard_error_title))
        assertThat(error.subTitle).isEqualTo(UiText.StringResource(R.string.refresh_failure_unreachable))
        error.onRetry()
        verify(exactly = 1) { fetchDashboardInfoUseCase.retry() }
    }

    @Test
    fun `a part that was never read is missing, and the others are shown`() = dashboardTest {
        info.value = everything.copy(queriesOverTime = notRefreshed())

        assertThat(loaded.data.summary).isNotNull()
        assertThat(loaded.data.overtimeLineChart).isNull()
        assertThat(loaded.refreshStatus?.hasFailed).isTrue()
    }

    @Test
    fun `after a failure everything stays, as old as its oldest part`() = dashboardTest {
        val oldQueries = refreshed(everything.queriesOverTime.lastSuccess!!.value, age = 7.minutes)
        info.value = everything.copy(
            queriesOverTime = oldQueries.copy(failure = RefreshFailure(RefreshFailure.Reason.TimedOut))
        )

        assertThat(loaded.data.overtimeLineChart).isNotNull()
        assertThat(loaded.refreshStatus?.freshness).isEqualTo(oldQueries.lastSuccess?.freshness)
        assertThat(loaded.refreshStatus?.hasFailed).isTrue()

        info.update { it.copy(queriesOverTime = everything.queriesOverTime) }
        assertThat(loaded.refreshStatus?.hasFailed).isFalse()
    }
}
