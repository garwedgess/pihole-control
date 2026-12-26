package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.AdlistApiServiceImpl
import eu.wedgess.piholecontrol.data.api.requestExecutor
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.AdlistDownload
import eu.wedgess.piholecontrol.domain.model.AdlistEntity
import eu.wedgess.piholecontrol.domain.model.AdlistInput
import eu.wedgess.piholecontrol.domain.model.AdlistType
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.AlreadyExists
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ListChanged
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ListGroupsNotSaved
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.NotFound
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.ManagedPiHole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test

class AdlistRepositoryImplTest {

    private val piHole = ManagedPiHole("living-room", "Kids")
    private val httpClient = NetworkModule.buildHttpClient(NetworkModule.provideOkHttpClient())
    private val repository = AdlistRepositoryImpl(
        AdlistApiServiceImpl(requestExecutor(httpClient, httpClient)),
        TestDispatcherProvider(io = Dispatchers.IO)
    )
    private val connection = piHole.connection

    @After
    fun tearDown() {
        httpClient.close()
        piHole.close()
    }

    @Test
    fun `lists are read with how their last download went`(): Unit = runBlocking {
        (0..5).forEach { piHole.lists.add("$ADDRESS?$it", status = it) }
        piHole.lists.add(ADDRESS, type = "allow", comment = "mine", groups = listOf(1))

        val lists = repository.fetchLists(connection).getOrThrow()

        assertThat(lists.map { it.download }).containsExactly(
            AdlistDownload.NOT_YET,
            AdlistDownload.DOWNLOADED,
            AdlistDownload.UNCHANGED,
            AdlistDownload.FAILED_USING_COPY,
            AdlistDownload.FAILED,
            AdlistDownload.NOT_YET,
            AdlistDownload.NOT_YET
        ).inOrder()
        val allow = lists.single { it.type == AdlistType.ALLOW }
        assertThat(allow.comment).isEqualTo("mine")
        assertThat(allow.groups).containsExactly(1)
    }

    @Test
    fun `the same address is a block list and an allow list of its own`(): Unit = runBlocking {
        add(AdlistType.BLOCK).getOrThrow()
        add(AdlistType.ALLOW).getOrThrow()

        repository.deleteList(connection, list(AdlistType.BLOCK)).getOrThrow()

        assertThat(piHole.lists.all.map { it.type }).containsExactly("allow")
    }

    @Test
    fun `a taken address is reported on the oldest and on later versions`(): Unit = runBlocking {
        add(AdlistType.BLOCK).getOrThrow()

        for (isOldest in listOf(true, false)) {
            piHole.version.isOldest = isOldest

            assertThat(add(AdlistType.BLOCK).exceptionOrNull()).isInstanceOf(AlreadyExists::class.java)
        }
        assertThat(piHole.lists.all).hasSize(1)
    }

    @Test
    fun `a list that was saved without a removed group says so`(): Unit = runBlocking {
        val result = add(AdlistType.BLOCK, groups = listOf(0, 9))

        assertThat(result.exceptionOrNull()).isInstanceOf(ListGroupsNotSaved::class.java)
        assertThat(piHole.lists.find(ADDRESS)?.groups).containsExactly(0)
    }

    @Test
    fun `switching a list keeps the groups it has now`(): Unit = runBlocking {
        piHole.lists.add(ADDRESS, groups = listOf(0))
        val shown = list(AdlistType.BLOCK)
        piHole.lists.replace(checkNotNull(piHole.lists.find(ADDRESS)).copy(groups = listOf(1)))

        repository.updateList(connection, shown, AdlistInput("", enabled = false, groups = null)).getOrThrow()

        assertThat(piHole.lists.find(ADDRESS)?.enabled).isFalse()
        assertThat(piHole.lists.find(ADDRESS)?.groups).containsExactly(1)
    }

    @Test
    fun `a list that was removed, or removed and added again, is not touched`(): Unit = runBlocking {
        piHole.lists.add(ADDRESS)
        val shown = list(AdlistType.BLOCK)
        val input = AdlistInput("", enabled = false, groups = null)

        piHole.lists.remove(shown.id)
        assertThat(repository.updateList(connection, shown, input).exceptionOrNull())
            .isInstanceOf(NotFound::class.java)

        piHole.lists.add(ADDRESS)
        assertThat(repository.updateList(connection, shown, input).exceptionOrNull())
            .isInstanceOf(ListChanged::class.java)
        assertThat(repository.deleteList(connection, shown).exceptionOrNull()).isInstanceOf(ListChanged::class.java)
        assertThat(piHole.server.changes).isEmpty()
    }

    @Test
    fun `a list that someone else edited is not overwritten`(): Unit = runBlocking {
        piHole.lists.add(ADDRESS)
        val shown = list(AdlistType.BLOCK)
        val stored = checkNotNull(piHole.lists.find(ADDRESS))
        val edits = listOf(stored.copy(comment = "theirs"), stored.copy(enabled = false))

        for (edited in edits) {
            piHole.lists.replace(edited)
            val result = repository.updateList(connection, shown, AdlistInput("mine", enabled = true, groups = null))
            assertThat(result.exceptionOrNull()).isInstanceOf(ListChanged::class.java)
        }
        piHole.lists.replace(stored.copy(groups = listOf(1)))
        val chosen = repository.updateList(connection, shown, AdlistInput("", enabled = true, groups = listOf(0)))

        assertThat(chosen.exceptionOrNull()).isInstanceOf(ListChanged::class.java)
        assertThat(piHole.server.changes).isEmpty()
    }

    @Test
    fun `a change that was saved without a removed group says so`(): Unit = runBlocking {
        piHole.lists.add(ADDRESS)

        val result = repository.updateList(
            connection,
            list(AdlistType.BLOCK),
            AdlistInput("new", enabled = true, groups = listOf(0, 9))
        )

        assertThat(result.exceptionOrNull()).isInstanceOf(ListGroupsNotSaved::class.java)
        assertThat(piHole.lists.find(ADDRESS)?.comment).isEqualTo("new")
    }

    @Test
    fun `a list is not said to be saved when it cannot be read`(): Unit = runBlocking {
        piHole.server.answerInstead = { request ->
            when (request.method) {
                "POST" -> piHole.version.databaseError(
                    "disk I/O error"
                ).takeIf { request.url.encodedPath != "/api/auth" }
                "GET" -> FakePiHole.lostConnection()
                else -> null
            }
        }

        val result = add(AdlistType.BLOCK)

        assertThat(result.exceptionOrNull()).isNotNull()
        assertThat(result.exceptionOrNull()).isNotInstanceOf(ListGroupsNotSaved::class.java)
    }

    @Test
    fun `a change that the database did not take is not said to be saved`(): Unit = runBlocking {
        piHole.lists.add(ADDRESS)
        val shown = list(AdlistType.BLOCK)
        piHole.server.answerInstead = { request ->
            piHole.version.databaseError("database is locked").takeIf { request.method == "PUT" }
        }

        val result = repository.updateList(connection, shown, AdlistInput("new", enabled = false, groups = null))

        assertThat(result.exceptionOrNull()).isNotNull()
        assertThat(result.exceptionOrNull()).isNotInstanceOf(ListGroupsNotSaved::class.java)
    }

    @Test
    fun `a change of the groups alone that was not made is not said to be saved`(): Unit = runBlocking {
        piHole.lists.add(ADDRESS)
        val shown = list(AdlistType.BLOCK)
        piHole.server.answerInstead = { request ->
            piHole.version.databaseError("database is locked").takeIf { request.method == "PUT" }
        }

        val result = repository.updateList(connection, shown, AdlistInput("", enabled = true, groups = listOf(1)))

        assertThat(result.exceptionOrNull()).isNotNull()
        assertThat(result.exceptionOrNull()).isNotInstanceOf(ListGroupsNotSaved::class.java)
    }

    @Test
    fun `a list that someone else edited is not deleted`(): Unit = runBlocking {
        piHole.lists.add(ADDRESS)
        val shown = list(AdlistType.BLOCK)
        piHole.lists.replace(checkNotNull(piHole.lists.find(ADDRESS)).copy(comment = "now used for something"))

        val result = repository.deleteList(connection, shown)

        assertThat(result.exceptionOrNull()).isInstanceOf(ListChanged::class.java)
        assertThat(piHole.server.changes).isEmpty()
    }

    private suspend fun add(type: AdlistType, groups: List<Int> = listOf(0)) =
        repository.addList(connection, type, ADDRESS, AdlistInput("", enabled = true, groups = groups))

    private suspend fun list(type: AdlistType): AdlistEntity =
        repository.fetchLists(connection).getOrThrow().single { it.type == type }

    private companion object {
        /** A token in the query, as list addresses can have, and characters that a path would take apart. */
        const val ADDRESS = "https://lists.example/a+b/hosts.txt?token=x&y=%20#frag"
    }
}
