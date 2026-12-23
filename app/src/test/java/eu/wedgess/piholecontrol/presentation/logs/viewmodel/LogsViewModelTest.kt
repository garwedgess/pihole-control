package eu.wedgess.piholecontrol.presentation.logs.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.MainDispatcherRule
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.LogFilterSuggestionsEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleLogsEntity
import eu.wedgess.piholecontrol.domain.model.RefreshMode
import eu.wedgess.piholecontrol.domain.usecases.filters.AddRuleForQueryUseCase
import eu.wedgess.piholecontrol.domain.usecases.logs.FetchLogFilterSuggestionsUseCase
import eu.wedgess.piholecontrol.domain.usecases.logs.FetchLogsUseCase
import eu.wedgess.piholecontrol.initThreeTen
import eu.wedgess.piholecontrol.presentation.compose.ResultType
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.logs.LogsContract
import eu.wedgess.piholecontrol.presentation.logs.extensions.toInfo
import eu.wedgess.piholecontrol.presentation.logs.model.LogEntryInfo
import eu.wedgess.piholecontrol.presentation.logs.model.LogEntryStatus
import eu.wedgess.piholecontrol.presentation.logs.model.LogSorting
import eu.wedgess.piholecontrol.presentation.logs.model.LogsDialogType
import eu.wedgess.piholecontrol.presentation.logs.model.PickerType
import eu.wedgess.piholecontrol.utils.UiText
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.RelaxedMockK
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.threeten.bp.LocalDate
import org.threeten.bp.LocalDateTime

@ExperimentalCoroutinesApi
class LogsViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @RelaxedMockK
    private lateinit var fetchLogsUseCase: FetchLogsUseCase

    @RelaxedMockK
    private lateinit var fetchLogFilterSuggestionsUseCase: FetchLogFilterSuggestionsUseCase

    @RelaxedMockK
    private lateinit var addRuleForQueryUseCase: AddRuleForQueryUseCase

    private lateinit var viewModel: LogsViewModel
    private val log = LogEntryInfo(
        connection = ConnectionEntity.default,
        timestamp = 1672531200,
        client = "192.168.1.1",
        domain = "test.com",
        time = "23:53:25",
        replyTime = 1.0,
        queryType = PiHoleLogsEntity.LogEntryQueryTypeEntity.A,
        id = 1,
        status = PiHoleLogsEntity.LogEntryStatusEntity.CACHE,
        dnssec = PiHoleLogsEntity.LogEntryDnssecEntity.UNKNOWN,
        replyType = PiHoleLogsEntity.LogEntryReplyTypeEntity.DOMAIN,
        listId = null,
        edeCode = -1,
        edeText = null,
        cname = null
    )

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        initThreeTen()
    }

    @Test
    fun `WHEN viewmodel is initialized THEN uiResult should emit Loading state initially`() =
        runTest {
            // When
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // Then
            viewModel.uiResult.test {
                val result = awaitItem()
                assertThat(result).isInstanceOf(UIResult.Loading::class.java)
                assertThat((result as UIResult.Loading).loadingType)
                    .isEqualTo(ResultType.Loading.WithTitle())
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN usecase returns success WHEN viewmodel is initialized THEN uiResult should emit Loaded state`() =
        runTest {
            // Given
            val logs = listOf(
                PiHoleLogsEntity(
                    connection = ConnectionEntity.default,
                    timestamp = 1672531200,
                    client = "192.168.1.1",
                    domain = "test.com",
                    time = "23:53:25",
                    replyTime = 1.0,
                    queryType = PiHoleLogsEntity.LogEntryQueryTypeEntity.AAAA,
                    id = 1,
                    status = PiHoleLogsEntity.LogEntryStatusEntity.CACHE,
                    dnssec = PiHoleLogsEntity.LogEntryDnssecEntity.UNKNOWN,
                    replyType = PiHoleLogsEntity.LogEntryReplyTypeEntity.DOMAIN,
                    listId = null,
                    edeCode = -1,
                    edeText = null,
                    cname = null
                )
            )
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(logs))
            coEvery { fetchLogFilterSuggestionsUseCase() } returns mockk(relaxed = true)

            // When
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // Then
            viewModel.uiResult.test {
                val loadedResult = awaitItem()
                assertThat(loadedResult).isInstanceOf(UIResult.Loaded::class.java)
                assertThat((loadedResult as UIResult.Loaded).data.logs)
                    .isEqualTo(logs.map { it.toInfo() })
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN usecase returns failure WHEN viewmodel is initialized THEN uiResult should emit Error state`() =
        runTest {
            // Given
            val exception = Exception("Test Exception")
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.failure(exception))

            // When
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // Then
            viewModel.uiResult.test {
                val errorResult = awaitItem()
                assertThat(errorResult).isInstanceOf(UIResult.Error::class.java)
                assertThat((errorResult as UIResult.Error).errorType)
                    .isInstanceOf(ResultType.Error.WithTitleAndSubTitleAndRetry::class.java)
                assertThat((errorResult.errorType as ResultType.Error.WithTitleAndSubTitleAndRetry).title)
                    .isEqualTo(UiText.DynamicString("Failed to fetch logs"))
                assertThat((errorResult.errorType as ResultType.Error.WithTitleAndSubTitleAndRetry).subTitle)
                    .isEqualTo(UiText.DynamicString(exception.message ?: "Unknown error"))
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN usecase returns empty list WHEN viewmodel is initialized THEN uiResult should emit Empty state`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(emptyList()))

            // When
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // Then
            viewModel.uiResult.test {
                val emptyResult = awaitItem()
                assertThat(emptyResult).isInstanceOf(UIResult.Empty::class.java)
                assertThat((emptyResult as UIResult.Empty).emptyType)
                    .isInstanceOf(ResultType.Empty.WithTitle::class.java)
                assertThat((emptyResult.emptyType as ResultType.Empty.WithTitle).title).isEqualTo(
                    UiText.StringResource(R.string.logs_msg_empty)
                )
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN AddToAllowList event is received THEN addRuleForQueryUseCase should be called with correct parameters`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(emptyList()))
            coEvery {
                addRuleForQueryUseCase(log.connection, log.domain, FilterRuleTypeEntity.ALLOW)
            } returns Result.success(Unit)
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // When
            viewModel.onEvent(LogsContract.Event.AddToAllowList(log))
            advanceUntilIdle()

            // Then
            coVerify { addRuleForQueryUseCase(log.connection, log.domain, FilterRuleTypeEntity.ALLOW) }
        }

    @Test
    fun `WHEN AddToBlockList event is received THEN addRuleForQueryUseCase should be called with correct parameters`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(emptyList()))
            coEvery {
                addRuleForQueryUseCase(log.connection, log.domain, FilterRuleTypeEntity.DENY)
            } returns Result.success(Unit)
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // When
            viewModel.onEvent(LogsContract.Event.AddToBlockList(log))
            advanceUntilIdle()

            // Then
            coVerify { addRuleForQueryUseCase(log.connection, log.domain, FilterRuleTypeEntity.DENY) }
        }

    @Test
    fun `WHEN OnLogSelected event is received THEN uiState should be updated with ShowDetailsDialog`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // When
            viewModel.onEvent(LogsContract.Event.OnLogSelected(log))
            advanceUntilIdle()

            // Then
            // Then
            viewModel.uiResult.test {
                val loadedResult = awaitItem()
                assertThat(loadedResult).isInstanceOf(UIResult.Loaded::class.java)
                assertThat((loadedResult as UIResult.Loaded).data.dialogType)
                    .isEqualTo(LogsDialogType.ShowDetailsDialog(log))
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnDateConfirmed event is received THEN uiState should be updated with ShowTimePickerDialog`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))
            val date = LocalDate.now()
            val type = PickerType.FromTime
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // When
            viewModel.onEvent(LogsContract.Event.OnDateConfirmed(type, date))
            advanceUntilIdle()

            // Then
            viewModel.uiResult.test {
                val loadedResult = awaitItem()
                assertThat(loadedResult).isInstanceOf(UIResult.Loaded::class.java)
                assertThat((loadedResult as UIResult.Loaded).data.dialogType).isEqualTo(
                    LogsDialogType.ShowTimePickerDialog(
                        type,
                        date
                    )
                )
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnShowDatePicker event is received THEN uiState should be updated with ShowDatePickerDialog`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))
            val type = PickerType.FromTime
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // When
            viewModel.onEvent(LogsContract.Event.OnShowDatePicker(type))
            advanceUntilIdle()

            // Then
            viewModel.uiResult.test {
                val loadedResult = awaitItem()
                assertThat(loadedResult).isInstanceOf(UIResult.Loaded::class.java)
                assertThat((loadedResult as UIResult.Loaded).data.dialogType).isEqualTo(
                    LogsDialogType.ShowDatePickerDialog(
                        type
                    )
                )
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnTimeConfirmed THEN uiState should be updated and bottomSheetUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))
            val time = LocalDateTime.now()
            val type = PickerType.FromTime
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // When
            viewModel.onEvent(LogsContract.Event.OnTimeConfirmed(type, time))
            advanceUntilIdle()

            // Then
            viewModel.uiResult.test {
                val loadedResult = awaitItem()
                assertThat(loadedResult).isInstanceOf(UIResult.Loaded::class.java)
                assertThat((loadedResult as UIResult.Loaded).data.dialogType)
                    .isEqualTo(LogsDialogType.None)
                cancelAndConsumeRemainingEvents()
            }
            viewModel.bottomSheetUiState.test {
                val bottomSheetUiState = awaitItem()
                assertThat(bottomSheetUiState.filterFromTime).isNotNull()
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnSortTypeSelected event is received THEN uiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))
            val sorting = LogSorting.DATE_ASC
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // When
            viewModel.onEvent(LogsContract.Event.OnSortTypeSelected(sorting))
            advanceUntilIdle()

            // Then
            viewModel.uiResult.test {
                val loadedResult = awaitItem()
                assertThat(loadedResult).isInstanceOf(UIResult.Loaded::class.java)
                assertThat((loadedResult as UIResult.Loaded).data.sorting).isEqualTo(sorting)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnClearSearchQuery event is received THEN uiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )
            val query = "test"

            val emittedStates = mutableListOf<LogsContract.SearchUiState>()
            val job = backgroundScope.launch {
                viewModel.searchUiState.collect { emittedStates.add(it) }
            }

            // When
            viewModel.onEvent(LogsContract.Event.OnSearchQueryChanged(query))
            runCurrent()
            viewModel.onEvent(LogsContract.Event.OnClearSearchQuery(query))
            runCurrent()
            job.cancel()

            assertThat(emittedStates[0].searchQuery).isEqualTo(query)
            assertThat(emittedStates[1].searchQuery).isEqualTo("")
        }

    @Test
    fun `WHEN OnClearSearchQuery event is received and query is empty THEN uiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )
            val query = ""

            val emittedStates = mutableListOf<LogsContract.SearchUiState>()
            val job = backgroundScope.launch {
                viewModel.searchUiState.collect { emittedStates.add(it) }
            }

            // When
            viewModel.onEvent(LogsContract.Event.OnSearchQueryChanged(query))
            runCurrent()
            viewModel.onEvent(LogsContract.Event.OnClearSearchQuery(query))
            runCurrent()
            job.cancel()

            assertThat(emittedStates[0].searchQuery).isEqualTo(query)
            assertThat(emittedStates[0].showSearchView).isFalse()
        }

    @Test
    fun `WHEN OnSearchExpandedChanged event is received THEN uiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )
            val expanded = true

            val emittedStates = mutableListOf<LogsContract.SearchUiState>()
            val job = backgroundScope.launch {
                viewModel.searchUiState.collect { emittedStates.add(it) }
            }

            // When
            viewModel.onEvent(LogsContract.Event.OnSearchExpandedChanged(expanded))
            runCurrent()
            viewModel.onEvent(LogsContract.Event.OnSearchExpandedChanged(!expanded))
            runCurrent()
            job.cancel()

            // Then
            assertThat(emittedStates).hasSize(2)
            assertThat(emittedStates.first().showSearchView).isTrue()
            assertThat(emittedStates.last().showSearchView).isFalse()
        }

    @Test
    fun `WHEN OnFromTimeCleared event is received THEN bottomSheetUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )
            viewModel.onEvent(
                LogsContract.Event.OnTimeConfirmed(
                    PickerType.FromTime,
                    LocalDateTime.now()
                )
            )
            advanceUntilIdle()

            // When
            viewModel.onEvent(LogsContract.Event.OnFromTimeCleared)
            advanceUntilIdle()

            // Then
            viewModel.bottomSheetUiState.test {
                val bottomSheetUiState = awaitItem()
                assertThat(bottomSheetUiState.filterFromTime).isNull()
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnToTimeCleared event is received THEN bottomSheetUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )
            viewModel.onEvent(
                LogsContract.Event.OnTimeConfirmed(
                    PickerType.ToTime,
                    LocalDateTime.now()
                )
            )
            advanceUntilIdle()

            // When
            viewModel.onEvent(LogsContract.Event.OnToTimeCleared)
            advanceUntilIdle()

            // Then
            viewModel.bottomSheetUiState.test {
                val bottomSheetUiState = awaitItem()
                assertThat(bottomSheetUiState.filterToTime).isNull()
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnShowSearchView event is received THEN searchUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // When
            viewModel.onEvent(LogsContract.Event.OnShowSearchView)
            advanceUntilIdle()

            // Then
            viewModel.uiResult.test {
                val loadedResult = awaitItem()
                assertThat(loadedResult).isInstanceOf(UIResult.Loaded::class.java)
                assertThat(viewModel.searchUiState.value.showSearchView).isTrue()
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnSearchQueryChanged event is received THEN uiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))
            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )
            val query = "test"

            // When
            viewModel.onEvent(LogsContract.Event.OnSearchQueryChanged(query))
            advanceUntilIdle()

            // Then
            viewModel.uiResult.test {
                val loadedResult = awaitItem()
                assertThat(loadedResult).isInstanceOf(UIResult.Loaded::class.java)
                assertThat(viewModel.searchUiState.value.searchQuery).isEqualTo(query)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnLiveLoggingChanged event is received THEN uiState should be updated and refresh mode should be set`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))

            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            val isLive = true

            // When
            viewModel.onEvent(LogsContract.Event.OnLiveLoggingChanged(isLive))
            advanceUntilIdle()

            // Then
            viewModel.uiResult.test {
                val loadedResult = awaitItem()
                assertThat(loadedResult).isInstanceOf(UIResult.Loaded::class.java)
                assertThat((loadedResult as UIResult.Loaded).data.liveLogging).isEqualTo(isLive)
                cancelAndConsumeRemainingEvents()
            }

            coVerify { fetchLogsUseCase.setRefreshMode(RefreshMode.Automatic(1_000)) }
            coVerify { fetchLogsUseCase.refresh() }
        }

    @Test
    fun `WHEN OnLiveLoggingChanged event is received with false THEN refresh mode should be set to null`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))

            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            val isLive = false

            // When
            viewModel.onEvent(LogsContract.Event.OnLiveLoggingChanged(isLive))
            advanceUntilIdle()

            // Then
            viewModel.uiResult.test {
                val loadedResult = awaitItem()
                assertThat(loadedResult).isInstanceOf(UIResult.Loaded::class.java)
                assertThat((loadedResult as UIResult.Loaded).data.liveLogging).isEqualTo(isLive)
                cancelAndConsumeRemainingEvents()
            }

            coVerify { fetchLogsUseCase.setRefreshMode(RefreshMode.Automatic(null)) }
            coVerify { fetchLogsUseCase.refresh() }
        }

    @Test
    fun `WHEN OnToggleFiltersBottomSheet event is received THEN bottomSheetUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))

            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // When
            viewModel.onEvent(LogsContract.Event.OnToggleFiltersBottomSheet(true))
            advanceUntilIdle()

            // Then
            viewModel.bottomSheetUiState.test {
                val bottomSheetUiState = awaitItem()
                assertThat(bottomSheetUiState.showFilterBottomSheet).isTrue()
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnToggleAdvancedFilteringOptions event is received THEN bottomSheetUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))

            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // When
            viewModel.onEvent(LogsContract.Event.OnToggleAdvancedFilteringOptions(true))
            advanceUntilIdle()

            // Then
            viewModel.bottomSheetUiState.test {
                val bottomSheetUiState = awaitItem()
                assertThat(bottomSheetUiState.showAdvancedFiltering).isTrue()
                assertThat(bottomSheetUiState.showBasicFiltering).isFalse()
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnToggleBasicFilteringOptions event is received THEN bottomSheetUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))

            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            // When
            viewModel.onEvent(LogsContract.Event.OnToggleBasicFilteringOptions(true))
            advanceUntilIdle()

            // Then
            viewModel.bottomSheetUiState.test {
                val bottomSheetUiState = awaitItem()
                assertThat(bottomSheetUiState.showBasicFiltering).isTrue()
                assertThat(bottomSheetUiState.showAdvancedFiltering).isFalse()
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN AddToAllowList event fails THEN side effect should be emitted`() = runTest {
        // Given
        coEvery {
            fetchLogsUseCase(
                limit = any(),
                status = any(),
                query = any(),
                clientName = any(),
                clientIp = any(),
                queryType = any(),
                advancedStatus = any(),
                from = any(),
                until = any()
            )
        } returns flowOf(Result.success(emptyList()))

        val errorMessage = "Add to allow list failed"
        coEvery {
            addRuleForQueryUseCase(log.connection, log.domain, FilterRuleTypeEntity.ALLOW)
        } returns Result.failure(Exception(errorMessage))

        viewModel =
            LogsViewModel(fetchLogsUseCase, fetchLogFilterSuggestionsUseCase, addRuleForQueryUseCase)

        val sideEffects = mutableListOf<LogsContract.Effect>()
        val job = backgroundScope.launch {
            viewModel.sideEffect.collect { sideEffects.add(it) }
        }

        // When
        viewModel.onEvent(LogsContract.Event.AddToAllowList(log))
        advanceUntilIdle()
        job.cancel()

        // Then
        assertThat(sideEffects).hasSize(1)
        assertThat(sideEffects[0]).isInstanceOf(LogsContract.Effect.Snackbar.AddDomainToAllowListFailed::class.java)

        val failedEffect = sideEffects[0] as LogsContract.Effect.Snackbar.AddDomainToAllowListFailed
        assertThat(failedEffect.log).isEqualTo(log)
    }

    @Test
    fun `WHEN AddToBlockList event fails THEN side effect should be emitted`() = runTest {
        // Given
        coEvery {
            fetchLogsUseCase(
                limit = any(),
                status = any(),
                query = any(),
                clientName = any(),
                clientIp = any(),
                queryType = any(),
                advancedStatus = any(),
                from = any(),
                until = any()
            )
        } returns flowOf(Result.success(emptyList()))

        val errorMessage = "Add to block list failed"
        coEvery {
            addRuleForQueryUseCase(log.connection, log.domain, FilterRuleTypeEntity.DENY)
        } returns Result.failure(Exception(errorMessage))

        viewModel =
            LogsViewModel(fetchLogsUseCase, fetchLogFilterSuggestionsUseCase, addRuleForQueryUseCase)

        val sideEffects = mutableListOf<LogsContract.Effect>()
        val job = backgroundScope.launch {
            viewModel.sideEffect.collect { sideEffects.add(it) }
        }

        // When
        viewModel.onEvent(LogsContract.Event.AddToBlockList(log))
        advanceUntilIdle()
        job.cancel()

        // Then
        assertThat(sideEffects).hasSize(1)
        assertThat(sideEffects[0]).isInstanceOf(LogsContract.Effect.Snackbar.AddDomainToDenyListFailed::class.java)

        val failedEffect = sideEffects[0] as LogsContract.Effect.Snackbar.AddDomainToDenyListFailed
        assertThat(failedEffect.log).isEqualTo(log)
    }

    @Test
    fun `WHEN OnStatusChanged event is received THEN bottomSheetUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))

            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            val status = LogEntryStatus.BLOCKED

            // When
            viewModel.onEvent(LogsContract.Event.OnStatusChanged(status))
            advanceUntilIdle()

            // Then
            viewModel.bottomSheetUiState.test {
                val bottomSheetUiState = awaitItem()
                assertThat(bottomSheetUiState.selectedLogEntryStatus).isEqualTo(status)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnLogLimitChanged event is received THEN bottomSheetUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))

            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            val limit = 100

            // When
            viewModel.onEvent(LogsContract.Event.OnLogLimitChanged(limit))
            advanceUntilIdle()

            // Then
            viewModel.bottomSheetUiState.test {
                val bottomSheetUiState = awaitItem()
                assertThat(bottomSheetUiState.logsLimit).isEqualTo(limit)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnAdvancedStatusFilterChanged event is received THEN bottomSheetUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))

            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            val advancedStatus = "example_status"

            // When
            viewModel.onEvent(LogsContract.Event.OnAdvancedStatusFilterChanged(advancedStatus))
            advanceUntilIdle()

            // Then
            viewModel.bottomSheetUiState.test {
                val bottomSheetUiState = awaitItem()
                assertThat(bottomSheetUiState.selectedAdvancedStatus).isEqualTo(advancedStatus)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnClientIpFilterChanged event is received THEN bottomSheetUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))

            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            val clientIp = "192.168.1.1"

            // When
            viewModel.onEvent(LogsContract.Event.OnClientIpFilterChanged(clientIp))
            advanceUntilIdle()

            // Then
            viewModel.bottomSheetUiState.test {
                val bottomSheetUiState = awaitItem()
                assertThat(bottomSheetUiState.selectedClientIp).isEqualTo(clientIp)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnClientNameFilterChanged event is received THEN bottomSheetUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))

            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            val clientName = "example_client"

            // When
            viewModel.onEvent(LogsContract.Event.OnClientNameFilterChanged(clientName))
            advanceUntilIdle()

            // Then
            viewModel.bottomSheetUiState.test {
                val bottomSheetUiState = awaitItem()
                assertThat(bottomSheetUiState.selectedClientName).isEqualTo(clientName)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnQueryTypeFilterChanged event is received THEN bottomSheetUiState should be updated`() =
        runTest {
            // Given
            coEvery {
                fetchLogsUseCase(
                    limit = any(),
                    status = any(),
                    query = any(),
                    clientName = any(),
                    clientIp = any(),
                    queryType = any(),
                    advancedStatus = any(),
                    from = any(),
                    until = any()
                )
            } returns flowOf(Result.success(mockk(relaxed = true)))

            viewModel = LogsViewModel(
                fetchLogsUseCase,
                fetchLogFilterSuggestionsUseCase,
                addRuleForQueryUseCase
            )

            val queryType = "example_query_type"

            // When
            viewModel.onEvent(LogsContract.Event.OnQueryTypeFilterChanged(queryType))
            advanceUntilIdle()

            // Then
            viewModel.bottomSheetUiState.test {
                val bottomSheetUiState = awaitItem()
                assertThat(bottomSheetUiState.selectedQueryType).isEqualTo(queryType)
                cancelAndConsumeRemainingEvents()
            }
        }

    // Continuing from the previous tests...

    @Test
    fun `WHEN OnDismissDialog event is received THEN uiState should be updated`() = runTest {
        // Given
        coEvery {
            fetchLogsUseCase(
                limit = any(),
                status = any(),
                query = any(),
                clientName = any(),
                clientIp = any(),
                queryType = any(),
                advancedStatus = any(),
                from = any(),
                until = any()
            )
        } returns flowOf(Result.success(mockk(relaxed = true)))

        viewModel =
            LogsViewModel(fetchLogsUseCase, fetchLogFilterSuggestionsUseCase, addRuleForQueryUseCase)

        // When
        viewModel.onEvent(LogsContract.Event.OnShowDatePicker(PickerType.FromTime))
        advanceUntilIdle()

        viewModel.onEvent(LogsContract.Event.OnDismissDialog)
        advanceUntilIdle()

        // Then
        viewModel.uiResult.test {
            val loadedResult = awaitItem()
            assertThat(loadedResult).isInstanceOf(UIResult.Loaded::class.java)
            assertThat((loadedResult as UIResult.Loaded).data.dialogType)
                .isEqualTo(LogsDialogType.None)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `WHEN AddToAllowList event is successful THEN side effect should be emitted`() = runTest {
        // Given
        coEvery {
            fetchLogsUseCase(
                limit = any(),
                status = any(),
                query = any(),
                clientName = any(),
                clientIp = any(),
                queryType = any(),
                advancedStatus = any(),
                from = any(),
                until = any()
            )
        } returns flowOf(Result.success(emptyList()))

        coEvery {
            addRuleForQueryUseCase(log.connection, log.domain, FilterRuleTypeEntity.ALLOW)
        } returns Result.success(Unit)

        viewModel =
            LogsViewModel(fetchLogsUseCase, fetchLogFilterSuggestionsUseCase, addRuleForQueryUseCase)

        val sideEffects = mutableListOf<LogsContract.Effect>()
        val job = backgroundScope.launch {
            viewModel.sideEffect.collect { sideEffects.add(it) }
        }

        // When
        viewModel.onEvent(LogsContract.Event.AddToAllowList(log))
        advanceUntilIdle()
        job.cancel()

        // Then
        assertThat(sideEffects).hasSize(1)
        assertThat(sideEffects[0]).isInstanceOf(LogsContract.Effect.Snackbar.DomainAddedToAllowList::class.java)
    }

    @Test
    fun `WHEN AddToBlockList event is successful THEN side effect should be emitted`() = runTest {
        // Given
        coEvery {
            fetchLogsUseCase(
                limit = any(),
                status = any(),
                query = any(),
                clientName = any(),
                clientIp = any(),
                queryType = any(),
                advancedStatus = any(),
                from = any(),
                until = any()
            )
        } returns flowOf(Result.success(emptyList()))

        coEvery {
            addRuleForQueryUseCase(log.connection, log.domain, FilterRuleTypeEntity.DENY)
        } returns Result.success(Unit)

        viewModel =
            LogsViewModel(fetchLogsUseCase, fetchLogFilterSuggestionsUseCase, addRuleForQueryUseCase)

        val sideEffects = mutableListOf<LogsContract.Effect>()
        val job = backgroundScope.launch {
            viewModel.sideEffect.collect { sideEffects.add(it) }
        }

        // When
        viewModel.onEvent(LogsContract.Event.AddToBlockList(log))
        advanceUntilIdle()
        job.cancel()

        // Then
        assertThat(sideEffects).hasSize(1)
        assertThat(sideEffects[0]).isInstanceOf(LogsContract.Effect.Snackbar.DomainAddedToBlockList::class.java)
    }

    @Test
    fun `selecting another Pi-hole forgets the clients of the previous one but keeps the other filters`() = runTest {
        val suggestions = MutableSharedFlow<Result<LogFilterSuggestionsEntity>?>()
        coEvery { fetchLogFilterSuggestionsUseCase() } returns suggestions
        coEvery {
            fetchLogsUseCase(any(), any(), any(), any(), any(), any(), any(), any(), any())
        } returns flowOf(null)
        viewModel = LogsViewModel(fetchLogsUseCase, fetchLogFilterSuggestionsUseCase, addRuleForQueryUseCase)
        backgroundScope.launch { viewModel.uiResult.collect {} }
        runCurrent()
        suggestions.emit(
            Result.success(
                LogFilterSuggestionsEntity(
                    clientIpAddresses = listOf("10.0.0.5"),
                    clientNames = listOf("laptop"),
                    queryTypes = listOf("A"),
                    domains = emptyList(),
                    upstreams = emptyList(),
                    statuses = emptyList(),
                    dnsSecs = emptyList(),
                    replyTypes = emptyList()
                )
            )
        )
        viewModel.onEvent(LogsContract.Event.OnClientIpFilterChanged("10.0.0.5"))
        viewModel.onEvent(LogsContract.Event.OnClientNameFilterChanged("laptop"))
        viewModel.onEvent(LogsContract.Event.OnLogLimitChanged(500))

        suggestions.emit(null)
        runCurrent()

        with(viewModel.bottomSheetUiState.value) {
            assertThat(selectedClientIp).isEqualTo("ALL")
            assertThat(selectedClientName).isEqualTo("ALL")
            assertThat(availableClientIps).isEmpty()
            assertThat(availableClientNames).isEmpty()
            assertThat(logsLimit).isEqualTo(500)
        }
        assertThat(viewModel.uiResult.value).isInstanceOf(UIResult.Loading::class.java)
    }

    @Test
    fun `adding a domain closes the details before the answer, so a second tap sends nothing`() = runTest {
        val answer = CompletableDeferred<Result<Unit>>()
        coEvery {
            addRuleForQueryUseCase(log.connection, log.domain, FilterRuleTypeEntity.DENY)
        } coAnswers { answer.await() }
        coEvery {
            fetchLogsUseCase(any(), any(), any(), any(), any(), any(), any(), any(), any())
        } returns flowOf(Result.success(listOf(mockk(relaxed = true))))
        viewModel = LogsViewModel(fetchLogsUseCase, fetchLogFilterSuggestionsUseCase, addRuleForQueryUseCase)
        backgroundScope.launch { viewModel.uiResult.collect {} }
        viewModel.onEvent(LogsContract.Event.OnLogSelected(log))
        runCurrent()

        viewModel.onEvent(LogsContract.Event.AddToBlockList(log))
        runCurrent()

        val state = (viewModel.uiResult.value as UIResult.Loaded).data
        assertThat(state.dialogType).isEqualTo(LogsDialogType.None)
        answer.complete(Result.success(Unit))
    }
}
