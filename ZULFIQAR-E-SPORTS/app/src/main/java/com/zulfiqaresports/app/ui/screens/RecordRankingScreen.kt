package com.zulfiqaresports.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zulfiqaresports.app.domain.RankedPlayer
import com.zulfiqaresports.app.ui.components.EmptyState
import com.zulfiqaresports.app.ui.components.StatusPill
import com.zulfiqaresports.app.ui.records.RecordWorkflowViewModel
import com.zulfiqaresports.app.ui.theme.ZfqColors
import java.util.Locale

@Composable
fun RecordRankingScreen(
    viewModel: RecordWorkflowViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFinalReport: () -> Unit = {}
) {
    val ranking by viewModel.activeRanking.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().background(ZfqColors.Background).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape)) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = ZfqColors.Text)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("AUTOMATIC RANKING", color = ZfqColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(ranking?.record?.displayId ?: "Loading record…", color = ZfqColors.Muted, fontSize = 9.sp)
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.clip(CircleShape)) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = ZfqColors.Text)
            }
        }

        if (ranking == null) {
            EmptyState("…", "Loading ranking", "Saved record performance is being read from the local database.")
        } else {
            val current = ranking!!
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                    .background(ZfqColors.Surface)
                    .border(1.dp, ZfqColors.Border, RoundedCornerShape(15.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(current.record.recordName, color = ZfqColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                StatusPill(if (current.isFinal) "FINAL · 48/48 COMPLETE" else "PROVISIONAL · ${current.completeCount}/48 COMPLETE")
                LinearProgressIndicator(
                    progress = { current.completeCount / 48f },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    color = ZfqColors.Red,
                    trackColor = ZfqColors.SurfaceRaised
                )
                Text("Players assigned: ${current.assignedCount}/48 · Complete statistics: ${current.completeCount}/48", color = ZfqColors.Muted, fontSize = 9.sp)
                Text(
                    "Weights: Kills ${current.record.killsWeight}% · Damage ${current.record.damageWeight}% · Survival ${current.record.survivalWeight}%",
                    color = ZfqColors.Muted, fontSize = 9.sp
                )
                if (!current.isFinal) {
                    Text(
                        "Yeh provisional ranking hai. 48 players ke tamam Kills, Damage aur Survival records complete hone par final hogi. New data se normalization aur ranks change ho sakte hain.",
                        color = ZfqColors.Gold, fontSize = 9.sp, lineHeight = 14.sp
                    )
                } else {
                    Button(
                        onClick = onOpenFinalReport,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ZfqColors.Red, contentColor = ZfqColors.Text)
                    ) {
                        Text("OPEN FINAL RESULTS & EXPORT", fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${current.players.size} RANKED PLAYERS", color = ZfqColors.Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("BOOYAH DOES NOT ADD POINTS", color = ZfqColors.Subtle, fontSize = 8.sp)
            }

            if (current.players.isEmpty()) {
                EmptyState("◎", "No calculated scores", "At least one player's Kills, Damage and Survival fields must all be entered.")
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(current.players, key = { it.playerId }) { player ->
                        RankedPlayerCard(player)
                    }
                }
            }
        }
    }
}

@Composable
private fun RankedPlayerCard(player: RankedPlayer) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = ZfqColors.Surface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (player.rank == 1) "#1" else "#${player.rank}",
                    color = if (player.rank == 1) ZfqColors.Gold else ZfqColors.Text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black
                )
                Column(modifier = Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(player.playerName, color = ZfqColors.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("UID: ${player.uid} · SLOT ${player.slotNumber}", color = ZfqColors.Muted, fontSize = 8.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(String.format(Locale.US, "%.2f", player.totalScore), color = ZfqColors.Gold, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    Text("POINTS", color = ZfqColors.Subtle, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric("KILLS", player.kills.toString(), player.killsPoints)
                Metric("DAMAGE", player.damage.toString(), player.damagePoints)
                Metric("SURVIVAL", formatSurvival(player.survivalSeconds), player.survivalPoints)
            }
            if (player.booyah == true) {
                Text("BOOYAH", color = ZfqColors.Gold, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, points: Double) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = ZfqColors.Subtle, fontSize = 7.sp, fontWeight = FontWeight.Bold)
        Text(value, color = ZfqColors.Text, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        Text("${String.format(Locale.US, "%.2f", points)} pts", color = ZfqColors.Muted, fontSize = 8.sp)
    }
}

private fun formatSurvival(seconds: Int): String = "${seconds / 60}m ${seconds % 60}s"
