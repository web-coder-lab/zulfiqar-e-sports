package com.zulfiqaresports.app.sync.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zulfiqaresports.app.sync.model.ProviderStatus

@Composable
fun DatabaseConnectionsScreen(
    providers: List<ProviderStatus>,
    onTest: (String) -> Unit,
    onEnable: (String) -> Unit,
    onDisable: (String) -> Unit,
    onSyncNow: () -> Unit,
    onRetryFailed: () -> Unit,
    onOpenConflicts: () -> Unit,
    canManageConnections: Boolean,
    canSync: Boolean,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier = modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("DATABASE CONNECTIONS", style = MaterialTheme.typography.titleLarge)
            Text("SQLite is the local source of truth. Cloud providers receive controlled copies.", style = MaterialTheme.typography.bodySmall)
            Text("Conflicting edits are held rather than silently overwritten. They need manual resolution before that record can continue syncing.", style = MaterialTheme.typography.bodySmall)
        }
        item {
            ProviderCard(
                title = "SQLite — Local Database",
                detail = "Always available on this device. Offline records remain stored locally.",
                status = "LOCAL · PRIMARY",
                pending = 0,
                failed = 0,
                onTest = null,
                onConnect = null,
                onDisconnect = null
            )
        }
        items(providers, key = { it.provider }) { item ->
            val title = when (item.provider) {
                "firebase" -> "Firebase / Cloud Firestore"
                "mongodb" -> "MongoDB"
                "postgresql" -> "PostgreSQL"
                else -> item.provider
            }
            val state = when {
                !item.configured -> "NOT CONFIGURED ON SERVER"
                item.enabled && item.reachable == true -> "CONNECTED"
                item.enabled && item.reachable == false -> "CONNECTION ERROR"
                item.enabled -> "ENABLED · STATUS UNKNOWN"
                else -> "DISCONNECTED"
            }
            ProviderCard(
                title = title,
                detail = item.message ?: "Pending: ${item.pending} · Failed: ${item.failed}",
                status = state,
                pending = item.pending,
                failed = item.failed,
                onTest = if (canManageConnections) ({ onTest(item.provider) }) else null,
                onConnect = if (canManageConnections && item.configured && !item.enabled) ({ onEnable(item.provider) }) else null,
                onDisconnect = if (canManageConnections && item.enabled) ({ onDisable(item.provider) }) else null
            )
        }
        if (canManageConnections) {
            item {
                OutlinedButton(onClick = onOpenConflicts, modifier = Modifier.fillMaxWidth()) {
                    Text("REVIEW SYNC CONFLICTS")
                }
            }
        }
        if (canSync || canManageConnections) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canSync) Button(onClick = onSyncNow, modifier = Modifier.weight(1f)) { Text("SYNC NOW") }
                    if (canManageConnections) OutlinedButton(onClick = onRetryFailed, modifier = Modifier.weight(1f)) { Text("RETRY FAILED") }
                }
            }
        }
    }
}

@Composable
private fun ProviderCard(
    title: String,
    detail: String,
    status: String,
    pending: Long,
    failed: Long,
    onTest: (() -> Unit)?,
    onConnect: (() -> Unit)?,
    onDisconnect: (() -> Unit)?
) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(status, style = MaterialTheme.typography.labelMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall)
            if (pending > 0 || failed > 0) Text("Pending: $pending  ·  Failed: $failed", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onTest != null) OutlinedButton(onClick = onTest) { Text("TEST") }
                if (onConnect != null) Button(onClick = onConnect) { Text("CONNECT") }
                if (onDisconnect != null) OutlinedButton(onClick = onDisconnect) { Text("DISCONNECT") }
            }
        }
    }
}
