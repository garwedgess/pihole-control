package eu.wedgess.piholecontrol

import androidx.lifecycle.SavedStateHandle
import androidx.navigation.toRoute
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.spyk
import io.mockk.unmockkStatic
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import kotlin.reflect.KClass

class SavedStateHandleRule : TestWatcher() {

    /** A working handle, of which only the reading of the route is replaced. */
    val savedStateHandleMock: SavedStateHandle = spyk(SavedStateHandle())
    private var currentRoute: Any? = null

    fun setRoute(route: Any) {
        currentRoute = route
    }

    override fun starting(description: Description?) {
        mockkStatic("androidx.navigation.SavedStateHandleKt")
        every { savedStateHandleMock.toRoute(any<KClass<Any>>(), any()) } answers {
            currentRoute ?: error("Route not set. Call setRoute() in your test.")
        }
        super.starting(description)
    }

    override fun finished(description: Description?) {
        unmockkStatic("androidx.navigation.SavedStateHandleKt")
        currentRoute = null
        super.finished(description)
    }
}
