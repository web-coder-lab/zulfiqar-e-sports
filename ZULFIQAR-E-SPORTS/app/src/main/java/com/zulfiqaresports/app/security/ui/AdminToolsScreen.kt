package com.zulfiqaresports.app.security.ui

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
import com.zulfiqaresports.app.security.api.AdminSession

@Composable
fun AdminToolsScreen(
    session: AdminSession,
    onAccounts: () -> Unit,
    onAudit: () -> Unit,
    onAccess: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("ADMIN SECURITY", style = MaterialTheme.typography.headlineSmall)
        Text("${session.username} · ${session.role.name.replace('_', ' ')}")
        Text("Permissions are validated by the FastAPI server on every protected request.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = onAccounts, modifier = Modifier.fillMaxWidth()) { Text("ADMIN ACCOUNTS") }
        Button(onClick = onAudit, modifier = Modifier.fillMaxWidth()) { Text("AUDIT LOGS") }
        OutlinedButton(onClick = onAccess, modifier = Modifier.fillMaxWidth()) { Text("MY ROLE & PERMISSIONS") }
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("SIGN OUT") }
    }
}
