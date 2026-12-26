package eu.wedgess.piholecontrol.presentation.management

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.presentation.changes.ConfirmedChanges
import eu.wedgess.piholecontrol.presentation.changes.ItemChanges
import eu.wedgess.piholecontrol.presentation.changes.ItemKind
import eu.wedgess.piholecontrol.utils.UiText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.TestTimeSource

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PiHoleListingTest {

    private val main = UnconfinedTestDispatcher()
    private val connection = ConnectionEntity.default
    private val reads = mutableListOf<CompletableDeferred<Result<List<String>>>>()

    @Before
    fun setUp() = Dispatchers.setMain(main)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `an item is released only when a read that followed its change is done`() = runTest(main) {
        val listing = listing()
        listing.onConnectionSelected(connection)
        reads.last().complete(Result.success(listOf("old")))

        listing.change(connection, id = 1, noticeIfLeft = { UiText.DynamicString("") }, send = {
            Result.success(Unit)
        }) {}
        // Another read, as for a pull to refresh, replaces the one that the change started.
        listing.refresh()

        assertThat(listing.changing.first()).containsExactly(ItemKey(connection.id, 1))

        reads.last().complete(Result.success(listOf("new")))

        assertThat(listing.changing.first()).isEmpty()
    }

    private fun TestScope.listing() = PiHoleListing(
        scope = backgroundScope,
        timeSource = TestTimeSource(),
        errorTitle = R.string.groups_fetch_error_title,
        fetch = { _, _ -> CompletableDeferred<Result<List<String>>>().also { reads += it }.await() },
        onRefreshFailed = {},
        changes = ItemChanges(ConfirmedChanges(), ItemKind.GROUP)
    )
}
