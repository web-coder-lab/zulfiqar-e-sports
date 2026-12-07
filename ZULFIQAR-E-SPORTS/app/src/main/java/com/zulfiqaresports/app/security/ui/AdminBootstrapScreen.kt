package com.zulfiqaresports.app.security.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

/** First owner is created with the one-time server setup secret; the secret is never persisted. */
@Composable
fun AdminBootstrapScreen(
    onBootstrap: (setupToken: CharArray, username: String, password: CharArray) -> Unit,
    onBackToLogin: () -> Unit,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    var setupToken by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }

    Column(modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("FIRST-TIME OWNER SETUP", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Server deploy karne wale ne jo one-time ZULFIQAR_SETUP_TOKEN set kiya hai, woh yahan enter karein. Setup sirf ek baar successful ho sakta hai.",
            style = MaterialTheme.typography.bodySmall
        )
        OutlinedTextField(
            value = setupToken,
            onValueChange = { setupToken = it },
            label = { Text("One-time setup token") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = username,
            onValueChange = { username = it.take(40) },
            label = { Text("Owner username (3–40 characters)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it.take(256) },
            label = { Text("Password (12+ characters)") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = confirmation,
            onValueChange = { confirmation = it.take(256) },
            label = { Text("Confirm password") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            enabled = !isLoading && setupToken.isNotBlank() && username.trim().length >= 3 &&
                password.length >= 12 && password == confirmation,
            onClick = {
                val token = setupToken.toCharArray()
                val secret = password.toCharArray()
                setupToken = ""
                password = ""
                confirmation = ""
                onBootstrap(token, username.trim(), secret)
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (isLoading) "Creating owner…" else "CREATE FIRST OWNER") }
        TextButton(onClick = onBackToLogin, modifier = Modifier.fillMaxWidth()) { Text("BACK TO ADMIN LOGIN") }
    }
}
