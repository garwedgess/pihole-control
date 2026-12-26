package eu.wedgess.piholecontrol.presentation.management

/** The switch of a row, which cannot be used while a change of it is on its way. */
data class RowSwitch(val isOn: Boolean, val isChanging: Boolean, val name: String, val onSwitch: (Boolean) -> Unit)
