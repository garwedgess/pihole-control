package eu.wedgess.piholecontrol.presentation.common.model

sealed interface SelectionMode<out T> {
    data object Inactive : SelectionMode<Nothing>

    data class Active<T>(val selected: Set<T>) : SelectionMode<T> {
        val count: Int get() = selected.size
    }
}

fun <T> SelectionMode<T>.isSelected(item: T): Boolean = when (this) {
    is SelectionMode.Active -> item in selected
    SelectionMode.Inactive -> false
}

fun <T> SelectionMode<T>.selectedItems(): Set<T> = when (this) {
    is SelectionMode.Active -> selected
    SelectionMode.Inactive -> emptySet()
}

/** Selects [item], or takes it out again. The selection is over when nothing is left in it. */
fun <T> SelectionMode<T>.toggle(item: T): SelectionMode<T> {
    val before = selectedItems()
    val after = if (item in before) before - item else before + item
    return if (after.isEmpty()) SelectionMode.Inactive else SelectionMode.Active(after)
}
