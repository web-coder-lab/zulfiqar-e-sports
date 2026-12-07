package com.zulfiqaresports.app.security.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

/** File selection and role checks are performed by the host app before invoking callbacks. */
@Composable
fun BackupScreen(
    canCreateBackup: Boolean,
    canRestoreBackup: Boolean,
    onCreateBackup: (CharArray) -> Unit,
    onRestoreBackup: (CharArray) -> Unit,
    modifier: Modifier = Modifier
) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Encrypted Backup & Restore", style = MaterialTheme.typography.headlineSmall)
        Text("Backup files are encrypted. Keep the passphrase safe; it cannot be recovered after it is lost.")
        OutlinedTextField(
            value = password,
            onValueChange = { password = it; error = null },
            label = { Text("Backup passphrase (12+ characters)") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = confirmation,
            onValueChange = { confirmation = it; error = null },
            label = { Text("Confirm passphrase") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            enabled = canCreateBackup && password.length >= 12 && password == confirmation,
            onClick = {
                val chars = password.toCharArray()
                password = ""
                confirmation = ""
                onCreateBackup(chars)
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Create Encrypted Backup") }
        Button(
            enabled = canRestoreBackup && password.length >= 12,
            onClick = {
                val chars = password.toCharArray()
                password = ""
                confirmation = ""
                onRestoreBackup(chars)
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Restore From Backup") }
        Spacer(Modifier.height(4.dp))
        Text(
            "Restore pehle backup validate karta hai aur confirmation maangta hai. Database replacement single SQLite transaction mein hoti hai, taake failure par existing data rollback ho sake.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
