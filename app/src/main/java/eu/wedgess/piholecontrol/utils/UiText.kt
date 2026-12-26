package eu.wedgess.piholecontrol.utils

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

sealed class UiText {
    data class DynamicString(val value: String) : UiText()

    data class StringResource(@StringRes val id: Int) : UiText()

    class StringResourceWithArgs(
        @StringRes val id: Int,
        vararg val formatArgs: Any
    ) : UiText()

    class Plural(
        @PluralsRes val id: Int,
        val count: Int,
        vararg val formatArgs: Any
    ) : UiText()

    @Suppress("SpreadOperator") // Android takes the arguments of a text only this way.
    fun asString(context: Context): String {
        return when (this) {
            is DynamicString -> value
            is StringResource -> context.getString(id)
            is StringResourceWithArgs -> context.getString(id, *formatArgs.resolved(context))
            is Plural -> context.resources.getQuantityString(id, count, *formatArgs.resolved(context))
        }
    }

    private fun Array<out Any>.resolved(context: Context): Array<Any> =
        Array(size) { index -> this[index].let { (it as? UiText)?.asString(context) ?: it } }

    @Suppress("SpreadOperator")
    @Composable
    fun asString(): String {
        val context = LocalContext.current
        return when (this) {
            is DynamicString -> value
            is StringResource -> stringResource(id)
            is StringResourceWithArgs -> stringResource(id, *formatArgs.resolved(context))
            is Plural -> pluralStringResource(id, count, *formatArgs.resolved(context))
        }
    }
}
