package com.zulfiqaresports.app.security.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.zulfiqaresports.app.security.access.AdminRole
import com.zulfiqaresports.app.security.api.AdminAccount

@Composable
fun AdminAccountsScreen(
    accounts: List<AdminAccount>,
    canManage: Boolean,
    onCreate: (username: String, password: CharArray, role: AdminRole) -> Unit,
    onRoleChange: (adminId: String, role: AdminRole) -> Unit,
    onActiveChange: (adminId: String, active: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var newRole by remember { mutableStateOf(AdminRole.RESULTS_EDITOR) }

    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Administrator Accounts", style = MaterialTheme.typography.headlineSmall)
        if (canManage) {
            OutlinedTextField(username, { username = it }, label = { Text("New username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                password, { password = it }, label = { Text("Temporary password (12+ characters)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(AdminRole.ADMINISTRATOR, AdminRole.RESULTS_EDITOR, AdminRole.READ_ONLY).forEach { role ->
                    FilterChip(
                        selected = newRole == role,
                        onClick = { newRole = role },
                        label = { Text(role.label()) }
                    )
                }
            }
            Button(
                enabled = username.length >= 3 && password.length >= 12,
                onClick = {
                    val secret = password.toCharArray()
                    password = ""
                    onCreate(username.trim(), secret, newRole)
                    username = ""
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Create Admin Account") }
        }
        Text("Current accounts", style = MaterialTheme.typography.titleMedium)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(accounts, key = { it.adminId }) { account ->
                var menuOpen by remember(account.adminId) { mutableStateOf(false) }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(account.username, style = MaterialTheme.typography.titleMedium)
                        Text("${account.role.label()} · ${if (account.active) "Active" else "Disabled"}")
                        if (canManage && account.role != AdminRole.OWNER) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Button(onClick = { menuOpen = true }) { Text("Change role") }
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        listOf(AdminRole.ADMINISTRATOR, AdminRole.RESULTS_EDITOR, AdminRole.READ_ONLY)
                                            .filter { it != account.role }
                                            .forEach { role ->
                                                DropdownMenuItem(
                                                    text = { Text(role.label()) },
                                                    onClick = { menuOpen = false; onRoleChange(account.adminId, role) }
                                                )
                                            }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Active")
                                    Switch(checked = account.active, onCheckedChange = { onActiveChange(account.adminId, it) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun AdminRole.label(): String = when (this) {
    AdminRole.OWNER -> "Owner"
    AdminRole.ADMINISTRATOR -> "Administrator"
    AdminRole.RESULTS_EDITOR -> "Results Editor"
    AdminRole.READ_ONLY -> "Read Only"
}
