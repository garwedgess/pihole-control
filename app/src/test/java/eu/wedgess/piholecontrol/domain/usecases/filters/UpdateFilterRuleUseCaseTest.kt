package eu.wedgess.piholecontrol.domain.usecases.filters

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleUpdateEntity
import eu.wedgess.piholecontrol.domain.model.ModifyFilterRuleResponseEntity
import eu.wedgess.piholecontrol.domain.repository.FilterRulesRepository
import eu.wedgess.piholecontrol.fakes.FakeConnectionRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.UUID

class UpdateFilterRuleUseCaseTest {

    private val livingRoom = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Living room")
    private val office = ConnectionEntity.default.copy(id = UUID.randomUUID(), name = "Office")
    private val connectionRepository = FakeConnectionRepository(livingRoom, office)
    private val filterRulesRepository = mockk<FilterRulesRepository>()
    private val updateFilterRule = UpdateFilterRuleUseCase(filterRulesRepository, connectionRepository)

    @Test
    fun `a rule is changed on the Pi-hole it was read from after another one was selected`() = runTest {
        val update = updateOf(livingRoom.id)
        coEvery { filterRulesRepository.updateFilterRule(any(), any()) } returns
            Result.success(mockk<ModifyFilterRuleResponseEntity>())
        connectionRepository.setActiveById(office.id)

        assertThat(updateFilterRule(update).isSuccess).isTrue()

        coVerify(exactly = 1) { filterRulesRepository.updateFilterRule(livingRoom, update) }
        coVerify(exactly = 0) { filterRulesRepository.updateFilterRule(office, any()) }
    }

    @Test
    fun `nothing is changed when that Pi-hole was removed`() = runTest {
        connectionRepository.deleteById(livingRoom.id)

        assertThat(updateFilterRule(updateOf(livingRoom.id)).isFailure).isTrue()

        coVerify(exactly = 0) { filterRulesRepository.updateFilterRule(any(), any()) }
    }

    private fun updateOf(connectionId: UUID) = FilterRuleUpdateEntity(
        connectionId = connectionId,
        originalDomain = "ads.example",
        domain = "ads.example",
        groups = listOf(0),
        comment = null,
        enabled = true,
        originalType = FilterRuleTypeEntity.ALLOW,
        type = FilterRuleTypeEntity.DENY
    )
}
