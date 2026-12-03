/**
 * File:         AccountMenu.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * Top-bar item showing who is signed in (their email), with a Sign out option.
 * Pass showEmail = false where the screen already shows the email elsewhere
 * (e.g. under the title), so the top bar has room for its title.
 */
package com.example.drawingapp.ui.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drawingapp.viewmodel.AuthViewModel

@Composable
fun AccountMenu(
    onSignedOut: () -> Unit = {},   // navigation back to sign in is automatic
    showEmail: Boolean = true,
    viewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    val email = user?.email ?: "Not signed in"

    Box {
        if (showEmail) {
            TextButton(onClick = { expanded = true }) {
                Icon(Icons.Filled.AccountCircle, contentDescription = "Account")
                Spacer(Modifier.width(6.dp))
                Text(
                    text = email,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.widthIn(max = 140.dp)
                )
            }
        } else {
            IconButton(onClick = { expanded = true }) {
                Icon(Icons.Filled.AccountCircle, contentDescription = "Account: $email")
            }
        }

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Signed in as $email") },
                onClick = {},
                enabled = false
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Sign out") },
                onClick = {
                    expanded = false
                    viewModel.signOut()
                    onSignedOut()
                }
            )
        }
    }
}
