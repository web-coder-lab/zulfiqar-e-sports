package com.zulfiqaresports.app.security.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zulfiqaresports.app.security.api.AuditEvent
import com.zulfiqaresports.app.security.audit.AdminAuditLogEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun AdminAuditScreen(
    events: List<AuditEvent>,
    localEvents: List<AdminAuditLogEntity>,
    canView: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Security & Activity Log", style = MaterialTheme.typography.headlineSmall)
        if (!canView) {
            Text("Your admin role does not have permission to view these logs.")
        } else if (events.isEmpty() && localEvents.isEmpty()) {
            Text("No audit events are available.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (localEvents.isNotEmpty()) {
                    item { Text("THIS DEVICE · LOCAL BUSINESS ACTIVITY", style = MaterialTheme.typography.titleMedium) }
                    items(localEvents, key = { "local-${it.eventId}" }) { event ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(event.action.replace('.', " · ").replace('_', ' '), style = MaterialTheme.typography.titleSmall)
                                Text("${event.actorId} · ${event.actorRole.replace('_', ' ')}")
                                Text(formatAuditMillis(event.createdAtEpochMillis), style = MaterialTheme.typography.bodySmall)
                                event.targetType?.let { type ->
                                    val reference = event.targetId?.let { " · $it" }.orEmpty()
                                    Text("$type$reference", style = MaterialTheme.typography.bodySmall)
                                }
                                if (event.safeMetadataJson != "{}") Text(event.safeMetadataJson, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (events.isNotEmpty()) {
                    item { Text("SERVER · ADMIN SECURITY ACTIVITY", style = MaterialTheme.typography.titleMedium) }
                    items(events, key = { "server-${it.eventId}" }) { event ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(event.eventType.replace('.', " · ").replace('_', ' '), style = MaterialTheme.typography.titleSmall)
                                Text("${event.actorUsername} · ${event.actorRole.replace('_', ' ')}")
                                Text(formatAuditTime(event.createdAtEpochSeconds), style = MaterialTheme.typography.bodySmall)
                                event.targetId?.let { Text("Reference: $it", style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatAuditMillis(epochMillis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date(epochMillis))

private fun formatAuditTime(epochSeconds: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date(epochSeconds * 1000))
