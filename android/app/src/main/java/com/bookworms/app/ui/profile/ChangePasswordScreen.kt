package com.bookworms.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bookworms.app.R
import com.bookworms.app.ui.auth.FieldShape
import com.bookworms.app.ui.auth.LabeledField
import com.bookworms.app.ui.auth.PasswordVisibilityButton
import com.bookworms.app.ui.auth.authFieldColors
import com.bookworms.app.ui.auth.isStrongPassword
import com.bookworms.app.ui.components.AppTopBar
import com.bookworms.app.ui.components.mistedBackground
import com.bookworms.app.ui.theme.BookWormsTheme

@Composable
fun ChangePasswordScreen(
    onSaveClick: (currentPassword: String, newPassword: String) -> Unit,
    onBackClick: () -> Unit,
    saving: Boolean = false,
    errorMessage: String? = null,
    onFieldChange: () -> Unit = {},
) {
    // rememberSaveable, so typed text survives rotating the phone.
    var currentPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var repeatPassword by rememberSaveable { mutableStateOf("") }

    // Errors show up only after something is typed, so an empty form isn't all red.
    val newPasswordError = when {
        newPassword.isEmpty() -> null
        !isStrongPassword(newPassword) -> R.string.error_password_too_weak
        newPassword == currentPassword -> R.string.error_password_same_as_current
        else -> null
    }
    val repeatPasswordError =
        if (repeatPassword.isNotEmpty() && repeatPassword != newPassword) R.string.error_passwords_dont_match else null

    val canSave = currentPassword.isNotEmpty() &&
        newPassword.isNotEmpty() &&
        newPasswordError == null &&
        repeatPassword == newPassword &&
        !saving

    Scaffold(
        // Transparent, so the misted picture behind the whole screen shows through.
        modifier = Modifier.mistedBackground(),
        containerColor = Color.Transparent,
        topBar = { AppTopBar(title = stringResource(R.string.change_password_title), onBackClick = onBackClick) },
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                // imePadding makes room for the keyboard, so the field you type in moves up above it.
                .imePadding()
                // Scrolls on small phones and when the keyboard is open.
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            Text(
                text = stringResource(R.string.change_password_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(8.dp))

            PasswordField(
                label = stringResource(R.string.current_password_label),
                value = currentPassword,
                onValueChange = {
                    currentPassword = it
                    onFieldChange()
                },
            )
            PasswordField(
                label = stringResource(R.string.new_password_label),
                value = newPassword,
                onValueChange = {
                    newPassword = it
                    onFieldChange()
                },
                // The rules stay visible under the field; when they're broken the text turns red.
                supportingText = stringResource(newPasswordError ?: R.string.password_hint),
                isError = newPasswordError != null,
            )
            PasswordField(
                label = stringResource(R.string.repeat_new_password_label),
                value = repeatPassword,
                onValueChange = {
                    repeatPassword = it
                    onFieldChange()
                },
                supportingText = repeatPasswordError?.let { stringResource(it) },
                isError = repeatPasswordError != null,
                imeAction = ImeAction.Done,
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = { onSaveClick(currentPassword, newPassword) },
                enabled = canSave,
                shape = FieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(stringResource(R.string.change_password_button))
                }
            }
        }
    }
}

// Label above, password field below with the eye icon – the same as on the sign-up screen.
@Composable
private fun PasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    supportingText: String? = null,
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
) {
    // Each field remembers on its own whether the password is shown.
    var visible by rememberSaveable { mutableStateOf(false) }

    LabeledField(label = label) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            shape = FieldShape,
            colors = authFieldColors(),
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = { PasswordVisibilityButton(visible = visible, onToggle = { visible = !visible }) },
            supportingText = supportingText?.let { { Text(it) } },
            isError = isError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview(device = "id:pixel_8")
@Composable
private fun ChangePasswordScreenPreview() {
    BookWormsTheme {
        ChangePasswordScreen(onSaveClick = { _, _ -> }, onBackClick = {})
    }
}