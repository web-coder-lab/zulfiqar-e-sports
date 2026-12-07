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

@Composable
fun AdminLoginScreen(
    onLogin: (username: String, password: CharArray) -> Unit,
    onOpenBootstrap: () -> Unit = {},
    isLoading: Boolean = false,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Column(modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("ZULFIQAR E SPORTS", style = MaterialTheme.typography.headlineSmall)
        Text("Administrator sign-in", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("Username") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            enabled = !isLoading && username.isNotBlank() && password.isNotEmpty(),
            onClick = {
                val secret = password.toCharArray()
                password = ""
                onLogin(username.trim(), secret)
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (isLoading) "Signing in…" else "Sign In") }
        TextButton(onClick = onOpenBootstrap, modifier = Modifier.fillMaxWidth()) {
            Text("FIRST-TIME OWNER SETUP")
        }
    }
}
