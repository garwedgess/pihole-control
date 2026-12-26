@file:JvmName("PasswordInputKt")

package eu.wedgess.piholecontrol.presentation.connections.modify.view.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.compose.ThemePreview
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

@Composable
fun PasswordTextField(
    label: String,
    value: String,
    inputVisible: Boolean,
    onValueChanged: (String) -> Unit,
    onVisibilityChanged: (Boolean) -> Unit,
    keyboardOptions: KeyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Password,
        imeAction = ImeAction.Next
    ),
    leadingIcon: @Composable (() -> Unit)? = null,
    error: String? = null
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    OutlinedTextField(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentType = ContentType.Password },
        label = { Text(text = label) },
        leadingIcon = leadingIcon,
        value = value,
        onValueChange = onValueChanged,
        visualTransformation = if (inputVisible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        singleLine = true,
        isError = error != null,
        keyboardOptions = keyboardOptions,
        keyboardActions = KeyboardActions(
            onDone = { keyboardController?.hide() }
        ),
        trailingIcon = {
            val image = if (inputVisible) {
                Icons.Filled.Visibility
            } else {
                Icons.Filled.VisibilityOff
            }
            IconButton(onClick = { onVisibilityChanged(!inputVisible) }) {
                Icon(
                    imageVector = image,
                    contentDescription = stringResource(
                        if (inputVisible) R.string.password_btn_hide else R.string.password_btn_show
                    )
                )
            }
        },
        supportingText = {
            error?.let {
                Text(
                    modifier = Modifier.fillMaxWidth(),
                    text = it,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    )
}

@ThemePreview
@Composable
private fun PasswordTextFieldPreview(
    @PreviewParameter(PasswordTextFieldPreviewParams::class) params: PasswordTextFieldParams
) {
    PiHoleControlTheme {
        Surface {
            PasswordTextField(
                label = params.label,
                value = params.value,
                inputVisible = params.visible,
                error = params.error,
                leadingIcon = params.leadingIcon,
                onVisibilityChanged = {},
                onValueChanged = {}
            )
        }
    }
}

private data class PasswordTextFieldParams(
    val label: String,
    val value: String,
    val visible: Boolean,
    val error: String?,
    val leadingIcon: @Composable () -> Unit = {}
)

private class PasswordTextFieldPreviewParams : PreviewParameterProvider<PasswordTextFieldParams> {
    override val values: Sequence<PasswordTextFieldParams>
        get() = sequenceOf(
            PasswordTextFieldParams(
                label = "Api Key",
                value = "12345678910111213141516",
                visible = false,
                error = null
            ),
            PasswordTextFieldParams(
                label = "Api Key",
                value = "12345678910111213141516",
                visible = true,
                error = null
            ),
            PasswordTextFieldParams(
                label = "Api Key",
                value = "",
                visible = false,
                error = "The Pi-hole refused this password"
            ),
            PasswordTextFieldParams(
                label = "Password",
                value = "password",
                visible = false,
                error = null
            ),
            PasswordTextFieldParams(
                label = "Password",
                value = "password",
                visible = true,
                error = null
            ),
            PasswordTextFieldParams(
                label = "Password",
                value = "password",
                visible = false,
                error = "The Pi-hole refused this password"
            )
        )
}
