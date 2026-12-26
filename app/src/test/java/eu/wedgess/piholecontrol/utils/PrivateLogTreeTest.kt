package eu.wedgess.piholecontrol.utils

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog
import timber.log.Timber
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class PrivateLogTreeTest {

    @After
    fun tearDown() = Timber.uprootAll()

    @Test
    fun `an exception is logged by type and place, without its message or the messages of its causes`() {
        Timber.plant(PrivateLogTree(Log.VERBOSE))
        val error = IOException("GET http://pi.hole/api?sid=marker", IllegalStateException("body: marker"))

        Timber.e(error, "Failed to fetch status")

        val log = log()
        assertThat(log).contains("Failed to fetch status\njava.io.IOException\n\tat ")
        assertThat(log).contains("Caused by: java.lang.IllegalStateException\n\tat ")
        assertThat(log).contains("PrivateLogTreeTest")
        assertThat(log).doesNotContain("marker")
    }

    @Test
    fun `an exception without a message of our own is logged the same way`() {
        Timber.plant(PrivateLogTree(Log.VERBOSE))

        Timber.w(IOException("marker"))

        assertThat(log()).contains("java.io.IOException\n\tat ")
        assertThat(log()).doesNotContain("marker")
    }

    @Test
    fun `an exception whose text changes between reads cannot slip through`() {
        Timber.plant(PrivateLogTree(Log.VERBOSE))
        var reads = 0
        val error = object : IOException() {
            override val message: String get() = "marker ${reads++}"
        }

        Timber.e(error, "Failed")

        assertThat(log()).contains("\tat ")
        assertThat(log()).doesNotContain("marker")
    }

    @Test
    fun `entries below the minimum priority are dropped`() {
        Timber.plant(PrivateLogTree(Log.WARN))

        Timber.v("quiet verbose")
        Timber.d("quiet debug")
        Timber.i("quiet info")
        Timber.w("loud warning")

        assertThat(log()).doesNotContain("quiet")
        assertThat(log()).contains("loud warning")
    }

    /** Long entries reach the log one line at a time, so read them together. */
    private fun log(): String = ShadowLog.getLogs().joinToString("\n") { it.msg + (it.throwable ?: "") }
}
