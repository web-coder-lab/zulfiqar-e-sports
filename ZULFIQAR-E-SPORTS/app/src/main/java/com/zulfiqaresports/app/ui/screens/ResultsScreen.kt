package com.zulfiqaresports.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zulfiqaresports.app.data.local.LifetimePlayerStatsRow
import com.zulfiqaresports.app.data.local.RecordListRow
import com.zulfiqaresports.app.ui.components.EmptyState
import com.zulfiqaresports.app.ui.components.MainBottomBar
import com.zulfiqaresports.app.ui.components.ScreenTitleBar
import com.zulfiqaresports.app.ui.components.StatusPill
import com.zulfiqaresports.app.ui.components.SurfaceCard
import com.zulfiqaresports.app.ui.records.RecordWorkflowViewModel
import com.zulfiqaresports.app.ui.theme.ZfqColors

@Composable
fun ResultsScreen(
    viewModel: RecordWorkflowViewModel,
    onOpenRanking: (String) -> Unit,
    onOpenSettings: () -> Unit,
    selectedTab: String,
    onTabSelected: (String) -> Unit
) {
    val records by viewModel.records.collectAsState()
    val lifetime by viewModel.lifetimeLeaderboard.collectAsState()

    Scaffold(
        containerColor = ZfqColors.Background,
        bottomBar = { MainBottomBar(selectedTab, onTabSelected) }
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            item { ScreenTitleBar("Results & Rankings", "Record scores and lifetime player totals", onOpenSettings) }
            item { StatusPill("AUTOMATIC CALCULATOR · PHASE 5") }
            item {
                Text("RECORD RANKINGS", color = ZfqColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
            if (records.isEmpty()) {
                item {
                    EmptyState(
                        symbol = "♜",
                        title = "No records available",
                        message = "Create a record and enter player statistics. Its calculated ranking will appear here."
                    )
                }
            } else {
                items(records, key = { "ranking-${it.record.id}" }) { row ->
                    RankingRecordCard(row, onClick = { onOpenRanking(row.record.id) })
                }
            }
            item {
                Column(modifier = Modifier.padding(top = 9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("LIFETIME PLAYER LEADERBOARD", color = ZfqColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Sorted by total kills, then damage, then survival time", color = ZfqColors.Muted, fontSize = 8.sp)
                }
            }
            if (lifetime.isEmpty()) {
                item {
                    SurfaceCard {
                        Text("No lifetime statistics yet", color = ZfqColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Player totals will automatically build from saved match records. A record is counted once from its stored player slot.", color = ZfqColors.Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    }
                }
            } else {
                itemsIndexed(lifetime, key = { _, row -> "life-${row.playerId}" }) { index, row ->
                    LifetimePlayerCard(rank = index + 1, row = row)
                }
            }
        }
    }
}

@Composable
private fun RankingRecordCard(row: RecordListRow, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = ZfqColors.Surface),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(15.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(row.record.recordName, color = ZfqColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(row.record.displayId, color = ZfqColors.Gold, fontSize = 9.sp)
                Text("${row.filledCount}/48 players · ${row.statsCompleteCount}/48 complete", color = ZfqColors.Muted, fontSize = 9.sp)
            }
            Text("VIEW  ›", color = ZfqColors.Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LifetimePlayerCard(rank: Int, row: LifetimePlayerStatsRow) {
    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("#$rank", color = if (rank == 1) ZfqColors.Gold else ZfqColors.Muted, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Column(modifier = Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(row.playerName, color = ZfqColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("UID: ${row.freeFireUid}", color = ZfqColors.Muted, fontSize = 9.sp)
                Text("${row.recordCount} records · ${row.completedRecordCount} complete", color = ZfqColors.Subtle, fontSize = 8.sp)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${row.totalKills} K", color = ZfqColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                Text("${row.totalDamage} DMG", color = ZfqColors.Text, fontSize = 9.sp)
                Text("${formatDuration(row.totalSurvivalSeconds)} SURV", color = ZfqColors.Muted, fontSize = 8.sp)
            }
        }
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
