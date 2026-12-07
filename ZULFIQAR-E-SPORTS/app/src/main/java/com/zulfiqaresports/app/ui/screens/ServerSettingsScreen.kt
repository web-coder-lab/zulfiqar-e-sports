package com.zulfiqaresports.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ServerSettingsScreen(
    currentUrl: String,
    onSave: (String) -> Unit,
    onBack: () -> Unit,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    var url by remember(currentUrl) { mutableStateOf(currentUrl) }
    Column(modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("SERVER CONNECTION", style = MaterialTheme.typography.headlineSmall)
        Text("Termux server isi phone par http://127.0.0.1:8080. Remote server ke liye HTTPS URL. Provider credentials sirf server par.")
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Server URL") },
            placeholder = { Text("http://127.0.0.1:8080") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = { onSave(url) }, modifier = Modifier.fillMaxWidth()) { Text("SAVE SERVER URL") }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("BACK") }
    }
}
