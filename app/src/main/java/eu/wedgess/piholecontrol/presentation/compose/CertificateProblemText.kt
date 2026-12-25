package eu.wedgess.piholecontrol.presentation.compose

import androidx.annotation.StringRes
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.CertificateProblem

/** Why a secure connection was not made, and what can be done. */
@get:StringRes
val CertificateProblem.message: Int
    get() = when (this) {
        CertificateProblem.ReviewRequired -> R.string.certificate_failure_review_required
        CertificateProblem.Changed -> R.string.certificate_failure_changed
        CertificateProblem.Expired -> R.string.certificate_failure_expired
        CertificateProblem.NotYetValid -> R.string.certificate_failure_not_yet_valid
        CertificateProblem.UntrustedIssuer -> R.string.certificate_failure_untrusted
        CertificateProblem.WrongName -> R.string.certificate_failure_wrong_name
    }
