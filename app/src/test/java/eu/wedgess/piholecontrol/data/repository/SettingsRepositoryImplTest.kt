package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import androidx.datastore.core.DataStore
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.model.UserPreferences
import eu.wedgess.piholecontrol.domain.model.AppThemeEntity
import eu.wedgess.piholecontrol.domain.repository.SettingsRepository
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.MockK
import io.mockk.slot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class SettingsRepositoryImplTest {

    @MockK
    private lateinit var preferences: DataStore<UserPreferences>
    private lateinit var dispatcherProvider: DispatcherProvider
    private lateinit var target: SettingsRepository

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        dispatcherProvider = TestDispatcherProvider()
        target = SettingsRepositoryImpl(preferences, dispatcherProvider)
    }

    @Test
    fun `fetchAllPreferences - preferences data is mapped correctly`() = runTest {
        val userPreferencesFlow = MutableStateFlow(
            UserPreferences.newBuilder()
                .setTheme(UserPreferences.Theme.SYSTEM)
                .setUseDynamicColors(false)
                .setRefreshTime(30_000L)
                .setChangeStatusOnAllConnection(false)
                .build()
        )
        coEvery { preferences.data } returns userPreferencesFlow
        target.fetchAllPreferences().test {
            val result = awaitItem()
            assertThat(result.theme).isEqualTo(AppThemeEntity.SYSTEM)
            assertThat(result.useDynamicColors).isFalse()
            assertThat(result.refreshInterval).isEqualTo(30_000L)
            assertThat(result.multiStatusChange).isFalse()
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `getRefreshInterval - returns the correct refresh interval`() = runTest {
        val userPreferencesFlow = MutableStateFlow(
            UserPreferences.newBuilder()
                .setTheme(UserPreferences.Theme.SYSTEM)
                .setUseDynamicColors(false)
                .setRefreshTime(30_000L)
                .setChangeStatusOnAllConnection(false)
                .build()
        )
        coEvery { preferences.data } returns userPreferencesFlow
        target.getRefreshInterval().test {
            val interval = awaitItem()
            assertThat(interval).isEqualTo(30_000L)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `changeStatusOnAllConnection - returns the correct status`() = runTest {
        val userPreferencesFlow = MutableStateFlow(
            UserPreferences.newBuilder()
                .setTheme(UserPreferences.Theme.SYSTEM)
                .setUseDynamicColors(false)
                .setRefreshTime(30_000L)
                .setChangeStatusOnAllConnection(false)
                .build()
        )
        coEvery { preferences.data } returns userPreferencesFlow
        target.changeStatusOnAllConnection().test {
            val status = awaitItem()
            assertThat(status).isFalse()
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `updateSelectedTheme - updates the theme successfully`() = runTest {
        val userPreferencesFlow = MutableStateFlow(
            UserPreferences.newBuilder()
                .setTheme(UserPreferences.Theme.SYSTEM)
                .setUseDynamicColors(false)
                .setRefreshTime(30_000L)
                .setChangeStatusOnAllConnection(false)
                .build()
        )
        coEvery { preferences.data } returns userPreferencesFlow
        val updateDataLambdaSlot = slot<suspend (UserPreferences) -> UserPreferences>()
        coEvery { preferences.updateData(capture(updateDataLambdaSlot)) } coAnswers {
            val lambda = updateDataLambdaSlot.captured
            userPreferencesFlow.value = lambda(userPreferencesFlow.value)
            userPreferencesFlow.value
        }

        val result = target.updateSelectedTheme(AppThemeEntity.DARK)

        assertThat(result.isSuccess).isTrue()
        coVerify { preferences.updateData(any()) }
        assertThat(userPreferencesFlow.value.theme).isEqualTo(UserPreferences.Theme.DARK)
    }

    @Test
    fun `updateSelectedTheme - handles failure`() = runTest {
        val exception = RuntimeException("Update error")
        coEvery { preferences.updateData(any()) } throws exception

        val result = target.updateSelectedTheme(AppThemeEntity.DARK)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isEqualTo(exception)
        coVerify { preferences.updateData(any()) }
    }

    @Test
    fun `updateDynamicTheme - updates the dynamic theme preference`() = runTest {
        val userPreferencesFlow = MutableStateFlow(
            UserPreferences.newBuilder()
                .setTheme(UserPreferences.Theme.SYSTEM)
                .setUseDynamicColors(false)
                .setRefreshTime(30_000L)
                .setChangeStatusOnAllConnection(false)
                .build()
        )
        coEvery { preferences.data } returns userPreferencesFlow
        val updateDataLambdaSlot = slot<suspend (UserPreferences) -> UserPreferences>()
        coEvery { preferences.updateData(capture(updateDataLambdaSlot)) } coAnswers {
            val lambda = updateDataLambdaSlot.captured
            userPreferencesFlow.value = lambda(userPreferencesFlow.value)
            userPreferencesFlow.value
        }

        val result = target.updateDynamicTheme(true)

        assertThat(result.isSuccess).isTrue()
        coVerify { preferences.updateData(any()) }
    }

    @Test
    fun `updateDynamicTheme - handles failure`() = runTest {
        val exception = RuntimeException("Update error")
        coEvery { preferences.updateData(any()) } throws exception

        val result = target.updateDynamicTheme(true)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isEqualTo(exception)
        coVerify { preferences.updateData(any()) }
    }

    @Test
    fun `updateRefreshInterval - updates the refresh interval`() = runTest {
        val userPreferencesFlow = MutableStateFlow(
            UserPreferences.newBuilder()
                .setTheme(UserPreferences.Theme.SYSTEM)
                .setUseDynamicColors(false)
                .setRefreshTime(30_000L)
                .setChangeStatusOnAllConnection(false)
                .build()
        )
        coEvery { preferences.data } returns userPreferencesFlow
        val updateDataLambdaSlot = slot<suspend (UserPreferences) -> UserPreferences>()
        coEvery { preferences.updateData(capture(updateDataLambdaSlot)) } coAnswers {
            val lambda = updateDataLambdaSlot.captured
            userPreferencesFlow.value = lambda(userPreferencesFlow.value)
            userPreferencesFlow.value
        }

        val result = target.updateRefreshInterval(60_000L)

        assertThat(result.isSuccess).isTrue()
        assertThat(userPreferencesFlow.value.refreshTime).isEqualTo(60_000L)
        coVerify { preferences.updateData(any()) }
    }

    @Test
    fun `updateRefreshInterval - handles failure`() = runTest {
        val exception = RuntimeException("Update error")
        coEvery { preferences.updateData(any()) } throws exception

        val result = target.updateRefreshInterval(60_000L)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isEqualTo(exception)
        coVerify { preferences.updateData(any()) }
    }

    @Test
    fun `updateStatusChangeOnAllConnections - updates the status change preference`() = runTest {
        val userPreferencesFlow = MutableStateFlow(
            UserPreferences.newBuilder()
                .setTheme(UserPreferences.Theme.SYSTEM)
                .setUseDynamicColors(false)
                .setRefreshTime(30_000L)
                .setChangeStatusOnAllConnection(false)
                .build()
        )
        coEvery { preferences.data } returns userPreferencesFlow
        val updateDataLambdaSlot = slot<suspend (UserPreferences) -> UserPreferences>()
        coEvery { preferences.updateData(capture(updateDataLambdaSlot)) } coAnswers {
            val lambda = updateDataLambdaSlot.captured
            userPreferencesFlow.value = lambda(userPreferencesFlow.value)
            userPreferencesFlow.value
        }

        val result = target.updateStatusChangeOnAllConnections(true)

        assertThat(result.isSuccess).isTrue()
        coVerify { preferences.updateData(any()) }
    }

    @Test
    fun `updateStatusChangeOnAllConnections - handles failure`() = runTest {
        val exception = RuntimeException("Update error")
        coEvery { preferences.updateData(any()) } throws exception

        val result = target.updateStatusChangeOnAllConnections(true)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isEqualTo(exception)
        coVerify { preferences.updateData(any()) }
    }

    @Test
    fun `updateRefreshInterval - refuses values out of range and saves nothing`() = runTest {
        listOf(Long.MIN_VALUE, -5_000L, 0L, 999L, 60_001L, Long.MAX_VALUE).forEach { interval ->
            val result = target.updateRefreshInterval(interval)

            assertThat(result.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
        }
        coVerify(exactly = 0) { preferences.updateData(any()) }
    }

    @Test
    fun `a saved interval out of range is read as the default`() = runTest {
        listOf(0L, -1L, 61_000L, Long.MAX_VALUE).forEach { savedInterval ->
            coEvery { preferences.data } returns flowOf(
                UserPreferences.newBuilder().setRefreshTime(savedInterval).build()
            )

            assertThat(target.getRefreshInterval().first()).isEqualTo(5_000L)
            assertThat(target.fetchAllPreferences().first().refreshInterval).isEqualTo(5_000L)
        }
    }
}
