package eu.wedgess.piholecontrol.presentation.compose

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.DataFreshness
import eu.wedgess.piholecontrol.domain.model.RefreshFailure
import eu.wedgess.piholecontrol.domain.model.Refreshed
import eu.wedgess.piholecontrol.fakes.notRefreshed
import eu.wedgess.piholecontrol.fakes.refreshed
import eu.wedgess.piholecontrol.utils.UiText
import org.junit.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/** PHC-015. */
class RefreshStatusTest {

    private val clock = TestTimeSource()
    private val title = UiText.DynamicString("title")

    private fun status(hasFailed: Boolean = false, refreshesItself: Boolean = true) = RefreshStatus(
        DataFreshness(clock.markNow(), staleAfter = 90.seconds),
        hasFailed = hasFailed,
        refreshesItself = refreshesItself,
        onRetry = {}
    )

    private fun <T> Refreshed<T>.toResult() = toUIResult(title, onRetry = {}) { UIResult.Loaded(it) }

    @Test
    fun `there is nothing to tell about current data`() {
        assertThat(status().toNote()).isNull()
    }

    @Test
    fun `old data is a warning as soon as it is too old, and says how old it is`() {
        val status = status()

        clock += 89.seconds
        assertThat(status.toNote()).isNull()
        clock += 1.seconds
        assertThat(status.toNote()).isEqualTo(FreshnessNote(isWarning = true, minutesSinceUpdate = 1))
        clock += 5.minutes
        assertThat(status.toNote()).isEqualTo(FreshnessNote(isWarning = true, minutesSinceUpdate = 6))
    }

    @Test
    fun `a failure is told at once`() {
        assertThat(status(hasFailed = true).toNote()).isEqualTo(FreshnessNote(isWarning = true, minutesSinceUpdate = 0))
    }

    @Test
    fun `a screen that does not refresh itself only warns after a failure`() {
        val untouched = status(refreshesItself = false)
        val failed = status(refreshesItself = false, hasFailed = true)
        clock += 2.minutes

        assertThat(untouched.toNote()).isEqualTo(FreshnessNote(isWarning = false, minutesSinceUpdate = 2))
        assertThat(failed.toNote()).isEqualTo(FreshnessNote(isWarning = true, minutesSinceUpdate = 2))
    }

    @Test
    fun `no age is invented when the time makes no sense`() {
        val future = RefreshStatus(DataFreshness(clock.markNow() + 5.minutes, staleAfter = 90.seconds), onRetry = {})

        assertThat(future.toNote()).isEqualTo(FreshnessNote(isWarning = true, minutesSinceUpdate = null))
    }

    @Test
    fun `without any data there is loading, and then the reason of the failure`() {
        val nothingYet = Refreshed<String>()
        assertThat(nothingYet.toResult()).isInstanceOf(UIResult.Loading::class.java)

        RefreshFailure.Reason.entries.forEach { reason ->
            val error = (nothingYet.copy(failure = RefreshFailure(reason)).toResult() as UIResult.Error).errorType
                as ResultType.Error.WithTitleAndSubTitleAndRetry
            assertThat(error.title).isEqualTo(title)
            assertThat(error.subTitle).isEqualTo(reason.toUiText())
        }
        assertThat(RefreshFailure.Reason.entries.map { it.toUiText() }).containsNoDuplicates()
        assertThat(notRefreshed().copy(isRetrying = true).toResult()).isInstanceOf(UIResult.Loading::class.java)
    }

    @Test
    fun `nothing found is not the same as nothing known`() {
        val empty = UIResult.Empty(ResultType.Empty.WithTitle(UiText.StringResource(R.string.logs_msg_empty)))

        val known = refreshed("").toUIResult(title, onRetry = {}) { empty } as UIResult.Empty
        assertThat(known.refreshStatus?.hasFailed).isFalse()
        val unknown = notRefreshed().toUIResult(title, onRetry = {}) { empty }
        assertThat(unknown).isInstanceOf(UIResult.Error::class.java)
    }

    @Test
    fun `a failed refresh marks what is shown and invents nothing else`() {
        val empty = UIResult.Empty(ResultType.Empty.WithTitle(title))
        val others = listOf(
            UIResult.Loading(ResultType.Loading.WithTitle()),
            UIResult.Error(ResultType.Error.WithTitleAndSubTitleAndRetry(title, title) {})
        )

        assertThat((UIResult.Loaded("", status()).withFailedRefresh() as UIResult.Loaded).refreshStatus?.hasFailed)
            .isTrue()
        assertThat((empty.withRefreshStatus(status()).withFailedRefresh() as UIResult.Empty).refreshStatus?.hasFailed)
            .isTrue()
        others.forEach {
            assertThat(it.withFailedRefresh()).isEqualTo(it)
            assertThat(it.withRefreshStatus(status())).isEqualTo(it)
        }
    }
}
