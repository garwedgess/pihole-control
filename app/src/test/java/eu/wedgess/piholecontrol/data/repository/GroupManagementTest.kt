package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.jakewharton.threetenabp.AndroidThreeTen
import eu.wedgess.piholecontrol.data.api.GroupApiServiceImpl
import eu.wedgess.piholecontrol.data.api.requestExecutor
import eu.wedgess.piholecontrol.di.NetworkModule
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.domain.model.GroupInput
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.AlreadyExists
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ChangeRefused
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.ListChanged
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.NotFound
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.OutcomeUnknown
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.UnexpectedAnswer
import eu.wedgess.piholecontrol.fakes.FakePiHole
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import eu.wedgess.piholecontrol.fakes.ManagedPiHole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** A group is addressed by its name, so a change has to reach the group the user saw, or nothing. */
@RunWith(AndroidJUnit4::class)
class GroupManagementTest {

    private val piHole = ManagedPiHole("living-room", "Kids")
    private val httpClient = NetworkModule.buildHttpClient(NetworkModule.provideOkHttpClient())
    private val repository = GroupRepositoryImpl(
        GroupApiServiceImpl(requestExecutor(httpClient, httpClient)),
        TestDispatcherProvider(io = Dispatchers.IO)
    )
    private val connection = piHole.connection

    @Before
    fun setUp() = AndroidThreeTen.init(ApplicationProvider.getApplicationContext()).let {}

    @After
    fun tearDown() {
        httpClient.close()
        piHole.close()
    }

    @Test
    fun `a group is added as it was typed`(): Unit = runBlocking {
        repository.addGroup(connection, GroupInput(AWKWARD, "upstairs", enabled = false)).getOrThrow()

        val added = checkNotNull(piHole.groups.named(AWKWARD))
        assertThat(added.comment).isEqualTo("upstairs")
        assertThat(added.enabled).isFalse()
    }

    @Test
    fun `a taken name is reported on the oldest and on later versions`(): Unit = runBlocking {
        for (isOldest in listOf(true, false)) {
            piHole.version.isOldest = isOldest

            val added = repository.addGroup(connection, GroupInput("Kids", "", enabled = true))
            val renamed = repository.updateGroup(connection, kids(), GroupInput("Default", "", enabled = true))

            assertThat(added.exceptionOrNull()).isInstanceOf(AlreadyExists::class.java)
            assertThat(renamed.exceptionOrNull()).isInstanceOf(AlreadyExists::class.java)
        }
        assertThat(piHole.groups.all.map { it.name }).containsExactly("Default", "Kids")
    }

    @Test
    fun `a group with a name of special characters is renamed and deleted`(): Unit = runBlocking {
        piHole.groups.add(5, AWKWARD)

        repository.updateGroup(connection, group(AWKWARD), GroupInput("Guests", "new", enabled = false)).getOrThrow()

        assertThat(piHole.groups.named("Guests")?.id).isEqualTo(5)
        assertThat(piHole.groups.named("Guests")?.enabled).isFalse()

        repository.deleteGroup(connection, group("Guests")).getOrThrow()

        assertThat(piHole.groups.all.map { it.name }).containsExactly("Default", "Kids")
    }

    @Test
    fun `a group that someone renamed is neither changed nor deleted`(): Unit = runBlocking {
        val shown = kids()
        piHole.groups.add(shown.id, "Teenagers")

        val changed = repository.updateGroup(connection, shown, GroupInput("Kids", "", enabled = false))
        val deleted = repository.deleteGroup(connection, shown)

        assertThat(changed.exceptionOrNull()).isInstanceOf(ListChanged::class.java)
        assertThat(deleted.exceptionOrNull()).isInstanceOf(ListChanged::class.java)
        assertThat(piHole.server.changes).isEmpty()
    }

    @Test
    fun `a group that someone else edited is not overwritten`(): Unit = runBlocking {
        val shown = kids()
        val input = GroupInput("Kids", "mine", enabled = true)

        piHole.groups.add(shown.id, "Kids", comment = "theirs")
        val afterComment = repository.updateGroup(connection, shown, input)
        piHole.groups.add(shown.id, "Kids", isEnabled = false)
        val afterSwitch = repository.updateGroup(connection, shown, input)

        assertThat(afterComment.exceptionOrNull()).isInstanceOf(ListChanged::class.java)
        assertThat(afterSwitch.exceptionOrNull()).isInstanceOf(ListChanged::class.java)
        assertThat(piHole.server.changes).isEmpty()
    }

    @Test
    fun `changing a group that someone removed does not create it again`(): Unit = runBlocking {
        val shown = kids()
        piHole.groups.remove(shown.id)

        val result = repository.updateGroup(connection, shown, GroupInput("Kids", "", enabled = false))

        assertThat(result.exceptionOrNull()).isInstanceOf(NotFound::class.java)
        assertThat(piHole.server.changes).isEmpty()
    }

    @Test
    fun `a change that cannot be read back is not reported as done`(): Unit = runBlocking {
        val shown = kids()
        // Answers that the change is made, and makes none.
        piHole.server.answerInstead = { request ->
            piHole.version.accepted(200, "Kids").takeIf { request.method == "PUT" }
        }

        val result = repository.updateGroup(connection, shown, GroupInput("Kids", "", enabled = false))

        assertThat((result.exceptionOrNull() as UnexpectedAnswer).isAboutChange).isTrue()
    }

    @Test
    fun `a connection that breaks after a change leaves the outcome open`(): Unit = runBlocking {
        piHole.server.answerInstead = { request ->
            FakePiHole.lostConnection().takeIf { request.method == "POST" && request.url.encodedPath == "/api/groups" }
        }

        val result = repository.addGroup(connection, GroupInput("Guests", "", enabled = true))

        assertThat(result.exceptionOrNull()).isInstanceOf(OutcomeUnknown::class.java)
    }

    @Test
    fun `a group that the Pi-hole refuses for another reason says why`(): Unit = runBlocking {
        piHole.server.answerInstead = { request ->
            json(201, """{"processed":{"errors":[{"item":"Guests","error":"Invalid name"}],"success":[]}}""")
                .takeIf { request.method == "POST" && request.url.encodedPath == "/api/groups" }
        }

        val result = repository.addGroup(connection, GroupInput("Guests", "", enabled = true))

        assertThat(result.exceptionOrNull()).isInstanceOf(ChangeRefused::class.java)
        assertThat(result.exceptionOrNull()).hasMessageThat().contains("Invalid name")
    }

    @Test
    fun `a group that someone else edited is not deleted`(): Unit = runBlocking {
        val shown = kids()
        piHole.groups.add(shown.id, "Kids", comment = "now used for something")

        val result = repository.deleteGroup(connection, shown)

        assertThat(result.exceptionOrNull()).isInstanceOf(ListChanged::class.java)
        assertThat(piHole.server.changes).isEmpty()
    }

    private suspend fun kids(): GroupEntity = group("Kids")

    private suspend fun group(name: String): GroupEntity =
        repository.fetchAllGroups(connection).getOrThrow().single { it.name == name }

    private companion object {
        const val AWKWARD = "a b/c?d#e+f%g"
    }
}
