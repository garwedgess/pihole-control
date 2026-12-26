package eu.wedgess.piholecontrol.domain.usecases.localdns

import javax.inject.Inject

/** What can be done to the local DNS records of a Pi-hole, for a screen that does all of it. */
class LocalDnsChangeUseCases @Inject constructor(
    val add: AddLocalDnsRecordUseCase,
    val update: UpdateLocalDnsRecordUseCase,
    val delete: DeleteLocalDnsRecordUseCase
)
