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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.zulfiqaresports.app.data.local.PlayerEntity
import com.zulfiqaresports.app.data.local.RecordSlotRow
import com.zulfiqaresports.app.ui.components.StatusPill
import com.zulfiqaresports.app.ui.records.RecordWorkflowViewModel
import com.zulfiqaresports.app.ui.theme.ZfqColors

@Composable
fun RecordEditorScreen(
    viewModel: RecordWorkflowViewModel,
    onBack: () -> Unit,
    onReview: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val record by viewModel.activeRecord.collectAsState()
    val slots by viewModel.slots.collectAsState()
    val message by viewModel.message.collectAsState()
    var selectedSlot by rememberSaveable { mutableIntStateOf(0) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var showNewPlayer by rememberSaveable { mutableStateOf(false) }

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
                Text("PLAYER DATA ENTRY", color = ZfqColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(record?.displayId ?: "Loading record…", color = ZfqColors.Muted, fontSize = 10.sp)
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.clip(CircleShape).background(ZfqColors.SurfaceRaised).border(1.dp, ZfqColors.Border, CircleShape)) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = ZfqColors.Text)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ZfqColors.Surface).border(1.dp, ZfqColors.Border, RoundedCornerShape(16.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(record?.recordName ?: "Record", color = ZfqColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                StatusPill("$filled / 48 PLAYERS")
                Text("${48 - filled} slots remaining", color = ZfqColors.Muted, fontSize = 10.sp)
            }
            androidx.compose.material3.LinearProgressIndicator(
                progress = { filled / 48f },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = ZfqColors.Red,
                trackColor = ZfqColors.SurfaceRaised
            )
        }

        Text("Select a slot to add or replace a player. Changes save automatically.", color = ZfqColors.Muted, fontSize = 11.sp, lineHeight = 16.sp)

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            items(slots, key = { "${it.slot.recordId}-${it.slot.slotNumber}" }) { slot ->
                PlayerSlotCard(slot = slot, onClick = {
                    selectedSlot = slot.slot.slotNumber
                    viewModel.updatePlayerSearch("")
                    showPicker = true
                })
            }
        }

        if (!message.isNullOrBlank()) {
            Text(message.orEmpty(), color = ZfqColors.Gold, fontSize = 10.sp, lineHeight = 15.sp, maxLines = 2)
        }

        Button(
            onClick = onReview,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ZfqColors.Red, contentColor = ZfqColors.Text)
        ) {
            Text("REVIEW ALL 48 PLAYERS", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }

    if (showPicker) {
        PlayerPickerDialog(
            viewModel = viewModel,
            slotNumber = selectedSlot,
            currentSlot = slots.firstOrNull { it.slot.slotNumber == selectedSlot },
            onDismiss = { showPicker = false },
            onChoose = { player -> viewModel.assignExistingPlayer(selectedSlot, player); showPicker = false },
            onAddNew = { showPicker = false; showNewPlayer = true },
            onClear = { viewModel.clearSlot(selectedSlot); showPicker = false }
        )
    }

    if (showNewPlayer) {
        NewPlayerForSlotDialog(
            slotNumber = selectedSlot,
            onDismiss = { showNewPlayer = false },
            onSave = { name, phone, uid ->
                viewModel.addNewPlayerToSlot(selectedSlot, name, phone, uid)
                showNewPlayer = false
            }
        )
    }
}

@Composable
private fun PlayerSlotCard(slot: RecordSlotRow, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().border(1.dp, ZfqColors.Border, RoundedCornerShape(13.dp)),
        shape = RoundedCornerShape(13.dp),
        colors = CardDefaults.cardColors(containerColor = if (slot.slot.playerId == null) ZfqColors.Surface else ZfqColors.SurfaceRaised)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Text(slot.slot.slotNumber.toString().padStart(2, '0'), color = ZfqColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Black)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(slot.playerName ?: "Empty player slot", color = if (slot.playerName == null) ZfqColors.Muted else ZfqColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(slot.freeFireUid?.let { "UID: $it" } ?: "Tap to select registered player or add new", color = ZfqColors.Subtle, fontSize = 10.sp)
            }
            Icon(
                imageVector = if (slot.slot.playerId == null) Icons.Outlined.PersonAddAlt1 else Icons.Outlined.SwapHoriz,
                contentDescription = if (slot.slot.playerId == null) "Add player" else "Replace player",
                tint = if (slot.slot.playerId == null) ZfqColors.Gold else ZfqColors.Muted
            )
        }
    }
}

@Composable
private fun PlayerPickerDialog(
    viewModel: RecordWorkflowViewModel,
    slotNumber: Int,
    currentSlot: RecordSlotRow?,
    onDismiss: () -> Unit,
    onChoose: (PlayerEntity) -> Unit,
    onAddNew: () -> Unit,
    onClear: () -> Unit
) {
    val players by viewModel.availablePlayers.collectAsState()
    val query by viewModel.playerSearchQuery.collectAsState()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier.fillMaxWidth(0.92f).clip(RoundedCornerShape(20.dp)).background(ZfqColors.Surface).border(1.dp, ZfqColors.Border, RoundedCornerShape(20.dp)).padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("SELECT PLAYER · SLOT $slotNumber", color = ZfqColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (currentSlot?.playerName != null) {
                Text("Current: ${currentSlot.playerName}", color = ZfqColors.Muted, fontSize = 11.sp)
            }
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::updatePlayerSearch,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search name, mobile or UID", color = ZfqColors.Subtle, fontSize = 12.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = ZfqColors.Text,
                    unfocusedTextColor = ZfqColors.Text,
                    focusedBorderColor = ZfqColors.Red,
                    unfocusedBorderColor = ZfqColors.Border,
                    cursorColor = ZfqColors.Red
                )
            )
            Button(
                onClick = onAddNew,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ZfqColors.Red, contentColor = ZfqColors.Text)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("REGISTER A NEW PLAYER", fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
            Text("EXISTING PLAYERS", color = ZfqColors.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            if (players.isEmpty()) {
                Text("No available registered players found. You can add a new player above.", color = ZfqColors.Muted, fontSize = 11.sp, lineHeight = 16.sp)
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 270.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(players, key = { it.id }) { player ->
                        Card(
                            onClick = { onChoose(player) },
                            colors = CardDefaults.cardColors(containerColor = ZfqColors.Background),
                            shape = RoundedCornerShape(11.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(player.playerName, color = ZfqColors.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("UID: ${player.freeFireUid}", color = ZfqColors.Muted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
            if (currentSlot?.slot?.playerId != null) {
                TextButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) {
                    Text("REMOVE PLAYER FROM THIS SLOT", color = ZfqColors.Red, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text("CLOSE", color = ZfqColors.Muted)
            }
        }
    }
}

@Composable
private fun NewPlayerForSlotDialog(
    slotNumber: Int,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var uid by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZfqColors.Surface,
        title = { Text("REGISTER PLAYER · SLOT $slotNumber", color = ZfqColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlayerField(value = name, onValueChange = { name = it.take(60) }, label = "Player name")
                PlayerField(value = phone, onValueChange = { phone = it.take(16) }, label = "Mobile number", keyboardType = KeyboardType.Phone)
                PlayerField(value = uid, onValueChange = { uid = it.filter(Char::isDigit).take(20) }, label = "Free Fire UID", keyboardType = KeyboardType.Number)
                Text("All fields are required. The player will also be saved in the main Player Database.", color = ZfqColors.Muted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, phone, uid) }, enabled = name.isNotBlank() && phone.isNotBlank() && uid.isNotBlank()) {
                Text("SAVE & ADD", color = ZfqColors.Gold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = ZfqColors.Muted) } }
    )
}

@Composable
private fun PlayerField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = ZfqColors.Text,
            unfocusedTextColor = ZfqColors.Text,
            focusedLabelColor = ZfqColors.Gold,
            unfocusedLabelColor = ZfqColors.Muted,
            focusedBorderColor = ZfqColors.Red,
            unfocusedBorderColor = ZfqColors.Border,
            cursorColor = ZfqColors.Red
        )
    )
}
