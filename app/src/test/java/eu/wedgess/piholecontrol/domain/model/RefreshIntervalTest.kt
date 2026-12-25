package eu.wedgess.piholecontrol.domain.model

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class RefreshIntervalTest {

    @Test
    fun `whole seconds in range are converted to milliseconds`() {
        assertThat(RefreshInterval.parseSeconds("1")).isEqualTo(1_000L)
        assertThat(RefreshInterval.parseSeconds("05")).isEqualTo(5_000L)
        assertThat(RefreshInterval.parseSeconds("60")).isEqualTo(60_000L)
    }

    @Test
    fun `anything else is refused`() {
        listOf("", " ", "0", "00", "-1", "61", "1.5", "ten", "5s", "2147483648", "9223372036854775808")
            .forEach { assertWithMessage("'$it'").that(RefreshInterval.parseSeconds(it)).isNull() }
    }

    @Test
    fun `the default is allowed`() {
        assertThat(RefreshInterval.isAllowed(RefreshInterval.DEFAULT_MILLIS)).isTrue()
    }
}
