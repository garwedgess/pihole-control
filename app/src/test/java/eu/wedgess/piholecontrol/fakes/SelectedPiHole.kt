package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.usecases.ObserveActiveUserUseCase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow

/** For tests in which the same Pi-hole stays selected. */
fun onePiHoleSelected(): ObserveActiveUserUseCase = mockk {
    every { this@mockk() } returns MutableStateFlow(Result.success(ConnectionEntity.default))
}
