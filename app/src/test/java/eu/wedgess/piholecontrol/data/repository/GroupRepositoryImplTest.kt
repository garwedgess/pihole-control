package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.GroupApiService
import eu.wedgess.piholecontrol.data.model.responses.PiHoleGroupsResponseData
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.repository.GroupRepository
import eu.wedgess.piholecontrol.initThreeTen
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class GroupRepositoryImplTest {

    @MockK
    private lateinit var apiService: GroupApiService
    private lateinit var dispatcherProvider: DispatcherProvider
    private lateinit var target: GroupRepository

    @Before
    fun setUp() {
        initThreeTen()
        MockKAnnotations.init(this)
        dispatcherProvider = TestDispatcherProvider()
        target = GroupRepositoryImpl(apiService, dispatcherProvider)
    }

    @Test
    fun `fetchAllGroups with connection - should invoke API and return success`() =
        runTest {
            val activeConnection = ConnectionEntity.default
            val mockResponse = PiHoleGroupsResponseData(
                groups = listOf(
                    PiHoleGroupsResponseData.GroupData(
                        name = "Test",
                        comment = "comment",
                        enabled = true,
                        id = 1,
                        dateAdded = 12324324211L,
                        dateModified = 12324324211L
                    )
                )
            )
            coEvery {
                apiService.fetchAllGroups(activeConnection)
            } returns Result.success(mockResponse)

            val result = target.fetchAllGroups(activeConnection)

            assertThat(result.isSuccess).isTrue()
            val groups = result.getOrNull()
            assertThat(groups).isNotNull()
            assertThat(groups).hasSize(1)
            coVerify {
                apiService.fetchAllGroups(activeConnection)
            }
        }

    @Test
    fun `fetchAllGroups with connection - should invoke API and return failure`() =
        runTest {
            val activeConnection = ConnectionEntity.default
            val exception = RuntimeException("API error")
            coEvery {
                apiService.fetchAllGroups(activeConnection)
            } returns Result.failure(exception)

            val result = target.fetchAllGroups(activeConnection)

            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isEqualTo(exception)
            coVerify {
                apiService.fetchAllGroups(activeConnection)
            }
        }
}
