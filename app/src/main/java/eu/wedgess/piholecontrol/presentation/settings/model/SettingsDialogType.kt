package eu.wedgess.piholecontrol.presentation.settings.model

import eu.wedgess.piholecontrol.domain.model.RefreshInterval as RefreshIntervalRules

sealed interface SettingsDialogType {
    data object None : SettingsDialogType

    /** @property secondsText the text as typed, which may be empty or invalid while the user edits it. */
    data class RefreshInterval(val secondsText: String) : SettingsDialogType {

        /** The interval to save, or null while the text is not valid. */
        val intervalMillis: Long? = RefreshIntervalRules.parseSeconds(secondsText)
    }
}
