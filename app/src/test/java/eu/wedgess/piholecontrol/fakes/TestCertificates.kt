package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.data.network.tls.sha256Fingerprint
import eu.wedgess.piholecontrol.di.NetworkModule
import okhttp3.OkHttpClient
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/** Certificates that exist only while a test runs. */
object TestCertificates {

    val authority: HeldCertificate by lazy {
        HeldCertificate.Builder().certificateAuthority(0).commonName("Test authority").build()
    }

    /** A certificate for this computer, or for [name]. Without [signedBy] it signs itself, as a Pi-hole's does. */
    fun server(
        name: String = "127.0.0.1",
        signedBy: HeldCertificate? = null,
        validFrom: Duration = -(1.days),
        validUntil: Duration = 30.days
    ): HeldCertificate {
        val now = System.currentTimeMillis()
        return HeldCertificate.Builder()
            .commonName("pi.hole")
            .addSubjectAlternativeName(name)
            .validityInterval(now + validFrom.inWholeMilliseconds, now + validUntil.inWholeMilliseconds)
            .apply { if (signedBy != null) signedBy(signedBy) }
            .build()
    }

    val HeldCertificate.fingerprint: String get() = certificate.sha256Fingerprint()

    /** The app's client on a phone that has [authority] among the authorities Android came with. */
    fun clientWhosePlatformTrusts(authority: HeldCertificate): OkHttpClient {
        val platform = HandshakeCertificates.Builder().addTrustedCertificate(authority.certificate).build()
        return NetworkModule.provideOkHttpClient()
            .newBuilder()
            .sslSocketFactory(platform.sslSocketFactory(), platform.trustManager)
            .build()
    }
}
