package eu.wedgess.piholecontrol.domain.usecases.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.repository.SettingsRepository
import eu.wedgess.piholecontrol.fakes.TwoPiHoles
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BlockingTargetsFromDatabaseTest {

    @get:Rule
    val piHoles = TwoPiHoles()

    private val allPiHoles = mockk<SettingsRepository> { every { changeStatusOnAllConnection() } returns flowOf(true) }

    @Test
    fun `no part of the Pi-holes when the row of one cannot be decoded`(): Unit = runBlocking {
        val targets = FetchBlockingTargetsUseCase(allPiHoles, piHoles.connections)
        assertThat(targets(piHoles.home.connection).getOrThrow()).hasSize(2)

        piHoles.addUnreadableConnection()

        assertThat(targets(piHoles.home.connection).isFailure).isTrue()
    }
}
