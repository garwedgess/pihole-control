package eu.wedgess.piholecontrol.presentation.management

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A dialog with input. While it is being saved, its input does not change. */
interface SavableForm {
    val isSaving: Boolean
}

/** Which dialog of a management screen is open. */
class DialogState<D : Any>(initial: D) {
    private val _dialog = MutableStateFlow(initial)
    val dialog: StateFlow<D> = _dialog.asStateFlow()

    val current: D get() = _dialog.value

    fun show(dialog: D) {
        _dialog.value = dialog
    }

    /** Leaves the dialogs alone if the user closed [expected] in the meantime, for example while it was saved. */
    fun replaceIfOpen(expected: D, dialog: D): Boolean = _dialog.compareAndSet(expected, dialog)

    /** Applies the user's input to the open form of type [F], if there is one that is not being saved. */
    inline fun <reified F : SavableForm> edit(change: F.() -> D) {
        val form = current as? F ?: return
        if (!form.isSaving) show(form.change())
    }
}
