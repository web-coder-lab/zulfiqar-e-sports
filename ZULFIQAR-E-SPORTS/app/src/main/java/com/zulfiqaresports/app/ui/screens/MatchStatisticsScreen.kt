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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zulfiqaresports.app.data.local.RecordSlotRow
import com.zulfiqaresports.app.ui.components.StatusPill
import com.zulfiqaresports.app.ui.records.RecordWorkflowViewModel
import com.zulfiqaresports.app.ui.theme.ZfqColors

@Composable
fun MatchStatisticsScreen(
    viewModel: RecordWorkflowViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val record by viewModel.activeRecord.collectAsState()
    val slots by viewModel.slots.collectAsState()
    val message by viewModel.message.collectAsState()
    val assignedSlots = slots.filter { it.slot.playerId != null }
    val completeCount = assignedSlots.count {
        it.slot.kills != null && it.slot.damage != null && it.slot.survivalSeconds != null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZfqColors.Background)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(ZfqColors.SurfaceRaised)
                    .border(1.dp, ZfqColors.Border, CircleShape)
            ) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = ZfqColors.Text)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("MATCH STATISTICS", color = ZfqColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(record?.displayId ?: "Loading record…", color = ZfqColors.Muted, fontSize = 9.sp)
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(ZfqColors.SurfaceRaised)
                    .border(1.dp, ZfqColors.Border, CircleShape)
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = ZfqColors.Text)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .background(ZfqColors.Surface)
                .border(1.dp, ZfqColors.Border, RoundedCornerShape(15.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(record?.recordName ?: "Record", color = ZfqColors.Text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StatusPill("$completeCount / 48 COMPLETE")
                Spacer(Modifier.weight(1f))
                Text("${48 - completeCount} remaining", color = ZfqColors.Muted, fontSize = 9.sp)
            }
            androidx.compose.material3.LinearProgressIndicator(
                progress = { completeCount / 48f },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = ZfqColors.Red,
                trackColor = ZfqColors.SurfaceRaised
            )
            Text(
                "Har field change automatically save hoti hai. Survival total seconds mein enter karein (754 = 12 min 34 sec). Player replace karne se pehle stats clear karein.",
                color = ZfqColors.Muted,
                fontSize = 9.sp,
                lineHeight = 13.sp
            )
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("PLAYER PERFORMANCE", color = ZfqColors.Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Spacer(Modifier.weight(1f))
            Text("AUTO-SAVE", color = ZfqColors.Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            items(assignedSlots, key = { "stats-${it.slot.recordId}-${it.slot.slotNumber}" }) { slot ->
                MatchStatsCard(
                    slot = slot,
                    onKillsChange = { value -> viewModel.updateKills(slot.slot.slotNumber, value) },
                    onDamageChange = { value -> viewModel.updateDamage(slot.slot.slotNumber, value) },
                    onSurvivalChange = { value -> viewModel.updateSurvivalSeconds(slot.slot.slotNumber, value) },
                    onBooyahChange = { value -> viewModel.updateBooyah(slot.slot.slotNumber, value) }
                )
            }
        }

        if (!message.isNullOrBlank()) {
            Text(message.orEmpty(), color = ZfqColors.Gold, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }

        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(13.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ZfqColors.SurfaceRaised, contentColor = ZfqColors.Text)
        ) {
            Text("BACK TO PLAYER REVIEW", fontWeight = FontWeight.Bold, fontSize = 10.sp)
        }
    }
}

@Composable
private fun MatchStatsCard(
    slot: RecordSlotRow,
    onKillsChange: (Int?) -> Unit,
    onDamageChange: (Int?) -> Unit,
    onSurvivalChange: (Int?) -> Unit,
    onBooyahChange: (Boolean) -> Unit
) {
    val slotNumber = slot.slot.slotNumber
    val recordId = slot.slot.recordId
    var killsText by rememberSaveable(recordId, slotNumber) { mutableStateOf(slot.slot.kills?.toString().orEmpty()) }
    var damageText by rememberSaveable(recordId, slotNumber) { mutableStateOf(slot.slot.damage?.toString().orEmpty()) }
    var survivalText by rememberSaveable(recordId, slotNumber) { mutableStateOf(slot.slot.survivalSeconds?.toString().orEmpty()) }

    Card(
        modifier = Modifier.fillMaxWidth().border(1.dp, ZfqColors.Border, RoundedCornerShape(13.dp)),
        shape = RoundedCornerShape(13.dp),
        colors = CardDefaults.cardColors(containerColor = ZfqColors.Surface)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(slotNumber.toString().padStart(2, '0'), color = ZfqColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(slot.playerName ?: "Player", color = ZfqColors.Text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("UID: ${slot.freeFireUid.orEmpty()}", color = ZfqColors.Subtle, fontSize = 8.sp)
                }
                val complete = slot.slot.kills != null && slot.slot.damage != null && slot.slot.survivalSeconds != null
                Text(if (complete) "SAVED" else "PENDING", color = if (complete) ZfqColors.Gold else ZfqColors.Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatNumberField(
                    value = killsText,
                    label = "KILLS",
                    maxLength = 3,
                    modifier = Modifier.weight(0.85f),
                    onValueChange = { text -> killsText = text; onKillsChange(text.toIntOrNull()) }
                )
                StatNumberField(
                    value = damageText,
                    label = "DAMAGE",
                    maxLength = 6,
                    modifier = Modifier.weight(1.1f),
                    onValueChange = { text -> damageText = text; onDamageChange(text.toIntOrNull()) }
                )
                StatNumberField(
                    value = survivalText,
                    label = "SURVIVAL SEC",
                    maxLength = 5,
                    modifier = Modifier.weight(1.1f),
                    onValueChange = { text -> survivalText = text; onSurvivalChange(text.toIntOrNull()) }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Checkbox(
                    checked = slot.slot.booyah == true,
                    onCheckedChange = onBooyahChange,
                    colors = CheckboxDefaults.colors(
                        checkedColor = ZfqColors.Red,
                        uncheckedColor = ZfqColors.Muted,
                        checkmarkColor = ZfqColors.Text
                    ),
                    modifier = Modifier.width(34.dp)
                )
                Text("BOOYAH", color = ZfqColors.Text, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("(optional)", color = ZfqColors.Muted, fontSize = 8.sp)
            }
        }
    }
}

@Composable
private fun StatNumberField(
    value: String,
    label: String,
    maxLength: Int,
    modifier: Modifier,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw -> onValueChange(raw.filter(Char::isDigit).take(maxLength)) },
        modifier = modifier,
        label = { Text(label, fontSize = 8.sp, maxLines = 1) },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = ZfqColors.Text),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(9.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = ZfqColors.Text,
            unfocusedTextColor = ZfqColors.Text,
            focusedBorderColor = ZfqColors.Red,
            unfocusedBorderColor = ZfqColors.Border,
            focusedLabelColor = ZfqColors.Gold,
            unfocusedLabelColor = ZfqColors.Muted,
            cursorColor = ZfqColors.Red
        )
    )
}
