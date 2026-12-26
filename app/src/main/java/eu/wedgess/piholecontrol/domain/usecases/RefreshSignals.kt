package eu.wedgess.piholecontrol.domain.usecases

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What one kind of data tells the others, which wait independently after a failure. Without this the dashboard could
 * be up to date again while the shield kept saying "unavailable" for up to a minute.
 *
 * Both are counts, so that something that happens during a read is seen after it.
 */
@Singleton
class RefreshSignals @Inject constructor() {
    private val _userRetries = MutableStateFlow(0)

    /** How often the user pressed Retry anywhere. */
    val userRetries: StateFlow<Int> = _userRetries.asStateFlow()

    private val _recoveries = MutableStateFlow(0)

    /** How often something could be read again after it had failed. */
    val recoveries: StateFlow<Int> = _recoveries.asStateFlow()

    fun addUserRetry() = _userRetries.update { it + 1 }

    fun addRecovery() = _recoveries.update { it + 1 }
}
