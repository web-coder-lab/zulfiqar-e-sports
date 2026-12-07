package com.zulfiqaresports.app.security.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import com.zulfiqaresports.app.security.access.AdminPermission
import com.zulfiqaresports.app.security.access.AdminRole
import com.zulfiqaresports.app.security.access.RolePermissions

@Composable
fun AdminAccessScreen(
    currentUsername: String,
    currentRole: AdminRole,
    modifier: Modifier = Modifier
) {
    val visiblePermissions = AdminPermission.values().filter { RolePermissions.allows(currentRole, it) }
    Column(modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Admin Access", style = MaterialTheme.typography.headlineSmall)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(currentUsername, style = MaterialTheme.typography.titleMedium)
                Text("Role: ${currentRole.name.replace('_', ' ')}")
                Text("Permissions are also enforced by the server; local UI settings cannot grant access.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("Available permissions", style = MaterialTheme.typography.titleMedium)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(visiblePermissions) { permission ->
                Row(Modifier.fillMaxWidth()) {
                    Text(permission.name.lowercase().replace('_', ' '), modifier = Modifier.weight(1f))
                    Text("Allowed", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
