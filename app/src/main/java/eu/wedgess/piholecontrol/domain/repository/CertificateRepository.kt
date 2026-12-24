package eu.wedgess.piholecontrol.domain.repository

import eu.wedgess.piholecontrol.domain.model.CertificateInspection

interface CertificateRepository {

    /** Reads the certificate of a server, without sending it anything. */
    suspend fun inspect(host: String, port: Int): Result<CertificateInspection>
}
