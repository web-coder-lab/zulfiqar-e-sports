package com.zulfiqaresports.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Database
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.zulfiqaresports.app.ui.components.StatusPill
import com.zulfiqaresports.app.ui.components.SurfaceCard
import com.zulfiqaresports.app.ui.theme.ZfqColors

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenScoringRules: () -> Unit,
    onOpenServerSettings: () -> Unit,
    onOpenDatabaseConnections: () -> Unit,
    onOpenAdminSecurity: () -> Unit,
    onOpenBackup: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape)) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = ZfqColors.Text)
            }
            Column {
                Text("Settings", color = ZfqColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("App preferences and system controls", color = ZfqColors.Muted, fontSize = 11.sp)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusPill("ADMIN CONFIGURATION")
            Text("System settings", color = ZfqColors.Text, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("Configure your secure server, database synchronization, backups and administrator access.", color = ZfqColors.Muted, fontSize = 12.sp, lineHeight = 18.sp)
        }

        ActionCard("SERVER URL", "Set the HTTPS FastAPI service address", Icons.Outlined.Dns, "CONFIGURE", onOpenServerSettings)
        ActionCard("DATABASE CONNECTIONS", "SQLite, Firebase, MongoDB and PostgreSQL", Icons.Outlined.Database, "OPEN CONNECTIONS", onOpenDatabaseConnections)
        ActionCard("BACKUP & RESTORE", "Create encrypted backup or restore a previous copy", Icons.Outlined.Backup, "OPEN BACKUP", onOpenBackup)
        ActionCard("ADMIN SECURITY", "Login, roles, admin accounts and audit trail", Icons.Outlined.Security, "ADMIN CONTROLS", onOpenAdminSecurity)

        SurfaceCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Calculate, contentDescription = null, tint = ZfqColors.Gold)
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("SCORING RULES", color = ZfqColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Set Kills, Damage and Survival weights", color = ZfqColors.Muted, fontSize = 10.sp)
                }
            }
            Button(
                onClick = onOpenScoringRules,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ZfqColors.Red, contentColor = ZfqColors.Text)
            ) { Text("CONFIGURE SCORING", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
        }

        SurfaceCard {
            Text("ZULFIQAR E SPORTS", color = ZfqColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(5.dp))
            Text("Version 0.10.0 · Integration update", color = ZfqColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("Admin-only data collector. No direct connection to the Free Fire game servers.", color = ZfqColors.Muted, fontSize = 11.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun ActionCard(title: String, subtitle: String, icon: ImageVector, button: String, onClick: () -> Unit) {
    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = ZfqColors.Gold)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = ZfqColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = ZfqColors.Muted, fontSize = 10.sp)
            }
        }
        OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(button, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
    }
}
