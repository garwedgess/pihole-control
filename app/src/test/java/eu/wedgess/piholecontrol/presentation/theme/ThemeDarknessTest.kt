package eu.wedgess.piholecontrol.presentation.theme

import android.content.Context
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ThemeDarknessTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `dynamic colours are recognised as dark or light`() {
        assertThat(dynamicDarkColorScheme(context).isDark).isTrue()
        assertThat(dynamicLightColorScheme(context).isDark).isFalse()
    }
}
