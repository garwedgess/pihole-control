package eu.wedgess.piholecontrol.domain.usecases.filters

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleEntity
import eu.wedgess.piholecontrol.domain.model.FilterRuleTypeEntity
import eu.wedgess.piholecontrol.fakes.TestPolling
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class FetchFilterRulesUseCaseTest {

    private val connection = ConnectionEntity.default
    private val fetchFilterRuleUseCase = mockk<FetchFilterRuleUseCase>()

    @Test
    fun `invoke - emits the rules of the asked type`() = runTest {
        val rules = listOf<FilterRuleEntity>(mockk(), mockk())
        coEvery { fetchFilterRuleUseCase(connection, FilterRuleTypeEntity.ALLOW) } returns Result.success(rules)
        val target = FetchFilterRulesUseCase(fetchFilterRuleUseCase, TestPolling(testScheduler).loop())

        val refreshed = target(FilterRuleTypeEntity.ALLOW).first { it.lastSuccess != null }

        assertThat(refreshed.lastSuccess?.value).isEqualTo(rules)
    }

    @Test
    fun `reads once a minute whatever the setting says, and at once after a change or a retry`() = runTest {
        coEvery { fetchFilterRuleUseCase(connection, any()) } returns Result.success(emptyList())
        val target = FetchFilterRulesUseCase(fetchFilterRuleUseCase, TestPolling(testScheduler).loop())
        backgroundScope.launch { target(FilterRuleTypeEntity.DENY).collect {} }

        fun verifyReads(count: Int) {
            runCurrent()
            coVerify(exactly = count) { fetchFilterRuleUseCase(connection, FilterRuleTypeEntity.DENY) }
        }
        verifyReads(1)
        advanceTimeBy(59.seconds)
        verifyReads(1)
        advanceTimeBy(1.seconds)
        verifyReads(2)
        target.refresh()
        verifyReads(3)
        target.retry()
        verifyReads(4)
    }
}
