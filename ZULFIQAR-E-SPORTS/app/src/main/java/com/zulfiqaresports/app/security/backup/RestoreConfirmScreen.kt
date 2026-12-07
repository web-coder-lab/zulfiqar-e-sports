package com.zulfiqaresports.app.security.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun RestoreConfirmScreen(
    backup: DecodedBackup,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    isApplying: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("CONFIRM DATABASE RESTORE", style = MaterialTheme.typography.headlineSmall)
        Text("Backup created: ${backup.exportedAtUtc}")
        Text("App version: ${backup.appVersion}")
        Text("Database schema: ${backup.schemaVersion}")
        Text("Files: ${backup.entries.size}")
        Text("Restore current local players, records, match statistics, scoring rules, audit history and pending sync events ko replace karega. Current database is transaction ke andar replace hogi; operation fail hua to SQLite transaction rollback hogi.", style = MaterialTheme.typography.bodySmall)
        Button(
            onClick = onConfirm,
            enabled = !isApplying,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (isApplying) "RESTORING…" else "CONFIRM & RESTORE") }
        OutlinedButton(onClick = onCancel, enabled = !isApplying, modifier = Modifier.fillMaxWidth()) { Text("CANCEL") }
    }
}
