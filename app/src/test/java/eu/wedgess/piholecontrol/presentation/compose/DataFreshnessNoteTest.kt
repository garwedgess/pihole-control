package eu.wedgess.piholecontrol.presentation.compose

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.domain.model.DataFreshness
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import eu.wedgess.piholecontrol.utils.UiText
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/** PHC-015. The note as it is drawn above the content of a screen. */
@RunWith(AndroidJUnit4::class)
class DataFreshnessNoteTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val clock = TestTimeSource()
    private var retries = 0
    private var contentCompositions = 0
    private val countComposition: () -> Unit = { contentCompositions++ }
    private val status = RefreshStatus(DataFreshness(clock.markNow(), staleAfter = 30.seconds), onRetry = { retries++ })
    private var result: UIResult<Entries> by mutableStateOf(UIResult.Loaded(entries(), status))

    @Before
    fun setUp() {
        composeRule.setContent {
            PiHoleControlTheme {
                result.Compose(
                    onLoaded = { Content(it, onCompose = countComposition) },
                    onEmpty = { Text("Empty") }
                )
            }
        }
    }

    /** Like the state of a screen: equal to another one, but not known to Compose as something that never changes. */
    private data class Entries(val names: MutableList<String>)

    private fun entries() = Entries(mutableListOf("Content"))

    @Composable
    private fun Content(entries: Entries, onCompose: () -> Unit) {
        SideEffect(onCompose)
        Text(entries.names.single())
    }

    private fun pass(duration: Duration) {
        clock += duration
        composeRule.mainClock.advanceTimeBy(1_100)
        composeRule.waitForIdle()
    }

    private fun assertNoNote() {
        composeRule.onNodeWithText("Not up to date").assertDoesNotExist()
        composeRule.onNodeWithText("Last updated", substring = true).assertDoesNotExist()
    }

    @Test
    fun `current data has no note`() {
        pass(29.seconds)

        composeRule.onNodeWithText("Content").assertIsDisplayed()
        assertNoNote()
    }

    @Test
    fun `the note appears when the data gets too old, without another answer`() {
        pass(30.seconds)

        composeRule.onNodeWithText("Not up to date").assertIsDisplayed()
        composeRule.onNodeWithText("Last updated less than a minute ago").assertIsDisplayed()
        composeRule.onNodeWithText("Content").assertIsDisplayed()

        pass(31.seconds)
        composeRule.onNodeWithText("Last updated 1 minute ago", substring = true).assertIsDisplayed()
        pass(4.minutes)
        composeRule.onNodeWithText("Last updated 5 minutes ago", substring = true).assertIsDisplayed()
        pass(60.minutes)
        composeRule.onNodeWithText("minutes ago", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Last updated", substring = true).assertIsDisplayed()
    }

    @Test
    fun `time that passes does not draw the content again`() {
        composeRule.waitForIdle()
        val before = contentCompositions

        repeat(20) { pass(1.seconds) }

        assertThat(contentCompositions).isEqualTo(before)
    }

    @Test
    fun `an equal answer does not draw the content again`() {
        composeRule.waitForIdle()
        val before = contentCompositions

        clock += 5.seconds
        result = UIResult.Loaded(
            entries(),
            status.copy(freshness = DataFreshness(clock.markNow(), staleAfter = 30.seconds))
        )
        composeRule.waitForIdle()

        assertThat(contentCompositions).isEqualTo(before)
    }

    @Test
    fun `the note goes away with the next answer`() {
        result = UIResult.Loaded(entries(), status.copy(hasFailed = true))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Not up to date").assertIsDisplayed()

        result = UIResult.Loaded(entries(), status)
        composeRule.waitForIdle()

        assertNoNote()
    }

    @Test
    fun `retry asks once and shows that it is running`() {
        result = UIResult.Loaded(entries(), status.copy(hasFailed = true))
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Retry").performClick()
        assertThat(retries).isEqualTo(1)

        result = UIResult.Loaded(entries(), status.copy(hasFailed = true, isRetrying = true))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Retry").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Refreshing").assertExists()
    }

    @Test
    fun `an empty list that is old says so too`() {
        result = UIResult.Empty(
            ResultType.Empty.WithTitle(UiText.DynamicString("title")),
            status.copy(hasFailed = true)
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Empty").assertIsDisplayed()
        composeRule.onNodeWithText("Not up to date").assertIsDisplayed()
    }

    @Test
    fun `a screen that does not refresh itself offers to refresh and does not warn`() {
        result = UIResult.Loaded(entries(), status.copy(refreshesItself = false))
        composeRule.waitForIdle()
        assertNoNote()

        pass(2.minutes)

        composeRule.onNodeWithText("Not up to date").assertDoesNotExist()
        composeRule.onNodeWithText("Last updated 2 minutes ago", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Refresh").performClick()
        assertThat(retries).isEqualTo(1)
    }

    @Test
    fun `only the warning is announced, not every minute that passes`() {
        result = UIResult.Loaded(entries(), status.copy(hasFailed = true))
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Not up to date")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        composeRule.onNodeWithText("Last updated", substring = true)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion))
    }
}
