package com.zulfiqaresports.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zulfiqaresports.app.data.local.RecordListRow
import com.zulfiqaresports.app.ui.players.PlayerRegistryViewModel
import com.zulfiqaresports.app.ui.records.RecordWorkflowViewModel
import com.zulfiqaresports.app.ui.components.BrandHeader
import com.zulfiqaresports.app.ui.components.EmptyState
import com.zulfiqaresports.app.ui.components.MainBottomBar
import com.zulfiqaresports.app.ui.components.SectionHeading
import com.zulfiqaresports.app.ui.components.SurfaceCard
import com.zulfiqaresports.app.ui.theme.ZfqColors

@Composable
fun HomeScreen(
    recordViewModel: RecordWorkflowViewModel,
    playerViewModel: PlayerRegistryViewModel,
    onNewRecord: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenRecord: (String) -> Unit,
    onOpenPlayers: () -> Unit,
    selectedTabName: String,
    onTabSelected: (String) -> Unit
) {
    val records by recordViewModel.records.collectAsState()
    val players by playerViewModel.players.collectAsState()

    Scaffold(
        containerColor = ZfqColors.Background,
        bottomBar = {
            MainBottomBar(
                selectedDestinationName = selectedTabName,
                onDestinationSelected = onTabSelected
            )
        }
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item { BrandHeader(onOpenSettings = onOpenSettings) }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        "DATABASE COLLECTOR",
                        color = ZfqColors.Gold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.1.sp
                    )
                    Text(
                        "Your esports records,\nin one organized place.",
                        color = ZfqColors.Text,
                        fontSize = 25.sp,
                        lineHeight = 31.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "Collect player details and match performance. Rankings are calculated in a later phase.",
                        color = ZfqColors.Muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ZfqColors.Red.copy(alpha = 0.55f), RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = ZfqColors.Surface)
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(ZfqColors.Red.copy(alpha = 0.16f), ZfqColors.Surface, ZfqColors.Surface)
                                )
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(13.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("START HERE", color = ZfqColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.7.sp)
                            Spacer(Modifier.weight(1f))
                            Text("01 / RECORD", color = ZfqColors.Subtle, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                        Text("Create a new record", color = ZfqColors.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Start a fresh player and match-statistics record with a fixed capacity of 48 players.", color = ZfqColors.Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        Button(
                            onClick = onNewRecord,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ZfqColors.Red, contentColor = ZfqColors.Text)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Text("  NEW RECORD", fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                            Spacer(Modifier.weight(1f))
                            Icon(Icons.Outlined.ArrowForward, contentDescription = null)
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShortcutCard(
                        title = "All records",
                        subtitle = "Browse saved records",
                        icon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = ZfqColors.Gold) },
                        modifier = Modifier.weight(1f),
                        onClick = onOpenRecords
                    )
                    ShortcutCard(
                        title = "Player database",
                        subtitle = "Find a player profile",
                        icon = { Icon(Icons.Outlined.Groups, contentDescription = null, tint = ZfqColors.Gold) },
                        modifier = Modifier.weight(1f),
                        onClick = onOpenPlayers
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeading("OVERVIEW")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(records.size.toString(), "Saved records", Modifier.weight(1f))
                        MetricTile(players.size.toString(), "Registered players", Modifier.weight(1f))
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeading("RECENT RECORDS", "VIEW ALL", onOpenRecords)
                    if (records.isEmpty()) {
                        EmptyState(
                            symbol = "⌁",
                            title = "No records yet",
                            message = "Create your first record and its 48 player positions will appear here."
                        )
                    } else {
                        records.take(3).forEach { row ->
                            RecentRecordCard(row = row, onClick = { onOpenRecord(row.record.id) })
                        }
                    }
                }
            }

            item {
                Text(
                    "Performance data only • No live game connection",
                    color = ZfqColors.Subtle,
                    fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun ShortcutCard(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    androidx.compose.material3.Card(
        onClick = onClick,
        modifier = modifier.border(1.dp, ZfqColors.Border, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ZfqColors.Surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            icon()
            Text(title, color = ZfqColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = ZfqColors.Muted, fontSize = 10.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun MetricTile(value: String, label: String, modifier: Modifier = Modifier) {
    SurfaceCard(modifier = modifier) {
        Text(value, color = ZfqColors.Text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(3.dp))
        Text(label, color = ZfqColors.Muted, fontSize = 10.sp)
    }
}


@Composable
private fun RecentRecordCard(row: RecordListRow, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().border(1.dp, ZfqColors.Border, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = ZfqColors.Surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(row.record.recordName, color = ZfqColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(row.record.displayId, color = ZfqColors.Gold, fontSize = 9.sp)
                Text("${row.filledCount}/48 players · ${row.statsCompleteCount}/48 stats", color = ZfqColors.Muted, fontSize = 8.sp)
            }
            Text("${row.statsCompleteCount}/48", color = ZfqColors.Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
