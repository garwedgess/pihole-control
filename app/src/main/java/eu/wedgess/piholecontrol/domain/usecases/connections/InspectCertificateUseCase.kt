package eu.wedgess.piholecontrol.domain.usecases.connections

import eu.wedgess.piholecontrol.domain.model.CertificateInspection
import eu.wedgess.piholecontrol.domain.repository.CertificateRepository
import javax.inject.Inject

/** Reads the certificate of a server for the user to look at. Nothing of a connection is sent. */
class InspectCertificateUseCase @Inject constructor(private val certificateRepository: CertificateRepository) {

    suspend operator fun invoke(host: String, port: Int): Result<CertificateInspection> =
        certificateRepository.inspect(host, port)
}
