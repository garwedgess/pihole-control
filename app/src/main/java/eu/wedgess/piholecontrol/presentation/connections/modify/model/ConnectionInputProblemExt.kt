package eu.wedgess.piholecontrol.presentation.connections.modify.model

import androidx.annotation.StringRes
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.ConnectionInputProblem

@get:StringRes
val ConnectionInputProblem.message: Int
    get() = when (this) {
        ConnectionInputProblem.NameBlank -> R.string.connection_name_error_blank
        ConnectionInputProblem.HostBlank -> R.string.connection_host_error_blank
        ConnectionInputProblem.HostInvalid -> R.string.connection_host_error_invalid
        ConnectionInputProblem.PortBlank -> R.string.connection_port_error_blank
        ConnectionInputProblem.PortNotANumber -> R.string.connection_port_error_invalid
        ConnectionInputProblem.PortOutOfRange -> R.string.connection_port_error_range
        ConnectionInputProblem.ApiPathInvalid -> R.string.connection_api_path_error_invalid
    }
