package eu.wedgess.piholecontrol.presentation.logs.extensions

import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.LogEntryStatus
import eu.wedgess.piholecontrol.utils.UiText

val LogEntryStatus.label: UiText
    get() = UiText.StringResource(
        when (this) {
            LogEntryStatus.ALL -> R.string.log_label_all
            LogEntryStatus.ALLOWED -> R.string.log_label_allowed
            LogEntryStatus.BLOCKED -> R.string.log_label_blocked
        }
    )
