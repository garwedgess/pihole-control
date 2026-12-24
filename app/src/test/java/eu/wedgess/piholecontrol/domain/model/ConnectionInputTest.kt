package eu.wedgess.piholecontrol.domain.model

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import eu.wedgess.piholecontrol.data.extensions.fetchBaseRequestInfo
import eu.wedgess.piholecontrol.domain.model.ConnectionInputProblem.ApiPathInvalid
import eu.wedgess.piholecontrol.domain.model.ConnectionInputProblem.HostBlank
import eu.wedgess.piholecontrol.domain.model.ConnectionInputProblem.HostInvalid
import eu.wedgess.piholecontrol.domain.model.ConnectionInputProblem.NameBlank
import eu.wedgess.piholecontrol.domain.model.ConnectionInputProblem.PortBlank
import eu.wedgess.piholecontrol.domain.model.ConnectionInputProblem.PortNotANumber
import eu.wedgess.piholecontrol.domain.model.ConnectionInputProblem.PortOutOfRange
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.URLProtocol
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Test
import java.util.UUID

/** PHC-013. */
class ConnectionInputTest {

    private val id = UUID.randomUUID()
    private val valid = ConnectionInput(ConnectionEntity.default)

    private fun ConnectionInput.connection(): ConnectionEntity {
        val validation = validate(id)
        assertWithMessage("$host $port $apiPath").that(validation)
            .isInstanceOf(ConnectionInputValidation.Valid::class.java)
        return (validation as ConnectionInputValidation.Valid).connection
    }

    private fun ConnectionInput.problems() =
        (validate(id) as? ConnectionInputValidation.Invalid)?.problems.orEmpty()

    // Host

    @Test
    fun `names and addresses that people use are accepted as they were typed`() {
        listOf(
            "raspberrypi", "pi.hole", "PI.Hole", "pihole.example.com", "raspberrypi.local", "my-pi_hole.lan", "nas2",
            "3com", "pi.hole.", "pihole.lan.",
            "192.168.1.1", "192.168.1.250", "192.168.1.251", "192.168.1.252", "192.168.1.253", "192.168.1.254",
            "192.168.1.255", "10.0.0.0", "127.0.0.1", "localhost", "fd00::53", "::1", "2001:db8::1", "1.pool.example"
        ).forEach { host ->
            assertThat(valid.copy(host = host).connection().host).isEqualTo(host)
        }
    }

    @Test
    fun `an address is kept in the form that can be connected to`() {
        mapOf(
            " pi.hole " to "pi.hole",
            "[fd00::53]" to "fd00::53",
            "[::1]" to "::1",
            "FD00:0:0:0:0:0:0:53" to "fd00::53",
            "münchen.example" to "xn--mnchen-3ya.example",
            "例え.テスト" to "xn--r8jz45g.xn--zckzah"
        ).forEach { (typed, host) ->
            assertThat(valid.copy(host = typed).connection().host).isEqualTo(host)
        }
    }

    @Test
    fun `what is not only a host is refused`() {
        listOf(
            "http://pi.hole", "https://pi.hole/admin", "ftp://pi.hole", "pi.hole/admin", "pi.hole:8080", "pi.hole?a=b",
            "pi.hole#top", "admin:secret@pi.hole", "admin@pi.hole", "pi hole", "pi.hole\\admin", "pi%2Fhole",
            "pi%2ehole", "pi..hole", ".pi.hole", "a".repeat(64), "[pi.hole]", "[fd00::53", "fd00::53]", "[fd00::53]:80",
            "fd00:::53", "fe80::1%wlan0", "256.1.1.1", "192.168.1", "192.168.1.1.1", "192.168.001.001", "3232235777",
            "192.168.1.", "pi\nhole", "pi\u0000hole"
        ).forEach { host ->
            assertWithMessage(host).that(valid.copy(host = host).problems()).containsExactly(HostInvalid)
        }
    }

    // Port

    @Test
    fun `each port from 1 to 65535 is accepted`() {
        listOf("1", "80", "443", "8080", "65535", " 8080 ", "0080").forEach { port ->
            assertThat(valid.copy(port = port).connection().port).isEqualTo(port.trim().toInt())
        }
    }

    @Test
    fun `an unfinished or impossible port is a problem that has a name, and never a crash or another port`() {
        val problems = mapOf(
            PortBlank to listOf("", " ", "\t"),
            PortNotANumber to listOf("80a", "8 0", "-1", "+80", "8.0", "http", "0x50", "\u0668\u0660"),
            PortOutOfRange to listOf("0", "65536", "99999", "2147483648", "9".repeat(100))
        )
        problems.forEach { (problem, ports) ->
            ports.forEach { port ->
                assertWithMessage(port).that(valid.copy(port = port).problems()).containsExactly(problem)
            }
        }
    }

    @Test
    fun `another protocol brings its port, unless the user chose one`() {
        val https = valid.copy(port = "80").withProtocol(URLProtocol.HTTPS)

        assertThat(https.port).isEqualTo("443")
        assertThat(https.withProtocol(URLProtocol.HTTP).port).isEqualTo("80")
        listOf("8443", "", "80a").forEach { port ->
            assertThat(valid.copy(port = port).withProtocol(URLProtocol.HTTPS).port).isEqualTo(port)
        }
    }

    // API path

    @Test
    fun `an API path has one slash before each part, and none at the end`() {
        mapOf(
            "/api" to "/api",
            "api" to "/api",
            "/api/" to "/api",
            " /pihole//api " to "/pihole/api",
            "/a b/api" to "/a%20b/api",
            "/a%20b/api" to "/a%20b/api",
            "" to "",
            "/" to ""
        ).forEach { (typed, apiPath) ->
            assertThat(valid.copy(apiPath = typed).connection().apiPath).isEqualTo(apiPath)
        }
    }

    @Test
    fun `an API path cannot change another part of the URL`() {
        listOf(
            "/api?x=1", "/api#x", "http://other.example/api", "/a/../b", "/a/./b", "..", ".", "/api/..", "/a/%2e%2e/b",
            "/api\\x"
        ).forEach { path ->
            assertWithMessage(path).that(valid.copy(apiPath = path).problems()).containsExactly(ApiPathInvalid)
        }
    }

    // All together

    @Test
    fun `all problems are reported at once`() {
        val input = valid.copy(name = " ", host = "", port = "", apiPath = "?")

        assertThat(input.problems()).containsExactly(NameBlank, HostBlank, PortBlank, ApiPathInvalid)
    }

    @Test
    fun `everything else is kept as typed, and a Pi-hole without a password is allowed`() {
        val input = ConnectionInput(
            name = " Home ",
            protocol = URLProtocol.HTTPS,
            host = "pi.hole",
            port = "8443",
            password = " pass word ",
            apiPath = "/api",
            authUsername = "admin",
            authPassword = " secret ",
            authRealm = "realm",
            trustAllCerts = true
        )

        val connection = input.connection()

        assertThat(connection).isEqualTo(
            ConnectionEntity(
                id = id,
                name = "Home",
                protocol = URLProtocol.HTTPS,
                host = "pi.hole",
                port = 8443,
                password = " pass word ",
                apiPath = "/api",
                authUsername = "admin",
                authPassword = " secret ",
                authRealm = "realm",
                trustAllCerts = true,
                isDeleted = false,
                isActive = false
            )
        )
        assertThat(ConnectionInput(connection).connection()).isEqualTo(connection)
        assertThat(input.copy(password = "").connection().password).isEmpty()
    }

    @Test
    fun `no password is in what could be logged`() {
        val input = valid.copy(password = "secret-1", authPassword = "secret-2")

        assertThat(input.toString()).doesNotContain("secret")
        assertThat(input.validate(id).toString()).doesNotContain("secret")
    }

    @Test
    fun `the address of a request consists of exactly what was entered`() = runTest {
        mapOf(
            valid.copy(host = "raspberrypi", port = "80") to "http://raspberrypi/api/auth",
            valid.copy(host = "192.168.1.250", port = "8080") to "http://192.168.1.250:8080/api/auth",
            valid.copy(host = "[fd00::53]", port = "8080") to "http://[fd00::53]:8080/api/auth",
            valid.copy(host = "proxy.example", protocol = URLProtocol.HTTPS, port = "443", apiPath = "pihole/api/") to
                "https://proxy.example/pihole/api/auth",
            valid.copy(host = "proxy.example", protocol = URLProtocol.HTTPS, port = "80", apiPath = "") to
                "https://proxy.example:80/auth",
            valid.copy(host = "proxy.example", apiPath = "/a%2Fb/api") to "http://proxy.example/a%2Fb/api/auth"
        ).forEach { (input, url) ->
            val request = HttpRequestBuilder().fetchBaseRequestInfo(input.connection(), "/auth").build()

            assertThat(request.url.toString().toHttpUrl()).isEqualTo(url.toHttpUrl())
        }
    }
}
