package com.bookworms.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.bookworms.app.R
import com.bookworms.app.ui.components.AppHeader
import com.bookworms.app.ui.components.BackTitle
import com.bookworms.app.ui.components.mistedBackground

@Composable
fun ForgotPasswordScreen(
    state: ForgotPasswordUiState,
    onEmailChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onNewPasswordChange: (String) -> Unit,
    onRepeatPasswordChange: (String) -> Unit,
    onSendCodeClick: () -> Unit,
    onResetPasswordClick: () -> Unit,
    onUseDifferentEmailClick: () -> Unit,
    onLoginClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val errorText = when (state.error) {
        ForgotPasswordError.InvalidResetCode -> stringResource(R.string.error_invalid_reset_code)
        ForgotPasswordError.InvalidNewPassword -> stringResource(R.string.error_change_password_invalid)
        ForgotPasswordError.ServerError -> stringResource(R.string.error_something_went_wrong)
        ForgotPasswordError.ServerUnreachable -> stringResource(R.string.error_server_unreachable)
        null -> null
    }


    Column(
        modifier = modifier
            .fillMaxSize()
            .mistedBackground()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
    ) {
        AppHeader()
        Spacer(Modifier.height(16.dp))
        BackTitle(title = stringResource(R.string.reset_password_title), onBackClick = onBackClick)
        Spacer(Modifier.height(8.dp))

        if (!state.codeSent) {
            Text(
                text = stringResource(R.string.reset_password_subtitle),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(24.dp))

            LabeledField(label = stringResource(R.string.email_label)) {
                OutlinedTextField(
                    value = state.email,
                    onValueChange = onEmailChange,
                    singleLine = true,
                    shape = FieldShape,
                    colors = authFieldColors(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email, imeAction = ImeAction.Send
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (errorText != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    errorText,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = onSendCodeClick,
                enabled = state.canSendCode,
                shape = FieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                if (state.loading) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(stringResource(R.string.send_reset_link))
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.remember_password),
                    style = MaterialTheme.typography.bodyMedium
                )
                TextButton(onClick = onLoginClick) { Text(stringResource(R.string.login_button)) }
            }
        } else {
            var passVisible by rememberSaveable { mutableStateOf(false) }
            var repeatVisible by rememberSaveable { mutableStateOf(false) }

            Text(
                text = stringResource(R.string.reset_code_instructions, state.email.trim()),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))

            LabeledField(label = stringResource(R.string.reset_code_label)) {
                OutlinedTextField(
                    value = state.code,
                    onValueChange = onCodeChange,
                    singleLine = true,
                    shape = FieldShape,
                    colors = authFieldColors(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number, imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(12.dp))

            LabeledField(label = stringResource(R.string.new_password_label)) {
                OutlinedTextField(
                    value = state.newPassword,
                    onValueChange = onNewPasswordChange,
                    singleLine = true,
                    shape = FieldShape,
                    colors = authFieldColors(),
                    visualTransformation = if (passVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        PasswordVisibilityButton(passVisible) {
                            passVisible = !passVisible
                        }
                    },
                    supportingText = { Text(stringResource(R.string.password_hint)) },
                    isError = state.newPassword.isNotEmpty() && !isStrongPassword(state.newPassword),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password, imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(8.dp))

            LabeledField(label = stringResource(R.string.repeat_new_password_label)) {
                OutlinedTextField(
                    value = state.repeatPassword,
                    onValueChange = onRepeatPasswordChange,
                    singleLine = true,
                    shape = FieldShape,
                    colors = authFieldColors(),
                    visualTransformation = if (repeatVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        PasswordVisibilityButton(repeatVisible) {
                            repeatVisible = !repeatVisible
                        }
                    },
                    isError = state.repeatPassword.isNotEmpty() && state.repeatPassword != state.newPassword,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password, imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (errorText != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    errorText,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = onResetPasswordClick,
                enabled = state.canReset,
                shape = FieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                if (state.loading) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(stringResource(R.string.reset_password_title))
                }
            }

            TextButton(
                onClick = onUseDifferentEmailClick,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 8.dp),
            ) {
                Text(stringResource(R.string.use_different_email))
            }
        }
    }
}