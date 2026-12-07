package com.zulfiqaresports.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zulfiqaresports.app.ui.components.StatusPill
import com.zulfiqaresports.app.ui.components.SurfaceCard
import com.zulfiqaresports.app.ui.records.RecordWorkflowViewModel
import com.zulfiqaresports.app.ui.theme.ZfqColors

@Composable
fun NewRecordScreen(
    viewModel: RecordWorkflowViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onRecordCreated: (String) -> Unit
) {
    var recordName by remember { mutableStateOf("") }
    val message by viewModel.message.collectAsState()
    val isCreating by viewModel.isCreatingRecord.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZfqColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.clip(CircleShape).background(ZfqColors.SurfaceRaised).border(1.dp, ZfqColors.Border, CircleShape)
            ) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = ZfqColors.Text)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("NEW RECORD", color = ZfqColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                Text("Create a 48-player dataset", color = ZfqColors.Muted, fontSize = 11.sp)
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.clip(CircleShape).background(ZfqColors.SurfaceRaised).border(1.dp, ZfqColors.Border, CircleShape)
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = ZfqColors.Text)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            StatusPill("PLAYER DATASET")
            Text("Start a new\nplayer record.", color = ZfqColors.Text, fontSize = 27.sp, lineHeight = 33.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "Create the record first, then add registered players or register new players directly into its 48 positions.",
                color = ZfqColors.Muted,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }

        SurfaceCard {
            Text("RECORD NAME", color = ZfqColors.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(9.dp))
            OutlinedTextField(
                value = recordName,
                onValueChange = { recordName = it.take(48) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("e.g. ZFQ Weekly Match 01", color = ZfqColors.Subtle, fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = ZfqColors.Text,
                    unfocusedTextColor = ZfqColors.Text,
                    focusedBorderColor = ZfqColors.Red,
                    unfocusedBorderColor = ZfqColors.Border,
                    cursorColor = ZfqColors.Red,
                    focusedContainerColor = ZfqColors.Background,
                    unfocusedContainerColor = ZfqColors.Background
                )
            )
            Text("${recordName.length}/48 characters", color = ZfqColors.Subtle, fontSize = 10.sp, modifier = Modifier.align(Alignment.End).padding(top = 4.dp))
        }

        SurfaceCard {
            InfoRow("PLAYER CAPACITY", "48 positions · fixed")
            Spacer(Modifier.height(13.dp))
            androidx.compose.material3.HorizontalDivider(color = ZfqColors.Border)
            Spacer(Modifier.height(13.dp))
            InfoRow("PLAYER SOURCE", "Existing registry or new registration")
            Spacer(Modifier.height(13.dp))
            androidx.compose.material3.HorizontalDivider(color = ZfqColors.Border)
            Spacer(Modifier.height(13.dp))
            InfoRow("SAVING", "Automatic local database storage")
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .background(ZfqColors.Gold.copy(alpha = 0.08f))
                .border(1.dp, ZfqColors.Gold.copy(alpha = 0.25f), RoundedCornerShape(15.dp))
                .padding(13.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Outlined.Info, contentDescription = null, tint = ZfqColors.Gold)
            Text(
                "Creating a record makes 48 empty slots. No player is added until you choose one. Player phone numbers stay private and are not shown in the review screen.",
                color = ZfqColors.Muted,
                fontSize = 11.sp,
                lineHeight = 17.sp
            )
        }

        if (!message.isNullOrBlank()) {
            Text(message.orEmpty(), color = ZfqColors.Gold, fontSize = 12.sp, lineHeight = 18.sp)
        }

        Button(
            onClick = { viewModel.createRecord(recordName, onRecordCreated) },
            enabled = recordName.trim().length >= 2 && !isCreating,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ZfqColors.Red,
                contentColor = ZfqColors.Text,
                disabledContainerColor = ZfqColors.SurfaceRaised,
                disabledContentColor = ZfqColors.Subtle
            )
        ) {
            Text(if (isCreating) "CREATING RECORD…" else "CREATE RECORD & ADD PLAYERS", fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.4.sp)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = ZfqColors.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text(value, color = ZfqColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
    }
}
