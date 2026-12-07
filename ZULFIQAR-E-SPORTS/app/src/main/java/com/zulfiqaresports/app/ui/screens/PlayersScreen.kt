package com.zulfiqaresports.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zulfiqaresports.app.data.local.PlayerEntity
import com.zulfiqaresports.app.ui.components.EmptyState
import com.zulfiqaresports.app.ui.components.MainBottomBar
import com.zulfiqaresports.app.ui.components.ScreenTitleBar
import com.zulfiqaresports.app.ui.components.StatusPill
import com.zulfiqaresports.app.ui.components.SurfaceCard
import com.zulfiqaresports.app.ui.players.PlayerRegistryViewModel
import com.zulfiqaresports.app.ui.theme.ZfqColors

@Composable
fun PlayersScreen(
    viewModel: PlayerRegistryViewModel,
    onOpenSettings: () -> Unit,
    selectedTab: String,
    onTabSelected: (String) -> Unit
) {
    val players by viewModel.players.collectAsState()
    val query by viewModel.searchQuery.collectAsState()
    val showArchived by viewModel.showArchived.collectAsState()
    val message by viewModel.message.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPlayerForm by rememberSaveable { mutableStateOf(false) }
    var editingPlayer by remember { mutableStateOf<PlayerEntity?>(null) }
    var selectedPlayer by remember { mutableStateOf<PlayerEntity?>(null) }

    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message!!)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        containerColor = ZfqColors.Background,
        bottomBar = { MainBottomBar(selectedTab, onTabSelected) },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            ScreenTitleBar(
                title = "Player Database",
                subtitle = "Local player identity registry",
                onOpenSettings = onOpenSettings
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill("ROOM · SQLITE · LOCAL")
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${players.size} ${if (players.size == 1) "PLAYER" else "PLAYERS"}",
                    color = ZfqColors.Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = viewModel::updateSearchQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search name, phone or UID", color = ZfqColors.Subtle, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = ZfqColors.Muted) },
                shape = RoundedCornerShape(14.dp),
                colors = playerFieldColors()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !showArchived,
                    onClick = { viewModel.setShowArchived(false) },
                    label = { Text("Active") }
                )
                FilterChip(
                    selected = showArchived,
                    onClick = { viewModel.setShowArchived(true) },
                    label = { Text("All / Archived") }
                )
                Spacer(Modifier.weight(1f))
                if (!showArchived) {
                    Button(
                        onClick = {
                            editingPlayer = null
                            showPlayerForm = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZfqColors.Red,
                            contentColor = ZfqColors.Text
                        ),
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 9.dp)
                    ) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = null)
                        Text(" Add", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (players.isEmpty()) {
                EmptyState(
                    symbol = "◎",
                    title = if (query.isNotBlank()) "No matching players" else if (showArchived) "No player records" else "No players registered",
                    message = if (query.isNotBlank()) {
                        "Name, phone number ya UID check karke dobara search karein."
                    } else if (showArchived) {
                        "Registered aur archived player records yahan nazar aayenge."
                    } else {
                        "Add Player se player ka naam, mobile number aur Free Fire UID local database mein save karein."
                    },
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    items(players, key = { it.id }) { player ->
                        PlayerRow(
                            player = player,
                            onView = { selectedPlayer = player },
                            onEdit = {
                                editingPlayer = player
                                showPlayerForm = true
                            },
                            onArchive = { viewModel.archivePlayer(player) },
                            onRestore = { viewModel.restorePlayer(player) }
                        )
                    }
                }
            }
        }
    }

    if (showPlayerForm) {
        PlayerFormDialog(
            existing = editingPlayer,
            onDismiss = { showPlayerForm = false },
            onSave = { name, phone, uid ->
                viewModel.savePlayer(editingPlayer, name, phone, uid)
                showPlayerForm = false
            }
        )
    }

    selectedPlayer?.let { player ->
        PlayerDetailsDialog(player = player, onDismiss = { selectedPlayer = null })
    }
}

@Composable
private fun PlayerRow(
    player: PlayerEntity,
    onView: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit
) {
    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = player.playerName,
                    color = ZfqColors.Text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text("UID  ${player.freeFireUid}", color = ZfqColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("Mobile  ${maskPhone(player.phoneNumber)}", color = ZfqColors.Muted, fontSize = 11.sp)
                if (player.isArchived) {
                    Text("ARCHIVED", color = ZfqColors.Subtle, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Row {
                    IconButton(onClick = onView) {
                        Icon(Icons.Outlined.Visibility, contentDescription = "View player", tint = ZfqColors.Muted)
                    }
                    if (!player.isArchived) {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit player", tint = ZfqColors.Gold)
                        }
                        IconButton(onClick = onArchive) {
                            Icon(Icons.Outlined.Archive, contentDescription = "Archive player", tint = ZfqColors.Red)
                        }
                    } else {
                        IconButton(onClick = onRestore) {
                            Icon(Icons.Outlined.Unarchive, contentDescription = "Restore player", tint = ZfqColors.Green)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerFormDialog(
    existing: PlayerEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.playerName.orEmpty()) }
    var phone by rememberSaveable(existing?.id) { mutableStateOf(existing?.phoneNumber.orEmpty()) }
    var uid by rememberSaveable(existing?.id) { mutableStateOf(existing?.freeFireUid.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZfqColors.Surface,
        title = {
            Text(
                if (existing == null) "Register Player" else "Edit Player",
                color = ZfqColors.Text,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("All three fields are required.", color = ZfqColors.Muted, fontSize = 11.sp)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Player name") },
                    singleLine = true,
                    colors = playerFieldColors()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(20) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Mobile number") },
                    placeholder = { Text("03xxxxxxxxx") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    colors = playerFieldColors()
                )
                OutlinedTextField(
                    value = uid,
                    onValueChange = { uid = it.filter(Char::isDigit).take(20) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Free Fire UID") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = playerFieldColors()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, uid) },
                colors = ButtonDefaults.buttonColors(containerColor = ZfqColors.Red)
            ) {
                Text("Save Player", color = ZfqColors.Text)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = ZfqColors.Muted) }
        }
    )
}

@Composable
private fun PlayerDetailsDialog(player: PlayerEntity, onDismiss: () -> Unit) {
    var revealPhone by rememberSaveable(player.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZfqColors.Surface,
        title = { Text("Player Profile", color = ZfqColors.Text, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ProfileValue("PLAYER NAME", player.playerName)
                ProfileValue("FREE FIRE UID", player.freeFireUid)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("PRIVATE MOBILE NUMBER", color = ZfqColors.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (revealPhone) player.phoneNumber else maskPhone(player.phoneNumber),
                            color = ZfqColors.Text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { revealPhone = !revealPhone }) {
                            Icon(
                                if (revealPhone) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (revealPhone) "Hide mobile number" else "Reveal mobile number",
                                tint = ZfqColors.Gold
                            )
                        }
                    }
                }
                ProfileValue("REGISTERED", java.text.DateFormat.getDateInstance().format(java.util.Date(player.createdAt)))
                Text(
                    "Mobile number sirf profile khol kar reveal hota hai. Is phase mein data isi device ke app-private database mein rehta hai.",
                    color = ZfqColors.Subtle,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = ZfqColors.Gold) }
        }
    )
}

@Composable
private fun ProfileValue(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = ZfqColors.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(value, color = ZfqColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
@Composable
private fun playerFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = ZfqColors.Text,
    unfocusedTextColor = ZfqColors.Text,
    focusedBorderColor = ZfqColors.Red,
    unfocusedBorderColor = ZfqColors.Border,
    focusedLabelColor = ZfqColors.Gold,
    unfocusedLabelColor = ZfqColors.Muted,
    cursorColor = ZfqColors.Red,
    focusedContainerColor = ZfqColors.Background,
    unfocusedContainerColor = ZfqColors.Background
)

private fun maskPhone(phone: String): String {
    val visiblePrefixLength = if (phone.startsWith("+")) 3 else 2
    val visiblePrefix = phone.take(visiblePrefixLength.coerceAtMost(phone.length))
    val hiddenCount = (phone.length - visiblePrefix.length).coerceAtLeast(5)
    return visiblePrefix + "•".repeat(hiddenCount)
}
