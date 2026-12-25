package eu.wedgess.piholecontrol.presentation.connections.modify.view.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.domain.model.CredentialProblem

/** Says why the saved passwords are not in the form, and what to do. */
@Composable
fun CredentialProblemNote(problem: CredentialProblem, onDeleteClearText: () -> Unit) {
    Column {
        Text(
            text = stringResource(
                when (problem) {
                    CredentialProblem.NotYetSecured -> R.string.connection_credentials_not_yet_secured
                    CredentialProblem.Unreadable -> R.string.connection_credentials_unreadable
                    CredentialProblem.TemporarilyUnavailable -> R.string.connection_credentials_temporarily_unavailable
                }
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
        if (problem == CredentialProblem.NotYetSecured) {
            TextButton(onClick = onDeleteClearText) {
                Text(stringResource(R.string.connection_credentials_delete_old))
            }
        }
    }
}
