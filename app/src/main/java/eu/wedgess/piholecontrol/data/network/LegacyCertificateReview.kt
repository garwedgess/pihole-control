package eu.wedgess.piholecontrol.data.network

import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.data.network.tls.TlsInspector
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.CertificateReviewRequired
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.Unreachable
import eu.wedgess.piholecontrol.domain.model.toCertificateProblem
import java.io.IOException

/**
 * A connection that used to accept any certificate first has its certificate checked, without sending anything. If it
 * passes, the connection is normal from then on. If not, nothing is sent until the user decides.
 */
internal class LegacyCertificateReview(
    private val connectionDao: ConnectionDao,
    private val tlsInspector: TlsInspector
) {

    suspend fun require(connection: ConnectionEntity) {
        if (!connection.needsCertificateReview || !connectionDao.needsCertificateReview(connection)) return
        try {
            tlsInspector.checkNormally(connection.host, connection.port)
        } catch (failure: IOException) {
            if (failure.toCertificateProblem() != null) throw CertificateReviewRequired(failure)
            throw Unreachable(failure)
        }
        connectionDao.completeCertificateReview(connection)
    }
}
