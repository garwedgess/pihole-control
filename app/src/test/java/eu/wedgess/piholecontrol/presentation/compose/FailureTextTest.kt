package eu.wedgess.piholecontrol.presentation.compose

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import eu.wedgess.piholecontrol.utils.UiText
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.net.SocketTimeoutException

@RunWith(RobolectricTestRunner::class)
class FailureTextTest {

    @Test
    fun `the words of an unexpected exception are never shown`() {
        val text = IllegalStateException("/data/user/0/app.db: token=abc").toFailureText()

        assertThat(text).isEqualTo(UiText.StringResource(R.string.all_error_msg_unknown))
    }

    @Test
    fun `the explanation of the Pi-hole for refusing a change is shown`() {
        val text = PiHoleRequestException.ChangeRefused("Missing ']'").toFailureText()

        assertThat(text).isEqualTo(UiText.DynamicString("Missing ']'"))
    }

    @Test
    fun `failures that say what was changed keep saying it`() {
        val lost = PiHoleRequestException.OutcomeUnknown(IOException())
        val cases = mapOf(
            lost to R.string.failure_outcome_unknown,
            PiHoleRequestException.ChangeRefused("") to R.string.failure_change_refused,
            PiHoleRequestException.UnexpectedAnswer("", isAboutChange = true) to R.string.failure_outcome_unknown,
            PiHoleRequestException.OriginalNotRemoved(lost) to R.string.failure_original_removal_unconfirmed,
            PiHoleRequestException.OriginalNotRemoved(IOException()) to R.string.failure_original_not_removed,
            PiHoleRequestException.OriginalNotRemoved(
                PiHoleRequestException.UnexpectedAnswer("", isAboutChange = true)
            ) to R.string.failure_original_removal_unconfirmed,
            PiHoleRequestException.GroupsNotSaved(null, IOException()) to R.string.failure_rule_groups_unconfirmed,
            PiHoleRequestException.DefaultGroupOff() to R.string.failure_default_group_off
        )

        cases.forEach { (failure, message) ->
            assertThat(failure.toFailureText()).isEqualTo(UiText.StringResource(message))
        }
    }

    @Test
    fun `a failure to connect promises no other try`() {
        val text = PiHoleRequestException.Unreachable(SocketTimeoutException()).toFailureText()

        assertThat(text).isEqualTo(UiText.StringResource(R.string.failure_timed_out))
    }

    @Test
    fun `a reason inside a message is put into words with it`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val message = UiText.StringResourceWithArgs(
            R.string.filters_toast_rule_add_failed,
            "Home",
            UiText.StringResource(R.string.failure_unreachable)
        )

        assertThat(message.asString(context))
            .isEqualTo("Failed to add filter rule to Home: The Pi-hole cannot be reached.")
    }
}
