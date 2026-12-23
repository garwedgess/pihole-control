package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.LocalDnsApiService
import eu.wedgess.piholecontrol.data.model.responses.PiHoleLocalDnsResponseData
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class LocalDnsRepositoryImplTest {

    private val api = mockk<LocalDnsApiService>()
    private val repository = LocalDnsRepositoryImpl(api, TestDispatcherProvider())

    /** The list crashes on two equal rows, and Android then writes the record to the system log. */
    @Test
    fun `a record that was entered twice is listed once`() = runTest {
        coEvery { api.fetchLocalDnsRecords(any()) } returns
            Result.success(responseWith("10.0.0.2 nas.lan", "10.0.0.1 router.lan", "10.0.0.2 nas.lan"))

        val records = repository.fetchLocalDnsRecords(ConnectionEntity.default).getOrThrow()

        assertThat(records.map { it.rawValue }).containsExactly("10.0.0.2 nas.lan", "10.0.0.1 router.lan").inOrder()
    }

    private fun responseWith(vararg hosts: String) = PiHoleLocalDnsResponseData(
        PiHoleLocalDnsResponseData.ConfigData(PiHoleLocalDnsResponseData.DnsData(hosts.toList()))
    )
}
