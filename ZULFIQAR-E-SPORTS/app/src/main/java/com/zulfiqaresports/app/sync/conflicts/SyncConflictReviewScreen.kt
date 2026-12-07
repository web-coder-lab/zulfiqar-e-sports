package com.zulfiqaresports.app.sync.conflicts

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
import com.zulfiqaresports.app.sync.model.SyncChange
import org.json.JSONObject

@Composable
fun SyncConflictReviewScreen(
    items: List<ConflictReviewItem>,
    busyChangeId: String?,
    errorMessage: String?,
    canResolve: Boolean,
    onRefresh: () -> Unit,
    onUseServer: (ConflictReviewItem) -> Unit,
    onKeepLocal: (ConflictReviewItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("SYNC CONFLICT REVIEW", style = MaterialTheme.typography.titleLarge)
        Text(
            "Har conflict ko manually resolve karein. ‘Use server’ remote value lagata hai; ‘Keep local’ is device ki current value ko latest server version par rebase karke dobara sync queue mein rakhta hai.",
            style = MaterialTheme.typography.bodySmall
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRefresh, enabled = busyChangeId == null) { Text("REFRESH") }
            Text("Open conflicts: ${items.size}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
        }
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (items.isEmpty()) {
            Text("No unresolved sync conflicts.", style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { it.localChange.changeId }) { item ->
                    val local = item.localChange
                    val snapshot = item.serverSnapshot
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("${local.entityType.uppercase()} · ${local.entityId}", style = MaterialTheme.typography.titleSmall)
                            Text("Reason: ${local.lastError ?: "Server version conflict"}", style = MaterialTheme.typography.bodySmall)
                            Text("YOUR LOCAL VALUE", style = MaterialTheme.typography.labelMedium)
                            Text(summarize(local.entityType, local.payloadJson), style = MaterialTheme.typography.bodySmall)
                            Text("LATEST SERVER VALUE · VERSION ${snapshot?.version ?: "UNKNOWN"}", style = MaterialTheme.typography.labelMedium)
                            Text(
                                snapshot?.change?.let { summarize(it.entityType, it.payloadJson) }
                                    ?: item.snapshotError?.let { "Server snapshot unavailable: $it" }
                                    ?: "Server snapshot does not exist.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            val enabled = canResolve && busyChangeId == null && snapshot?.change != null
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onKeepLocal(item) },
                                    enabled = enabled,
                                    modifier = Modifier.weight(1f)
                                ) { Text(if (busyChangeId == local.changeId) "WORKING…" else "KEEP LOCAL") }
                                OutlinedButton(
                                    onClick = { onUseServer(item) },
                                    enabled = enabled,
                                    modifier = Modifier.weight(1f)
                                ) { Text("USE SERVER") }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun summarize(entityType: String, payloadJson: String): String = runCatching {
    val payload = JSONObject(payloadJson)
    when (entityType) {
        "player" -> listOfNotNull(
            payload.optString("displayName").takeIf { it.isNotBlank() }?.let { "Name: $it" },
            payload.optString("freeFireUid").takeIf { it.isNotBlank() }?.let { "UID: $it" },
            payload.optString("mobileNumber").takeIf { it.isNotBlank() }?.let { "Mobile: ${maskPhone(it)}" },
            "Archived: ${payload.optBoolean("archived")}" 
        ).joinToString(" · ")
        "record" -> "Name: ${payload.optString("recordName")} · ID: ${payload.optString("displayId")} · Weights: ${payload.optInt("killsWeight")}/${payload.optInt("damageWeight")}/${payload.optInt("survivalWeight")}"
        "match_stat" -> "Slot: ${payload.optInt("slotNumber")} · Kills: ${payload.opt("kills")} · Damage: ${payload.opt("damage")} · Survival: ${payload.opt("survivalSeconds")} sec · BOOYAH: ${payload.opt("booyah")}"
        "slot_history" -> "Slot: ${payload.optInt("slotNumber")} · Previous player: ${payload.optString("previousPlayerId")} · New player: ${payload.optString("newPlayerId")}"
        "scoring_rule" -> "Weights — Kills: ${payload.optInt("killsWeight")} · Damage: ${payload.optInt("damageWeight")} · Survival: ${payload.optInt("survivalWeight")}"
        else -> "Entity data available"
    }
}.getOrElse { "Could not summarize the saved entity data." }

private fun maskPhone(value: String): String {
    val digits = value.filter(Char::isDigit)
    return when {
        digits.length < 5 -> "••••"
        else -> "${digits.take(2)}${"•".repeat((digits.length - 4).coerceAtMost(8))}${digits.takeLast(2)}"
    }
}
