package com.zulfiqaresports.app.results.ui

import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zulfiqaresports.app.results.domain.ReportFormatters
import com.zulfiqaresports.app.results.domain.ResultRanking
import com.zulfiqaresports.app.results.model.ResultReport

private val ScreenBlack = Color(0xFF0B0B0F)
private val CardBlack = Color(0xFF17171E)
private val Crimson = Color(0xFFE04450)
private val Gold = Color(0xFFE2B957)
private val SecondaryText = Color(0xFFA8A8B1)

/**
 * UI-only screen. The host app owns document-picker launchers and invokes
 * ResultExportService from a background dispatcher when a URI is returned.
 */
@Composable
fun ResultsScreen(
    report: ResultReport,
    onExportPng: () -> Unit,
    onExportPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rankedPlayers = remember(report.players) { ResultRanking.rank(report.players) }
    val isComplete = report.players.size == 48
    val totalKills = rankedPlayers.sumOf { it.player.kills }
    val totalDamage = rankedPlayers.sumOf { it.player.damage.toLong() }

    Surface(modifier = modifier.fillMaxSize(), color = ScreenBlack) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("ZULFIQAR E SPORTS", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("FINAL RESULTS", color = Crimson, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Text("${rankedPlayers.size}/48", color = Gold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(containerColor = CardBlack), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(report.recordName, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Record ID: ${report.recordId}", color = SecondaryText, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        SummaryValue("TOTAL KILLS", totalKills.toString())
                        SummaryValue("TOTAL DAMAGE", totalDamage.toString())
                        SummaryValue("PLAYERS", "${rankedPlayers.size}/48")
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onExportPng,
                    enabled = isComplete,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Crimson)
                ) { Text("EXPORT PNG", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = onExportPdf,
                    enabled = isComplete,
                    modifier = Modifier.weight(1f)
                ) { Text("EXPORT PDF", color = Color.White, fontWeight = FontWeight.Bold) }
            }
            if (!isComplete) {
                Text(
                    "Final export unlocks when all 48 player results are available.",
                    color = Gold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().background(Crimson).padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HeaderCell("RANK", Modifier.weight(0.5f))
                HeaderCell("PLAYER / UID", Modifier.weight(1.8f))
                HeaderCell("B", Modifier.weight(0.38f))
                HeaderCell("K", Modifier.weight(0.3f))
                HeaderCell("DMG", Modifier.weight(0.5f))
                HeaderCell("SCORE", Modifier.weight(0.6f))
            }

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items(rankedPlayers, key = { it.player.playerId }) { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().background(CardBlack).padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            item.rank.toString(),
                            modifier = Modifier.weight(0.5f),
                            color = when (item.rank) { 1 -> Gold; 2 -> Color.LightGray; 3 -> Color(0xFFCD936B); else -> Color.White },
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Column(modifier = Modifier.weight(1.8f)) {
                            Text(item.player.displayName, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("UID: ${item.player.uid}", color = SecondaryText, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(if (item.player.booyah) "YES" else "—", modifier = Modifier.weight(0.38f), color = if (item.player.booyah) Color(0xFF69C58A) else SecondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(item.player.kills.toString(), modifier = Modifier.weight(0.3f), color = Color.White, fontSize = 12.sp)
                        Text(item.player.damage.toString(), modifier = Modifier.weight(0.5f), color = Color.White, fontSize = 12.sp)
                        Text(ReportFormatters.score(item.player.score), modifier = Modifier.weight(0.6f), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(
                "Ranking: Score → Kills → Damage → Survival. BOOYAH does not decide the winner.",
                color = SecondaryText,
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun SummaryValue(label: String, value: String) {
    Column {
        Text(label, color = SecondaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(value, color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HeaderCell(label: String, modifier: Modifier) {
    Text(label, modifier = modifier, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
}
