package eu.wedgess.piholecontrol.data.mappers

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.Connection
import eu.wedgess.piholecontrol.data.security.SecretCipher
import eu.wedgess.piholecontrol.data.security.SecretField
import eu.wedgess.piholecontrol.domain.model.CertificateTrust
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.CredentialProblem
import eu.wedgess.piholecontrol.fakes.InMemoryKeys
import io.ktor.http.URLProtocol
import org.junit.Test
import java.util.UUID

class ConnectionMapperTest {

    private val keys = InMemoryKeys()
    private val cipher = SecretCipher(keys)
    private val id = UUID.randomUUID()

    private val row = Connection(
        Id = id,
        Name = "My Pi-hole",
        Protocol = URLProtocol.HTTPS,
        Host = "pi.hole",
        Port = 8443,
        Password = "",
        ApiPath = "/api",
        Sid = "",
        AuthUserName = "admin",
        AuthPassword = "",
        AuthRealm = "",
        TrustAllCerts = true,
        IsDeleted = false,
        Active = true,
        EncryptedPassword = cipher.encrypt("password", id, SecretField.Password),
        EncryptedAuthPassword = cipher.encrypt("proxy password", id, SecretField.ProxyPassword),
        EncryptedSid = null,
        CertificatePolicy = 1,
        CertificateFingerprint = null
    )

    private val entity = ConnectionEntity(
        id = id,
        name = "My Pi-hole",
        protocol = URLProtocol.HTTPS,
        host = "pi.hole",
        port = 8443,
        password = "password",
        apiPath = "/api",
        authUsername = "admin",
        authPassword = "proxy password",
        certificateTrust = CertificateTrust.UserAuthorities,
        needsCertificateReview = true,
        isDeleted = false,
        isActive = true
    )

    @Test
    fun `every field is read, and the passwords are decrypted`() {
        assertThat(row.toEntity(cipher)).isEqualTo(entity)
    }

    @Test
    fun `clear text of an earlier version is not handed out`() {
        val legacy = listOf(
            row.copy(Password = "clear", EncryptedPassword = null),
            row.copy(AuthPassword = "clear", EncryptedAuthPassword = null)
        )

        legacy.forEach {
            assertThat(it.toEntity(cipher))
                .isEqualTo(
                    entity.copy(password = "", authPassword = "", credentialProblem = CredentialProblem.NotYetSecured)
                )
        }
    }

    @Test
    fun `passwords that cannot be decrypted are empty, and the connection says why`() {
        val expected = entity.copy(password = "", authPassword = "", credentialProblem = CredentialProblem.Unreadable)

        // Only the second value is damaged: the first must not be handed out on its own.
        assertThat(row.copy(EncryptedAuthPassword = byteArrayOf(1, 2, 3)).toEntity(cipher)).isEqualTo(expected)
        keys.key = null
        assertThat(row.toEntity(cipher)).isEqualTo(expected)
        keys.isBroken = true
        assertThat(row.toEntity(cipher))
            .isEqualTo(expected.copy(credentialProblem = CredentialProblem.TemporarilyUnavailable))
    }
}
