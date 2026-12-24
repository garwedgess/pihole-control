package eu.wedgess.piholecontrol.domain.usecases

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Counts how often the user pressed Retry anywhere. A screen shows several kinds of data that wait independently, so
 * without this the button would refresh the dashboard while the shield kept saying "unavailable" for up to a minute.
 */
@Singleton
class UserRetries @Inject constructor() {
    private val _count = MutableStateFlow(0)
    val count: StateFlow<Int> = _count.asStateFlow()

    fun add() = _count.update { it + 1 }
}
