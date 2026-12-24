package eu.wedgess.piholecontrol.data.network

import eu.wedgess.piholecontrol.data.model.responses.PiHoleErrorResponseData
import eu.wedgess.piholecontrol.data.model.responses.exceptions.ApiErrorThrowable
import eu.wedgess.piholecontrol.domain.model.PiHoleRequestException.SignInRefused

private const val TWO_FACTOR_MARKER = "2FA"

/** The refusal of the Pi-hole, or null when the same sign-in may work later. */
internal fun Throwable.toSignInRefusalOrNull(): SignInRefused? =
    (this as? ApiErrorThrowable)?.apiErrorResponse?.serverError?.signInRefusal()?.let(::SignInRefused)

private fun PiHoleErrorResponseData.signInRefusal(): String? = when {
    session?.valid == false -> "The Pi-hole refused the password. Edit this connection and enter it again."
    error?.message.orEmpty().contains(TWO_FACTOR_MARKER) ->
        "This Pi-hole asks for a two-factor code, which the app does not support. Use an app password instead."
    else -> null
}
