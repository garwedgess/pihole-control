package eu.wedgess.piholecontrol.presentation.connections

import android.app.Activity
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.pressBackUnconditionally
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import eu.wedgess.piholecontrol.presentation.connections.initial.InitialConnectionActivity
import eu.wedgess.piholecontrol.presentation.splash.SplashActivity
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Needs an app without a connection, as after installing it. */
@RunWith(AndroidJUnit4::class)
class FirstRunTest {

    @Test
    fun backOnTheFirstConnectionLeavesTheApp() {
        ActivityScenario.launch(SplashActivity::class.java).use {
            assertTrue("the first connection is asked for", eventually { resumed() is InitialConnectionActivity })

            pressBackUnconditionally()

            assertTrue("nothing of the app is left open", eventually { openActivities().isEmpty() })
        }
    }

    private fun resumed(): Activity? = activitiesIn(Stage.RESUMED).firstOrNull()

    private fun openActivities() = Stage.entries.filter { it != Stage.DESTROYED }.flatMap(::activitiesIn)

    private fun activitiesIn(stage: Stage): Collection<Activity> {
        var activities: Collection<Activity> = emptyList()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            activities = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(stage)
        }
        return activities
    }

    private fun eventually(condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + PATIENCE_MILLIS
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(POLL_MILLIS)
        }
        return condition()
    }

    private companion object {
        const val PATIENCE_MILLIS = 15_000L
        const val POLL_MILLIS = 100L
    }
}
