/**
 * File:         ShareDialog.kt
 * Owner:        Serena
 * Phase:        4
 *
 * Purpose:
 *   Popup asking who to share a drawing with.
 */
package com.example.drawingapp.ui.cloud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.drawingapp.data.CloudDrawingMapper

/**
 * @param drawingTitle     name shown in the dialog title
 * @param currentUserEmail signed-in user's email
 * @param onShare          called with the cleaned-up email when Share is pressed
 * @param onDismiss        called when Cancel is pressed or the dialog is closed
 * @param isSharing        true while the share request is running
 * @param errorMessage     error from the repository or null
 */
@Composable
fun ShareDialog(
    drawingTitle: String,
    currentUserEmail: String,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit,
    isSharing: Boolean = false,
    errorMessage: String? = null
) {
    // rememberSaveable keeps the typed email if the screen rotates
    var email by rememberSaveable { mutableStateOf("") }

    val inputError = shareEmailError(email, currentUserEmail)
    val showInputError = email.isNotBlank() && inputError != null
    val canShare = inputError == null && !isSharing

    fun submit() {
        if (canShare) onShare(CloudDrawingMapper.normalizeEmail(email))
    }

    AlertDialog(
        onDismissRequest = { if (!isSharing) onDismiss() },
        title = { Text("Share \"$drawingTitle\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter the email of the person to share with. " +
                            "It will appear in their Shared with Me list.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    enabled = !isSharing,
                    isError = showInputError || errorMessage != null,
                    supportingText = {
                        when {
                            showInputError -> Text(inputError!!)
                            errorMessage != null -> Text(errorMessage)
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth()
                )
                if (isSharing) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { submit() }, enabled = canShare) {
                Text(if (isSharing) "Sharing…" else "Share")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSharing) { Text("Cancel") }
        }
    )
}

/**
 * Why the typed email can't be shared with, or null if it's fine.
 */
internal fun shareEmailError(input: String, currentUserEmail: String): String? = when {
    input.isBlank() -> "Enter an email address."
    !CloudDrawingMapper.isValidEmail(input) -> "Enter a valid email address."
    CloudDrawingMapper.normalizeEmail(input) == CloudDrawingMapper.normalizeEmail(currentUserEmail) ->
        "You can't share a drawing with yourself."
    else -> null
}