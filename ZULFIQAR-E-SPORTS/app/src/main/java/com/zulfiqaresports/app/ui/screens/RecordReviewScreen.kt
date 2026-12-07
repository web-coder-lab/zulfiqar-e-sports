package com.zulfiqaresports.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zulfiqaresports.app.data.local.RecordSlotRow
import com.zulfiqaresports.app.ui.components.StatusPill
import com.zulfiqaresports.app.ui.records.RecordWorkflowViewModel
import com.zulfiqaresports.app.ui.theme.ZfqColors

@Composable
fun RecordReviewScreen(
    viewModel: RecordWorkflowViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStatistics: () -> Unit
) {
    val record by viewModel.activeRecord.collectAsState()
    val slots by viewModel.slots.collectAsState()
    val filled = slots.count { it.slot.playerId != null }

    Column(
        modifier = Modifier.fillMaxSize().background(ZfqColors.Background).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape).background(ZfqColors.SurfaceRaised).border(1.dp, ZfqColors.Border, CircleShape)) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = ZfqColors.Text)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("REVIEW PLAYER DATA", color = ZfqColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(record?.displayId ?: "Loading record…", color = ZfqColors.Muted, fontSize = 10.sp)
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.clip(CircleShape).background(ZfqColors.SurfaceRaised).border(1.dp, ZfqColors.Border, CircleShape)) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = ZfqColors.Text)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(ZfqColors.Surface).padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(record?.recordName ?: "Record", color = ZfqColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            StatusPill("$filled / 48 PLAYERS ADDED")
            Text(
                if (filled == 48) "All player positions are filled. Review names and UIDs before proceeding."
                else "${48 - filled} positions are still empty. You can return to editing any time.",
                color = ZfqColors.Muted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(slots, key = { "review-${it.slot.recordId}-${it.slot.slotNumber}" }) { slot ->
                ReviewSlotRow(slot)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Button(
                onClick = onOpenStatistics,
                enabled = filled == 48,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ZfqColors.Red,
                    contentColor = ZfqColors.Text,
                    disabledContainerColor = ZfqColors.SurfaceRaised,
                    disabledContentColor = ZfqColors.Subtle
                )
            ) {
                Text("CONTINUE TO MATCH STATISTICS", fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("BACK TO EDIT PLAYER DATA", color = ZfqColors.Muted, fontSize = 10.sp)
            }
            if (filled < 48) {
                Text("Pehle tamam 48 player slots fill karein.", color = ZfqColors.Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun ReviewSlotRow(slot: RecordSlotRow) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(ZfqColors.Surface).padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(slot.slot.slotNumber.toString().padStart(2, '0'), color = ZfqColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Black)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(slot.playerName ?: "Empty slot", color = if (slot.playerName == null) ZfqColors.Muted else ZfqColors.Text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text(slot.freeFireUid?.let { "UID: $it" } ?: "Not assigned", color = ZfqColors.Subtle, fontSize = 9.sp)
        }
        Text(if (slot.slot.playerId == null) "EMPTY" else "ADDED", color = if (slot.slot.playerId == null) ZfqColors.Subtle else ZfqColors.Gold, fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}
