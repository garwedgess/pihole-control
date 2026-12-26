package eu.wedgess.piholecontrol.data.repository

import TestDispatcherProvider
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.api.LocalDnsApiService
import eu.wedgess.piholecontrol.data.model.responses.PiHoleLocalDnsResponseData
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.LocalDnsRecordUpdateEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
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

    @Test
    fun `a record that is gone by the time it is changed is not replaced`() = runTest {
        val hosts = hostsOnThePiHole("10.0.0.2 nas.lan")

        val result = repository.updateLocalDnsRecord(ConnectionEntity.default, moving("10.0.0.1 nas.lan", "10.0.0.9"))

        assertThat(result.exceptionOrNull()).isInstanceOf(PiHoleRequestException.ListChanged::class.java)
        assertThat(hosts).containsExactly("10.0.0.2 nas.lan")
    }

    /** As after leaving a screen whose change has not ended, and changing the record again on return. */
    @Test
    fun `of two changes of one record made at once only the first is made`() = runTest {
        val hosts = hostsOnThePiHole("10.0.0.1 nas.lan")

        val results = listOf("10.0.0.8", "10.0.0.9")
            .map { async { repository.updateLocalDnsRecord(ConnectionEntity.default, moving(hosts.first(), it)) } }
            .awaitAll()

        assertThat(results.map { it.isSuccess }).containsExactly(true, false).inOrder()
        assertThat(hosts).containsExactly("10.0.0.8 nas.lan")
    }

    private fun moving(original: String, ipAddress: String) =
        LocalDnsRecordUpdateEntity(originalValue = original, ipAddress = ipAddress, domain = "nas.lan")

    /** A Pi-hole that takes a moment to answer each call. */
    private fun hostsOnThePiHole(vararg stored: String): Set<String> {
        val hosts = stored.toMutableSet()
        coEvery { api.fetchLocalDnsRecords(any()) } coAnswers {
            delay(1)
            Result.success(responseWith(*hosts.toTypedArray()))
        }
        coEvery { api.addLocalDnsRecord(any(), any()) } coAnswers {
            delay(1)
            hosts += secondArg<String>()
            Result.success(Unit)
        }
        coEvery { api.deleteLocalDnsRecord(any(), any()) } coAnswers {
            delay(1)
            hosts -= secondArg<String>()
            Result.success(Unit)
        }
        return hosts
    }

    private fun responseWith(vararg hosts: String) = PiHoleLocalDnsResponseData(
        PiHoleLocalDnsResponseData.ConfigData(PiHoleLocalDnsResponseData.DnsData(hosts.toList()))
    )
}
