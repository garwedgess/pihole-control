package eu.wedgess.piholecontrol.presentation.connections.modify.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.MainDispatcherRule
import eu.wedgess.piholecontrol.SavedStateHandleRule
import eu.wedgess.piholecontrol.domain.model.CertificateDetails
import eu.wedgess.piholecontrol.domain.model.CertificateInspection
import eu.wedgess.piholecontrol.domain.model.CertificateProblem
import eu.wedgess.piholecontrol.domain.model.CertificateTrust
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.ConnectionInputProblem
import eu.wedgess.piholecontrol.domain.model.CredentialProblem
import eu.wedgess.piholecontrol.domain.usecases.connections.DeleteClearTextPasswordsUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.FetchConnectionByIdUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.InspectCertificateUseCase
import eu.wedgess.piholecontrol.domain.usecases.connections.SaveConnectionUseCase
import eu.wedgess.piholecontrol.presentation.connections.modify.ModifyConnectionsContract
import eu.wedgess.piholecontrol.presentation.connections.modify.model.ModifyConnectionDialogType
import eu.wedgess.piholecontrol.presentation.connections.modify.model.ModifyConnectionDialogType.FailedToSaveConnection
import eu.wedgess.piholecontrol.presentation.navigation.Screens
import io.ktor.http.URLProtocol
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.RelaxedMockK
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.security.cert.CertificateException
import java.util.Date
import java.util.UUID
import javax.net.ssl.SSLHandshakeException

@ExperimentalCoroutinesApi
class ModifyConnectionViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val savedStateHandleRule = SavedStateHandleRule()

    @RelaxedMockK
    private lateinit var fetchConnectionByIdUseCase: FetchConnectionByIdUseCase

    @RelaxedMockK
    private lateinit var saveConnectionUseCase: SaveConnectionUseCase

    @RelaxedMockK
    private lateinit var inspectCertificateUseCase: InspectCertificateUseCase

    @RelaxedMockK
    private lateinit var deleteClearTextPasswordsUseCase: DeleteClearTextPasswordsUseCase

    private lateinit var viewModel: ModifyConnectionViewModel

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
    }

    @Test
    fun `WHEN viewmodel is initialized for adding THEN uiState should emit initial state`() =
        runTest {
            // Given
            savedStateHandleRule.setRoute(Screens.ModifyConnection(null))

            // When
            viewModel = ModifyConnectionViewModel(
                fetchConnectionByIdUseCase,
                saveConnectionUseCase,
                deleteClearTextPasswordsUseCase,
                inspectCertificateUseCase,
                savedStateHandleRule.savedStateHandleMock
            )

            // Then
            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(ModifyConnectionsContract.UiState.initial())
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `GIVEN connectionId WHEN viewmodel is initialized for editing THEN uiState should emit updated state`() =
        runTest {
            // Given
            val connectionId = UUID.randomUUID()
            savedStateHandleRule.setRoute(Screens.ModifyConnection(connectionId.toString()))
            val connection = ConnectionEntity.default.copy(id = connectionId)

            coEvery { fetchConnectionByIdUseCase(connectionId) } returns Result.success(connection)

            // When
            viewModel = ModifyConnectionViewModel(
                fetchConnectionByIdUseCase,
                saveConnectionUseCase,
                deleteClearTextPasswordsUseCase,
                inspectCertificateUseCase,
                savedStateHandleRule.savedStateHandleMock
            )
            viewModel.onEvent(ModifyConnectionsContract.Event.FetchCurrentConnection)

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.currentConnection).isEqualTo(connection)
                assertThat(result.input.name).isEqualTo(connection.name)
                assertThat(result.input.host).isEqualTo(connection.host)
                assertThat(result.input.port).isEqualTo(connection.port.toString())
                assertThat(result.input.protocol).isEqualTo(connection.protocol)
                assertThat(result.input.apiPath).isEqualTo(connection.apiPath)
                assertThat(result.input.authUsername).isEqualTo(connection.authUsername)
                assertThat(result.input.authPassword).isEqualTo(connection.authPassword)
                assertThat(result.input.certificateTrust).isEqualTo(connection.certificateTrust)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnApiPathChanged event is received THEN uiState should update apiPath`() = runTest {
        // Given
        savedStateHandleRule.setRoute(Screens.ModifyConnection(null))
        viewModel = ModifyConnectionViewModel(
            fetchConnectionByIdUseCase,
            saveConnectionUseCase,
            deleteClearTextPasswordsUseCase,
            inspectCertificateUseCase,
            savedStateHandleRule.savedStateHandleMock
        )
        val newApiPath = "/new/api/path"

        // When
        viewModel.onEvent(ModifyConnectionsContract.Event.OnApiPathChanged(newApiPath))
        advanceUntilIdle()

        // Then
        viewModel.uiState.test {
            val result = awaitItem()
            assertThat(result.input.apiPath).isEqualTo(newApiPath)
        }
    }

    @Test
    fun `WHEN OnAuthUsernameChanged event is received THEN uiState should update authUsername`() =
        runTest {
            // Given
            savedStateHandleRule.setRoute(Screens.ModifyConnection(null))
            viewModel = ModifyConnectionViewModel(
                fetchConnectionByIdUseCase,
                saveConnectionUseCase,
                deleteClearTextPasswordsUseCase,
                inspectCertificateUseCase,
                savedStateHandleRule.savedStateHandleMock
            )
            val newAuthUsername = "new_auth_username"

            // When
            viewModel.onEvent(
                ModifyConnectionsContract.Event.OnAuthUsernameChanged(newAuthUsername)
            )

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.input.authUsername).isEqualTo(newAuthUsername)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnAuthPasswordChanged event is received THEN uiState should update authPassword`() =
        runTest {
            // Given
            savedStateHandleRule.setRoute(Screens.ModifyConnection(null))
            viewModel = ModifyConnectionViewModel(
                fetchConnectionByIdUseCase,
                saveConnectionUseCase,
                deleteClearTextPasswordsUseCase,
                inspectCertificateUseCase,
                savedStateHandleRule.savedStateHandleMock
            )
            val newAuthPassword = "new_auth_password"

            // When
            viewModel.onEvent(
                ModifyConnectionsContract.Event.OnAuthPasswordChanged(newAuthPassword)
            )

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.input.authPassword).isEqualTo(newAuthPassword)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnTrustUserAuthoritiesChanged event is received THEN uiState should update it`() =
        runTest {
            // Given
            savedStateHandleRule.setRoute(Screens.ModifyConnection(null))
            viewModel = ModifyConnectionViewModel(
                fetchConnectionByIdUseCase,
                saveConnectionUseCase,
                deleteClearTextPasswordsUseCase,
                inspectCertificateUseCase,
                savedStateHandleRule.savedStateHandleMock
            )
            val newTrustUserAuthorities = true

            // When
            viewModel.onEvent(
                ModifyConnectionsContract.Event.OnTrustUserAuthoritiesChanged(
                    newTrustUserAuthorities
                )
            )

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.input.trustUserAuthorities).isEqualTo(newTrustUserAuthorities)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnToggleAdvancedSettingsChanged event is received THEN uiState should update showAdvancedSettings`() =
        runTest {
            // Given
            savedStateHandleRule.setRoute(Screens.ModifyConnection(null))
            viewModel = ModifyConnectionViewModel(
                fetchConnectionByIdUseCase,
                saveConnectionUseCase,
                deleteClearTextPasswordsUseCase,
                inspectCertificateUseCase,
                savedStateHandleRule.savedStateHandleMock
            )
            val newShowAdvancedSettings = true

            // When
            viewModel.onEvent(
                ModifyConnectionsContract.Event.OnToggleAdvancedSettingsChanged(
                    newShowAdvancedSettings
                )
            )

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.showAdvancedSettings).isEqualTo(newShowAdvancedSettings)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnHostChanged event is received THEN uiState should update host`() = runTest {
        // Given
        savedStateHandleRule.setRoute(Screens.ModifyConnection(null))
        viewModel = ModifyConnectionViewModel(
            fetchConnectionByIdUseCase,
            saveConnectionUseCase,
            deleteClearTextPasswordsUseCase,
            inspectCertificateUseCase,
            savedStateHandleRule.savedStateHandleMock
        )
        val newHost = "new_host"

        // When
        viewModel.onEvent(ModifyConnectionsContract.Event.OnHostChanged(newHost))

        // Then
        viewModel.uiState.test {
            val result = awaitItem()
            assertThat(result.input.host).isEqualTo(newHost)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `WHEN OnNameChanged event is received THEN uiState should update name`() = runTest {
        // Given
        savedStateHandleRule.setRoute(Screens.ModifyConnection(null))
        viewModel = ModifyConnectionViewModel(
            fetchConnectionByIdUseCase,
            saveConnectionUseCase,
            deleteClearTextPasswordsUseCase,
            inspectCertificateUseCase,
            savedStateHandleRule.savedStateHandleMock
        )
        val newName = "new_name"

        // When
        viewModel.onEvent(ModifyConnectionsContract.Event.OnNameChanged(newName))

        // Then
        viewModel.uiState.test {
            val result = awaitItem()
            assertThat(result.input.name).isEqualTo(newName)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `WHEN OnPortChanged event is received THEN uiState should update port`() = runTest {
        // Given
        savedStateHandleRule.setRoute(Screens.ModifyConnection(null))
        viewModel = ModifyConnectionViewModel(
            fetchConnectionByIdUseCase,
            saveConnectionUseCase,
            deleteClearTextPasswordsUseCase,
            inspectCertificateUseCase,
            savedStateHandleRule.savedStateHandleMock
        )
        val newPort = 8080.toString()

        // When
        viewModel.onEvent(ModifyConnectionsContract.Event.OnPortChanged(newPort))

        // Then
        viewModel.uiState.test {
            val result = awaitItem()
            assertThat(result.input.port).isEqualTo(newPort)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `WHEN OnProtocolChanged event is received THEN uiState should update protocol and port`() =
        runTest {
            // Given
            savedStateHandleRule.setRoute(Screens.ModifyConnection(null))
            viewModel = ModifyConnectionViewModel(
                fetchConnectionByIdUseCase,
                saveConnectionUseCase,
                deleteClearTextPasswordsUseCase,
                inspectCertificateUseCase,
                savedStateHandleRule.savedStateHandleMock
            )
            val newProtocol = URLProtocol.HTTPS

            // When
            viewModel.onEvent(ModifyConnectionsContract.Event.OnProtocolChanged(newProtocol))

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.input.protocol).isEqualTo(newProtocol)
                assertThat(result.input.port).isEqualTo(newProtocol.defaultPort.toString())
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnPasswordFieldVisibilityChanged event is received THEN uiState should update apiKeyPasswordVisible`() =
        runTest {
            // Given
            savedStateHandleRule.setRoute(Screens.ModifyConnection(null))
            viewModel = ModifyConnectionViewModel(
                fetchConnectionByIdUseCase,
                saveConnectionUseCase,
                deleteClearTextPasswordsUseCase,
                inspectCertificateUseCase,
                savedStateHandleRule.savedStateHandleMock
            )
            val newVisibility = true

            // When
            viewModel.onEvent(
                ModifyConnectionsContract.Event.OnPasswordFieldVisibilityChanged(
                    newVisibility
                )
            )

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.passwordVisible).isEqualTo(newVisibility)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnBasicPasswordFieldVisibilityChanged THEN uiState should update basicAuthPasswordVisible`() =
        runTest {
            // Given
            savedStateHandleRule.setRoute(Screens.ModifyConnection(null))
            viewModel = ModifyConnectionViewModel(
                fetchConnectionByIdUseCase,
                saveConnectionUseCase,
                deleteClearTextPasswordsUseCase,
                inspectCertificateUseCase,
                savedStateHandleRule.savedStateHandleMock
            )
            val newVisibility = true

            // When
            viewModel.onEvent(
                ModifyConnectionsContract.Event.OnBasicPasswordFieldVisibilityChanged(
                    newVisibility
                )
            )

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.basicAuthPasswordVisible).isEqualTo(newVisibility)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `WHEN OnPasswordChanged with valid password THEN uiState should update password without error`() =
        runTest {
            // Given
            savedStateHandleRule.setRoute(Screens.ModifyConnection(null))
            viewModel = ModifyConnectionViewModel(
                fetchConnectionByIdUseCase,
                saveConnectionUseCase,
                deleteClearTextPasswordsUseCase,
                inspectCertificateUseCase,
                savedStateHandleRule.savedStateHandleMock
            )
            val validPassword = "validPassword"

            // When
            viewModel.onEvent(ModifyConnectionsContract.Event.OnPasswordChanged(validPassword))

            // Then
            viewModel.uiState.test {
                val result = awaitItem()
                assertThat(result.input.password).isEqualTo(validPassword)
                assertThat(result.problems).isEmpty()
                cancelAndConsumeRemainingEvents()
            }
        }

    private fun form(connectionId: UUID? = null): ModifyConnectionViewModel {
        savedStateHandleRule.setRoute(Screens.ModifyConnection(connectionId?.toString()))
        return ModifyConnectionViewModel(
            fetchConnectionByIdUseCase,
            saveConnectionUseCase,
            deleteClearTextPasswordsUseCase,
            inspectCertificateUseCase,
            savedStateHandleRule.savedStateHandleMock
        )
    }

    @Test
    fun `an invalid port stays as typed, is explained and cannot be saved`() = runTest {
        val form = form()

        listOf(
            "" to ConnectionInputProblem.PortBlank,
            "80a" to ConnectionInputProblem.PortNotANumber,
            "99999" to ConnectionInputProblem.PortOutOfRange
        ).forEach { (port, problem) ->
            form.onEvent(ModifyConnectionsContract.Event.OnPortChanged(port))
            form.onEvent(ModifyConnectionsContract.Event.SaveConnection)

            assertThat(form.uiState.value.input.port).isEqualTo(port)
            assertThat(form.uiState.value.problems).containsExactly(problem)
            assertThat(form.uiState.value.canSave).isFalse()
        }
        coVerify(exactly = 0) { saveConnectionUseCase(any(), any(), any()) }

        form.onEvent(ModifyConnectionsContract.Event.OnPortChanged("8080"))
        assertThat(form.uiState.value.canSave).isTrue()
    }

    @Test
    fun `the saved connection is read once, so that typed text stays when the screen is made again`() = runTest {
        val saved = ConnectionEntity.default.copy(id = UUID.randomUUID())
        coEvery { fetchConnectionByIdUseCase(saved.id) } returns Result.success(saved)
        val form = form(saved.id)
        assertThat(form.uiState.value.canSave).isFalse()
        form.onEvent(ModifyConnectionsContract.Event.FetchCurrentConnection)
        form.onEvent(ModifyConnectionsContract.Event.OnNameChanged("New name"))

        form.onEvent(ModifyConnectionsContract.Event.FetchCurrentConnection)

        assertThat(form.uiState.value.input.name).isEqualTo("New name")
        assertThat(form.uiState.value.currentConnection).isEqualTo(saved)
    }

    @Test
    fun `a connection that is gone does not crash the screen, and nothing can be saved`() = runTest {
        coEvery { fetchConnectionByIdUseCase(any()) } returns Result.failure(NullPointerException())
        val form = form(UUID.randomUUID())

        form.onEvent(ModifyConnectionsContract.Event.FetchCurrentConnection)
        assertThat(form.uiState.value.dialogType).isInstanceOf(FailedToSaveConnection::class.java)
        form.onEvent(ModifyConnectionsContract.Event.OnDismissDialog)

        assertThat(form.uiState.value.canSave).isFalse()
    }

    @Test
    fun `deleting an old password reads the connection again and keeps what was typed`() = runTest {
        val id = UUID.randomUUID()
        val unsecured = ConnectionEntity.default.copy(id = id, credentialProblem = CredentialProblem.NotYetSecured)
        val cleared = unsecured.copy(credentialProblem = null)
        savedStateHandleRule.setRoute(Screens.ModifyConnection(id.toString()))
        coEvery { fetchConnectionByIdUseCase(id) } returnsMany listOf(
            Result.success(unsecured),
            Result.success(cleared)
        )
        coEvery { deleteClearTextPasswordsUseCase(id) } returns Result.success(Unit)
        viewModel = ModifyConnectionViewModel(
            fetchConnectionByIdUseCase,
            saveConnectionUseCase,
            deleteClearTextPasswordsUseCase,
            inspectCertificateUseCase,
            savedStateHandleRule.savedStateHandleMock
        )
        viewModel.onEvent(ModifyConnectionsContract.Event.FetchCurrentConnection)
        viewModel.onEvent(ModifyConnectionsContract.Event.OnPasswordChanged("typed"))

        viewModel.onEvent(ModifyConnectionsContract.Event.DeleteClearTextPasswordsConfirmed)

        coVerify(exactly = 1) { deleteClearTextPasswordsUseCase(id) }
        assertThat(viewModel.uiState.value.currentConnection).isEqualTo(cleared)
        assertThat(viewModel.uiState.value.input.password).isEqualTo("typed")
    }

    @Test
    fun `an old password that could not be deleted is reported`() = runTest {
        val id = UUID.randomUUID()
        savedStateHandleRule.setRoute(Screens.ModifyConnection(id.toString()))
        coEvery { deleteClearTextPasswordsUseCase(id) } returns Result.failure(IllegalStateException())
        viewModel = ModifyConnectionViewModel(
            fetchConnectionByIdUseCase,
            saveConnectionUseCase,
            deleteClearTextPasswordsUseCase,
            inspectCertificateUseCase,
            savedStateHandleRule.savedStateHandleMock
        )

        viewModel.onEvent(ModifyConnectionsContract.Event.DeleteClearTextPasswordsConfirmed)

        assertThat(viewModel.uiState.value.dialogType)
            .isEqualTo(ModifyConnectionDialogType.FailedToDeleteClearTextPasswords)
    }

    @Test
    fun `an old password is deleted only after being asked`() = runTest {
        savedStateHandleRule.setRoute(Screens.ModifyConnection(UUID.randomUUID().toString()))
        viewModel = ModifyConnectionViewModel(
            fetchConnectionByIdUseCase,
            saveConnectionUseCase,
            deleteClearTextPasswordsUseCase,
            inspectCertificateUseCase,
            savedStateHandleRule.savedStateHandleMock
        )

        viewModel.onEvent(ModifyConnectionsContract.Event.DeleteClearTextPasswords)

        assertThat(viewModel.uiState.value.dialogType)
            .isEqualTo(ModifyConnectionDialogType.ConfirmDeleteClearTextPasswords)
        coVerify(exactly = 0) { deleteClearTextPasswordsUseCase(any()) }
    }

    private fun inspectionOf(fingerprint: String) = CertificateInspection(
        CertificateDetails(fingerprint, "CN=pi.hole", "CN=pi.hole", Date(0), Date(0), emptyList()),
        CertificateProblem.UntrustedIssuer
    )

    private fun httpsForm(): ModifyConnectionViewModel = form().apply {
        onEvent(ModifyConnectionsContract.Event.OnProtocolChanged(URLProtocol.HTTPS))
        onEvent(ModifyConnectionsContract.Event.OnHostChanged("pihole.lan"))
    }

    @Test
    fun `looking at a certificate shows it for the address in the form, and approves nothing`() = runTest {
        coEvery { inspectCertificateUseCase("pihole.lan", 443) } returns Result.success(inspectionOf("first"))
        val form = httpsForm()

        form.onEvent(ModifyConnectionsContract.Event.InspectCertificate)
        advanceUntilIdle()

        assertThat(form.uiState.value.dialogType).isEqualTo(
            ModifyConnectionDialogType.CertificateReview("pihole.lan:443", inspectionOf("first"), null)
        )
        assertThat(form.uiState.value.input.certificateTrust).isEqualTo(CertificateTrust.Standard)
        coVerify(exactly = 0) { saveConnectionUseCase(any(), any(), any()) }
    }

    @Test
    fun `an approval can be taken back, and a replacement is shown beside the one approved before`() = runTest {
        coEvery { inspectCertificateUseCase(any(), any()) } returns Result.success(inspectionOf("second"))
        val form = httpsForm()
        form.onEvent(ModifyConnectionsContract.Event.OnCertificateApproved("first"))
        assertThat(form.uiState.value.input.certificateTrust).isEqualTo(CertificateTrust.Approved("first"))

        form.onEvent(ModifyConnectionsContract.Event.InspectCertificate)
        advanceUntilIdle()

        val review = form.uiState.value.dialogType as ModifyConnectionDialogType.CertificateReview
        assertThat(review.approvedBefore).isEqualTo("first")
        assertThat(form.uiState.value.input.certificateTrust).isEqualTo(CertificateTrust.Approved("first"))

        form.onEvent(ModifyConnectionsContract.Event.OnCertificateForgotten)
        assertThat(form.uiState.value.input.certificateTrust).isEqualTo(CertificateTrust.Standard)
    }

    /** What was read belongs to the address that was in the form then. */
    @Test
    fun `a certificate that arrives after the address was changed is not shown`() = runTest {
        coEvery { inspectCertificateUseCase(any(), any()) } coAnswers {
            delay(1_000)
            Result.success(inspectionOf("first"))
        }
        val form = httpsForm()
        form.onEvent(ModifyConnectionsContract.Event.InspectCertificate)

        form.onEvent(ModifyConnectionsContract.Event.OnHostChanged("other.lan"))
        advanceUntilIdle()

        assertThat(form.uiState.value.dialogType).isEqualTo(ModifyConnectionDialogType.None)
    }

    @Test
    fun `without HTTPS there is no certificate to look at`() = runTest {
        val form = form()
        form.onEvent(ModifyConnectionsContract.Event.OnHostChanged("pihole.lan"))

        form.onEvent(ModifyConnectionsContract.Event.InspectCertificate)
        advanceUntilIdle()

        coVerify(exactly = 0) { inspectCertificateUseCase(any(), any()) }
    }

    @Test
    fun `an address that cannot be used is not looked at`() = runTest {
        val form = httpsForm()
        form.onEvent(ModifyConnectionsContract.Event.OnHostChanged("http://pihole.lan"))

        form.onEvent(ModifyConnectionsContract.Event.InspectCertificate)
        advanceUntilIdle()

        coVerify(exactly = 0) { inspectCertificateUseCase(any(), any()) }
    }

    @Test
    fun `the approved certificate itself is not called a replacement`() = runTest {
        coEvery { inspectCertificateUseCase(any(), any()) } returns Result.success(inspectionOf("first"))
        val form = httpsForm()
        form.onEvent(ModifyConnectionsContract.Event.OnCertificateApproved("first"))

        form.onEvent(ModifyConnectionsContract.Event.InspectCertificate)
        advanceUntilIdle()

        val review = form.uiState.value.dialogType as ModifyConnectionDialogType.CertificateReview
        assertThat(review.approvedBefore).isNull()
    }

    @Test
    fun `a certificate that cannot be read is reported, and a refused one can be looked at`() = runTest {
        val refusal = SSLHandshakeException("").apply { initCause(CertificateException()) }
        coEvery { inspectCertificateUseCase(any(), any()) } returns Result.failure(IOException())
        coEvery { saveConnectionUseCase(any(), any(), any()) } returns Result.failure(refusal)
        val form = httpsForm()

        form.onEvent(ModifyConnectionsContract.Event.InspectCertificate)
        advanceUntilIdle()
        val unreadable = form.uiState.value.dialogType as FailedToSaveConnection
        assertThat(unreadable.offersCertificate).isFalse()

        form.onEvent(ModifyConnectionsContract.Event.SaveConnection)
        advanceUntilIdle()
        val refused = form.uiState.value.dialogType as FailedToSaveConnection
        assertThat(refused.offersCertificate).isTrue()
    }

    @Test
    fun `what was typed for a new connection is still there after the process ended, without passwords`() = runTest {
        form().run {
            onEvent(ModifyConnectionsContract.Event.OnNameChanged("Home"))
            onEvent(ModifyConnectionsContract.Event.OnHostChanged("pi.example"))
            onEvent(ModifyConnectionsContract.Event.OnPasswordChanged("typed-secret"))
            onEvent(ModifyConnectionsContract.Event.OnAuthPasswordChanged("proxy-secret"))
        }
        val kept = savedStateHandleRule.savedStateHandleMock.let { handle -> handle.keys().map { handle.get<Any>(it) } }

        val restored = form().uiState.value

        assertThat(kept).containsNoneOf("typed-secret", "proxy-secret")
        assertThat(restored.input.name).isEqualTo("Home")
        assertThat(restored.input.host).isEqualTo("pi.example")
        assertThat(restored.input.password).isEmpty()
        assertThat(restored.input.authPassword).isEmpty()
        assertThat(restored.isPasswordNotKept).isTrue()
    }

    @Test
    fun `an edit of a saved connection comes back with the saved password if neither it nor the address changed`() =
        runTest {
            val saved = ConnectionEntity.default.copy(host = "pi.example", password = "stored-secret")
            coEvery { fetchConnectionByIdUseCase(saved.id) } returns Result.success(saved)
            form(saved.id).run {
                onEvent(ModifyConnectionsContract.Event.FetchCurrentConnection)
                onEvent(ModifyConnectionsContract.Event.OnNameChanged("Renamed"))
            }

            val restored = form(saved.id).also { it.onEvent(ModifyConnectionsContract.Event.FetchCurrentConnection) }
                .uiState.value

            assertThat(restored.input.name).isEqualTo("Renamed")
            assertThat(restored.input.password).isEqualTo("stored-secret")
            assertThat(restored.isPasswordNotKept).isFalse()
        }

    @Test
    fun `the saved password is not put back for another address or over a new one`() = runTest {
        val saved = ConnectionEntity.default.copy(host = "pi.example", password = "stored-secret")
        coEvery { fetchConnectionByIdUseCase(saved.id) } returns Result.success(saved)

        fun restoredAfter(edit: ModifyConnectionsContract.Event): ModifyConnectionsContract.UiState {
            form(saved.id).run {
                onEvent(ModifyConnectionsContract.Event.FetchCurrentConnection)
                onEvent(edit)
            }
            return form(saved.id).also { it.onEvent(ModifyConnectionsContract.Event.FetchCurrentConnection) }
                .uiState.value
        }

        listOf(
            ModifyConnectionsContract.Event.OnHostChanged("other.example"),
            ModifyConnectionsContract.Event.OnPasswordChanged("new-secret")
        ).forEach { edit ->
            val restored = restoredAfter(edit)
            assertThat(restored.input.password).isEmpty()
            assertThat(restored.isPasswordNotKept).isTrue()
            forgetWhatWasTyped()
        }
    }

    private fun forgetWhatWasTyped() {
        val handle = savedStateHandleRule.savedStateHandleMock
        handle.keys().toList().forEach { handle.remove<Any>(it) }
    }
}
