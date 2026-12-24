package eu.wedgess.piholecontrol.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class DataFreshnessTest {

    private val clock = TestTimeSource()

    @Test
    fun `data gets old without another answer`() {
        for (limit in listOf(30.seconds, 33.seconds, 180.seconds)) {
            val freshness = DataFreshness(clock.markNow(), staleAfter = limit)

            clock += limit - 1.milliseconds
            assertThat(freshness.isStale).isFalse()
            clock += 1.milliseconds
            assertThat(freshness.isStale).isTrue()
            clock += 30.days
            assertThat(freshness.isStale).isTrue()
            assertThat(freshness.age).isEqualTo(limit + 30.days)
        }
    }

    @Test
    fun `a time in the future is not trusted`() {
        val freshness = DataFreshness(clock.markNow() + 1.hours, staleAfter = 30.seconds)

        assertThat(freshness.isStale).isTrue()
    }

    @Test
    fun `parts of one screen have their own age`() {
        val older = DataFreshness(clock.markNow(), staleAfter = 30.seconds)
        clock += 20.seconds
        val newer = DataFreshness(clock.markNow(), staleAfter = 30.seconds)
        clock += 10.seconds

        assertThat(older.isStale).isTrue()
        assertThat(newer.isStale).isFalse()
    }
}
