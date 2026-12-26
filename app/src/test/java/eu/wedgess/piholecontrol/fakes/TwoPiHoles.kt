package eu.wedgess.piholecontrol.fakes

import TestDispatcherProvider
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.jakewharton.threetenabp.AndroidThreeTen
import eu.wedgess.piholecontrol.data.api.AdlistApiServiceImpl
import eu.wedgess.piholecontrol.data.api.AuthApiServiceImpl
import eu.wedgess.piholecontrol.data.api.DashboardApiServiceImpl
import eu.wedgess.piholecontrol.data.api.DiagnosisApiServiceImpl
import eu.wedgess.piholecontrol.data.api.FilterRulesApiServiceImpl
import eu.wedgess.piholecontrol.data.api.GroupApiServiceImpl
import eu.wedgess.piholecontrol.data.api.LocalDnsApiServiceImpl
import eu.wedgess.piholecontrol.data.api.LogsApiServiceImpl
import eu.wedgess.piholecontrol.data.api.StatisticsApiServiceImpl
import eu.wedgess.piholecontrol.data.api.StatusApiServiceImpl
import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.data.network.ConnectionSessions
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.data.repository.AdlistRepositoryImpl
import eu.wedgess.piholecontrol.data.repository.AuthRepositoryImpl
import eu.wedgess.piholecontrol.data.repository.ConnectionRepositoryImpl
import eu.wedgess.piholecontrol.data.repository.DashboardRepositoryImpl
import eu.wedgess.piholecontrol.data.repository.DiagnosisRepositoryImpl
import eu.wedgess.piholecontrol.data.repository.FilterRulesRepositoryImpl
import eu.wedgess.piholecontrol.data.repository.GroupRepositoryImpl
import eu.wedgess.piholecontrol.data.repository.LocalDnsRepositoryImpl
import eu.wedgess.piholecontrol.data.repository.LogsRepositoryImpl
import eu.wedgess.piholecontrol.data.repository.StatisticsRepositoryImpl
import eu.wedgess.piholecontrol.data.repository.StatusRepositoryImpl
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.NetworkConnectionState
import eu.wedgess.piholecontrol.domain.repository.ConnectionRepository
import eu.wedgess.piholecontrol.domain.repository.SettingsRepository
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import eu.wedgess.piholecontrol.domain.usecases.PeriodicRefreshUseCase
import eu.wedgess.piholecontrol.domain.usecases.RefreshClock
import eu.wedgess.piholecontrol.domain.usecases.RefreshSignals
import eu.wedgess.piholecontrol.domain.usecases.app.FetchStatusUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.SaveConnectionUseCase
import eu.wedgess.piholecontrol.domain.usecases.diagnosis.DismissDiagnosisMessagesUseCase
import eu.wedgess.piholecontrol.domain.usecases.diagnosis.FetchDiagnosisMessagesUseCase
import eu.wedgess.piholecontrol.domain.usecases.filters.AddFilterRuleUseCase
import eu.wedgess.piholecontrol.domain.usecases.filters.AddRuleForQueryUseCase
import eu.wedgess.piholecontrol.domain.usecases.filters.RemoveFilterRuleUseCase
import eu.wedgess.piholecontrol.domain.usecases.filters.UpdateFilterRuleUseCase
import eu.wedgess.piholecontrol.domain.usecases.groups.AddGroupUseCase
import eu.wedgess.piholecontrol.domain.usecases.groups.DeleteGroupUseCase
import eu.wedgess.piholecontrol.domain.usecases.groups.FetchAllGroupsUseCase
import eu.wedgess.piholecontrol.domain.usecases.groups.FetchManagedGroupsUseCase
import eu.wedgess.piholecontrol.domain.usecases.groups.GroupChangeUseCases
import eu.wedgess.piholecontrol.domain.usecases.groups.UpdateGroupUseCase
import eu.wedgess.piholecontrol.domain.usecases.lists.AddListUseCase
import eu.wedgess.piholecontrol.domain.usecases.lists.DeleteListUseCase
import eu.wedgess.piholecontrol.domain.usecases.lists.FetchListsUseCase
import eu.wedgess.piholecontrol.domain.usecases.lists.ListChangeUseCases
import eu.wedgess.piholecontrol.domain.usecases.lists.UpdateListUseCase
import eu.wedgess.piholecontrol.domain.usecases.localdns.AddLocalDnsRecordUseCase
import eu.wedgess.piholecontrol.domain.usecases.localdns.DeleteLocalDnsRecordUseCase
import eu.wedgess.piholecontrol.domain.usecases.localdns.FetchLocalDnsRecordsUseCase
import eu.wedgess.piholecontrol.domain.usecases.localdns.LocalDnsChangeUseCases
import eu.wedgess.piholecontrol.domain.usecases.localdns.UpdateLocalDnsRecordUseCase
import eu.wedgess.piholecontrol.presentation.changes.ConfirmedChanges
import eu.wedgess.piholecontrol.presentation.diagnosis.viewmodel.DiagnosisViewModel
import eu.wedgess.piholecontrol.presentation.filters.viewmodel.FiltersViewModel
import eu.wedgess.piholecontrol.presentation.groups.viewmodel.GroupsViewModel
import eu.wedgess.piholecontrol.presentation.lists.viewmodel.ListsViewModel
import eu.wedgess.piholecontrol.presentation.localdns.viewmodel.LocalDnsViewModel
import eu.wedgess.piholecontrol.presentation.logs.viewmodel.LogsViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.rules.ExternalResource
import java.util.concurrent.Executors
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/**
 * Two Pi-holes with the same rules, records, message numbers and group numbers, whose groups mean something else. The
 * app's own ViewModels, repositories, session code, database and HTTP client talk to them. The first one is selected.
 *
 * The main thread is a real one, as on a phone, so events and answers cannot overlap. Needs Robolectric.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TwoPiHoles : ExternalResource() {

    lateinit var home: ManagedPiHole
    lateinit var office: ManagedPiHole
    lateinit var connections: ConnectionRepositoryImpl
    val timeSource = TestTimeSource()
    val signals = RefreshSignals()
    private lateinit var inMemoryDatabase: InMemoryDatabase
    private lateinit var mainThread: ExecutorCoroutineDispatcher
    private lateinit var executor: PiHoleRequestExecutor
    private lateinit var sessions: ConnectionSessions
    private lateinit var connectionDao: ConnectionDao
    private val dispatchers = TestDispatcherProvider(io = Dispatchers.IO)
    private val viewModels = mutableListOf<ViewModel>()
    private val httpClient by lazy {
        NetworkModule.buildHttpClient(NetworkModule.provideOkHttpClient())
    }

    private val authentication by lazy {
        AuthRepositoryImpl(AuthApiServiceImpl(SingleClient(httpClient)), sessions, dispatchers)
    }
    private val rules by lazy { FilterRulesRepositoryImpl(FilterRulesApiServiceImpl(executor), dispatchers) }
    private val groups by lazy { GroupRepositoryImpl(GroupApiServiceImpl(executor), dispatchers) }
    private val hosts by lazy { LocalDnsRepositoryImpl(LocalDnsApiServiceImpl(executor), dispatchers) }
    private val adlists by lazy { AdlistRepositoryImpl(AdlistApiServiceImpl(executor), dispatchers) }
    val logs by lazy { LogsRepositoryImpl(LogsApiServiceImpl(executor), dispatchers) }
    val dashboard by lazy { DashboardRepositoryImpl(DashboardApiServiceImpl(executor), dispatchers) }
    val statistics by lazy { StatisticsRepositoryImpl(StatisticsApiServiceImpl(executor), dispatchers) }
    private val messages by lazy { DiagnosisRepositoryImpl(DiagnosisApiServiceImpl(executor), dispatchers) }

    override fun before() {
        AndroidThreeTen.init(ApplicationProvider.getApplicationContext())
        mainThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        Dispatchers.setMain(mainThread)
        home = ManagedPiHole("Home", "Kids")
        office = ManagedPiHole("Office", "Guests")
        inMemoryDatabase = InMemoryDatabase()
        connectionDao = inMemoryDatabase.connectionDao(dispatchers)
        sessions = ConnectionSessions(
            connectionDao,
            AuthApiServiceImpl(SingleClient(httpClient)),
            testTlsInspector(),
            dispatchers
        )
        connections = ConnectionRepositoryImpl(connectionDao, sessions, SingleClient(httpClient), dispatchers)
        executor = PiHoleRequestExecutor(SingleClient(httpClient), sessions)
        listOf(home, office).forEach { connectionDao.insert(it.connection, sessionId = "session-id") }
        select(home)
    }

    /** Has [viewModel] ended after the test, before the main thread is taken away. */
    fun <T : ViewModel> endedAfterwards(viewModel: T): T = viewModel.also { viewModels += it }

    override fun after() {
        // A request still on its way comes back to the main thread, so the view models must be done before that goes.
        runBlocking {
            withTimeout(10.seconds) { viewModels.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } }
        }
        httpClient.close()
        home.close()
        office.close()
        Dispatchers.resetMain()
        mainThread.close()
        inMemoryDatabase.driver.close()
    }

    /** A row as a damaged database could hold it: listed, and not to be decoded. */
    fun addUnreadableConnection() {
        inMemoryDatabase.driver.execute(
            null,
            "INSERT INTO Connection (Id, Name, Protocol, Host, Port, Password) " +
                "VALUES ('damaged', 'x', 'http', 'h', 80, 'p')",
            0
        )
    }

    fun select(piHole: ManagedPiHole) = connectionDao.setActive(piHole.connection.id)

    fun edit(connection: ConnectionEntity) = runBlocking { connections.edit(connection) }

    fun saveConnectionUseCase(repository: ConnectionRepository = connections) =
        SaveConnectionUseCase(repository, authentication)

    fun storedConnection(connection: ConnectionEntity) = connectionDao.fetchByIdOrNull(connection.id)

    fun storedSession(connection: ConnectionEntity) =
        connectionDao.sessionId(checkNotNull(storedConnection(connection)))

    fun remove(connection: ConnectionEntity) = connectionDao.markAsDeleted(connection.id)

    val confirmedChanges by lazy { ConfirmedChanges() }

    fun filtersViewModel() = endedAfterwards(
        FiltersViewModel(
            AddFilterRuleUseCase(rules),
            RemoveFilterRuleUseCase(rules),
            UpdateFilterRuleUseCase(rules),
            FetchAllGroupsUseCase(groups),
            confirmedChanges,
            ObserveActiveUserUseCase(connections)
        )
    )

    /** Reads the status over HTTP. Only the waiting between two reads is in the virtual time of [scheduler]. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun statusPolling(scheduler: TestCoroutineScheduler, network: Flow<NetworkConnectionState>): FetchStatusUseCase {
        val settingsRepository = mockk<SettingsRepository> { every { getRefreshInterval() } returns flowOf(5_000L) }
        return FetchStatusUseCase(
            StatusRepositoryImpl(StatusApiServiceImpl(executor), dispatchers),
            PeriodicRefreshUseCase(
                ObserveActiveUserUseCase(connections),
                mockk { every { this@mockk() } returns network },
                settingsRepository,
                authentication,
                signals,
                RefreshClock(scheduler.timeSource, Random.Default)
            )
        )
    }

    fun logsViewModel() = endedAfterwards(
        LogsViewModel(
            mockk(relaxed = true),
            mockk(relaxed = true),
            AddRuleForQueryUseCase(groups, rules),
            confirmedChanges,
            ObserveActiveUserUseCase(connections),
            SavedStateHandle()
        )
    )

    fun localDnsViewModel() = endedAfterwards(
        LocalDnsViewModel(
            FetchLocalDnsRecordsUseCase(hosts, authentication, signals),
            LocalDnsChangeUseCases(
                AddLocalDnsRecordUseCase(hosts),
                UpdateLocalDnsRecordUseCase(hosts),
                DeleteLocalDnsRecordUseCase(hosts)
            ),
            confirmedChanges,
            timeSource,
            ObserveActiveUserUseCase(connections)
        )
    )

    fun diagnosisViewModel() = endedAfterwards(
        DiagnosisViewModel(
            FetchDiagnosisMessagesUseCase(messages, authentication, signals),
            DismissDiagnosisMessagesUseCase(messages),
            confirmedChanges,
            timeSource,
            ObserveActiveUserUseCase(connections)
        )
    )

    fun groupsViewModel() = endedAfterwards(
        GroupsViewModel(
            FetchManagedGroupsUseCase(groups, authentication, signals),
            GroupChangeUseCases(AddGroupUseCase(groups), UpdateGroupUseCase(groups), DeleteGroupUseCase(groups)),
            confirmedChanges,
            timeSource,
            ObserveActiveUserUseCase(connections)
        )
    )

    fun listsViewModel() = endedAfterwards(
        ListsViewModel(
            FetchListsUseCase(adlists, authentication, signals),
            ListChangeUseCases(AddListUseCase(adlists), UpdateListUseCase(adlists), DeleteListUseCase(adlists)),
            confirmedChanges,
            FetchAllGroupsUseCase(groups),
            timeSource,
            ObserveActiveUserUseCase(connections)
        )
    )

    suspend fun rulesOf(piHole: ManagedPiHole, type: FilterRuleTypeEntity) =
        rules.fetchFilterRules(piHole.connection, type).getOrThrow()
}

suspend fun <T> onMainThread(action: () -> T): T = withContext(Dispatchers.Main) { action() }

/** Waits for a value, and fails the test when it does not come. */
suspend fun <T> Flow<T>.awaitFirst(isWanted: (T) -> Boolean = { true }): T =
    withTimeout(10.seconds) { first(isWanted) }

/** For something that no flow announces, such as a request arriving at a Pi-hole. */
suspend fun awaitUntil(isTrue: suspend () -> Boolean) = withTimeout(10.seconds) {
    while (!isTrue()) delay(10.milliseconds)
}
