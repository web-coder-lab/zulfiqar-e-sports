package com.zulfiqaresports

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.zulfiqaresports.data.LifetimeRow
import com.zulfiqaresports.data.Player
import com.zulfiqaresports.data.Slot
import com.zulfiqaresports.data.Tournament
import com.zulfiqaresports.data.ZfqRepository
import com.zulfiqaresports.domain.ScoreWeights
import com.zulfiqaresports.poster.PosterMaker
import com.zulfiqaresports.storage.FolderStore
import com.zulfiqaresports.sync.FirebaseConnector
import kotlinx.coroutines.launch

@Composable
fun TournamentList(repo: ZfqRepository, nav: NavHostController) {
    val items by repo.tournaments().collectAsStateWithLifecycle(emptyList())
    Screen("Tournament History", nav) {
        Button(onClick = { nav.navigate("new-tournament") }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(Crimson)) {
            Text("Create Tournament")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            items(items) { t ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(Card), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(t.title, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(t.status, color = Gold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { nav.navigate("tournament/${t.id}") }) { Text("Slots") }
                            Button(onClick = { nav.navigate("results/${t.id}") }) { Text("Results") }
                            Button(onClick = { nav.navigate("posters/${t.id}") }) { Text("Images") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewTournament(repo: ZfqRepository, nav: NavHostController) {
    var title by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Screen("Create Tournament", nav) {
        Field("Tournament name", title) { title = it }
        Text("48 player slots automatically banenge.", color = Soft)
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            scope.launch {
                val t = repo.createTournament(title, ScoreWeights())
                nav.navigate("tournament/${t.id}") { popUpTo("new-tournament") { inclusive = true } }
            }
        }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(Crimson)) { Text("Create 48 slots") }
    }
}

@Composable
fun TournamentScreen(repo: ZfqRepository, id: String, nav: NavHostController) {
    val slots by repo.slots(id).collectAsStateWithLifecycle(emptyList())
    val players by repo.players().collectAsStateWithLifecycle(emptyList())
    var selected by remember { mutableStateOf<Slot?>(null) }
    var contribution by remember { mutableStateOf("0") }
    var reason by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Screen("48 Slots", nav) {
        Text("Filled: ${slots.count { it.playerId != null }} / 48", color = Gold)
        if (selected != null) {
            Text("Slot ${selected?.slotNumber} ke liye player choose karein", color = Color.White)
            Field("Contribution Rs", contribution) { contribution = it }
            Field("Replacement reason, optional", reason) { reason = it }
            LazyColumn(Modifier.height(220.dp)) {
                items(players) { p ->
                    Text(p.displayName + " • " + p.uid, color = Color.White, modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp)
                        .clickable {
                            scope.launch {
                                val amount = contribution.toDoubleOrNull() ?: 0.0
                                repo.assignSlot(selected!!, p, amount, reason.ifBlank { null })
                                message = "${p.displayName} slot ${selected?.slotNumber} mein save ho gaya."
                                selected = null
                            }
                        })
                }
            }
        }
        LazyColumn {
            items(slots) { slot ->
                val name = players.firstOrNull { it.id == slot.playerId }?.displayName ?: "Khali slot"
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { selected = slot }, colors = CardDefaults.cardColors(Card)) {
                    Text("Slot ${slot.slotNumber}: $name  •  Rs ${slot.contribution}", color = Color.White, modifier = Modifier.padding(10.dp))
                }
            }
        }
        if (message.isNotBlank()) Text(message, color = Gold)
        Button(onClick = { nav.navigate("results/$id") }, Modifier.fillMaxWidth()) { Text("Match results") }
    }
}

@Composable
fun ResultsScreen(repo: ZfqRepository, id: String, nav: NavHostController) {
    val slots by repo.slots(id).collectAsStateWithLifecycle(emptyList())
    val players by repo.players().collectAsStateWithLifecycle(emptyList())
    val results by repo.results(id).collectAsStateWithLifecycle(emptyList())
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Screen("Match Results", nav) {
        val done = results.count { it.reviewed }
        Text("Completed $done / ${slots.count { it.playerId != null }}", color = Gold)
        LazyColumn {
            items(slots.filter { it.playerId != null }) { slot ->
                val player = players.firstOrNull { it.id == slot.playerId } ?: return@items
                ResultRow(player, results.firstOrNull { it.playerId == player.id }) { k, d, s ->
                    scope.launch { repo.saveResult(id, player.id, k, d, s); message = "${player.displayName} save ho gaya." }
                }
            }
        }
        Button(onClick = {
            scope.launch {
                val tournament = repo.tournament(id)
                message = if (tournament == null) "Tournament nahi mila."
                else repo.finalizeTournament(tournament).fold(
                    onSuccess = { "Tournament finalize ho gaya. Scoring formula save ho gayi." },
                    onFailure = { it.message ?: "Finalize nahi hua." }
                )
            }
        }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(Crimson)) { Text("Finalize tournament") }
        Button(onClick = { nav.navigate("posters/$id") }, Modifier.fillMaxWidth()) { Text("Open posters") }
        if (message.isNotBlank()) Text(message, color = Soft)
    }
}

@Composable
fun ResultRow(player: Player, existing: com.zulfiqaresports.data.MatchResult?, onSave: (Int, Int, Int) -> Unit) {
    var kills by remember(player.id) { mutableStateOf(existing?.kills?.toString() ?: "0") }
    var damage by remember(player.id) { mutableStateOf(existing?.damage?.toString() ?: "0") }
    var survival by remember(player.id) { mutableStateOf(existing?.survivalSeconds?.toString() ?: "0") }
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(Card)) {
        Column(Modifier.padding(8.dp)) {
            Text(player.displayName, color = Color.White, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutSmall("Kills", kills) { kills = it }
                OutSmall("Damage", damage) { damage = it }
                OutSmall("Survival sec", survival) { survival = it }
            }
            Button(onClick = { onSave(kills.toIntOrNull() ?: 0, damage.toIntOrNull() ?: 0, survival.toIntOrNull() ?: 0) }) { Text("Save") }
        }
    }
}

@Composable
fun androidx.compose.foundation.layout.RowScope.OutSmall(label: String, value: String, onChange: (String) -> Unit) {
    androidx.compose.material3.OutlinedTextField(value, onChange, Modifier.weight(1f), label = { Text(label) })
}

@Composable
fun LeaderboardScreen(repo: ZfqRepository, nav: NavHostController) {
    var rows by remember { mutableStateOf<List<LifetimeRow>>(emptyList()) }
    LaunchedEffect(Unit) { rows = repo.lifetime() }
    Screen("Global Leaderboard", nav) {
        LazyColumn {
            items(rows) { row ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(Card)) {
                    Column(Modifier.padding(10.dp)) {
                        Text(row.player.displayName, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Kills ${row.kills}  Damage ${row.damage}  Matches ${row.tournaments}", color = Gold)
                    }
                }
            }
        }
    }
}

@Composable
fun AccountingScreen(repo: ZfqRepository, nav: NavHostController) {
    val prizes by repo.prizes().collectAsStateWithLifecycle(emptyList())
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var tid by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Screen("Accounting", nav) {
        Text("Contributions aur prizes alag record hote hain. Entry money automatically prize nahi banti.", color = Soft)
        Field("Tournament ID", tid) { tid = it }
        Field("Prize title", title) { title = it }
        Field("Amount", amount) { amount = it }
        Button(onClick = { scope.launch { repo.addPrize(tid, title, amount.toDoubleOrNull() ?: 0.0, "Independent prize") } }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(Crimson)) {
            Text("Record independent prize")
        }
        LazyColumn {
            items(prizes) { p -> Text("${p.title}: Rs ${p.amount} (${p.status})", color = Color.White, modifier = Modifier.padding(6.dp)) }
        }
    }
}

@Composable
fun PosterScreen(repo: ZfqRepository, id: String, nav: NavHostController) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("Poster real tournament data se banega.") }
    val scope = rememberCoroutineScope()
    Screen("Result Image Studio", nav) {
        Button(onClick = {
            scope.launch {
                val tournament = repo.tournament(id) ?: run { message = "Tournament nahi mila."; return@launch }
                val results = repo.resultsList(id)
                val players = repo.findPlayer("")
                val winner = results.minByOrNull { it.rank.takeIf { r -> r > 0 } ?: Int.MAX_VALUE }
                val player = players.firstOrNull { it.id == winner?.playerId }
                if (winner == null || player == null) {
                    message = "Pehle results enter aur finalize karein."
                } else {
                    val bmp = PosterMaker.winner(tournament, player, winner)
                    FolderStore(context).savePoster(bmp, "winner-${tournament.id}")
                    message = "Winner poster save ho gaya."
                }
            }
        }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(Crimson)) { Text("Generate winner poster") }
        Button(onClick = {
            scope.launch {
                val rows = repo.lifetime()
                if (rows.isEmpty()) { message = "Abhi koi finalized result nahi."; return@launch }
                val bmp = PosterMaker.playerCard(rows.first().player, rows.first())
                val uri = FolderStore(context).savePoster(bmp, "player-card")
                context.startActivity(Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                })
                message = "Player card ready."
            }
        }, Modifier.fillMaxWidth()) { Text("Share sample player card") }
        Text(message, color = Gold, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun LogsScreen(repo: ZfqRepository, nav: NavHostController) {
    val logs by repo.logs().collectAsStateWithLifecycle(emptyList())
    Screen("Activity Logs", nav) {
        LazyColumn {
            items(logs) { log ->
                Text("${log.eventType} • ${log.recordId}", color = Color.White, modifier = Modifier.padding(6.dp))
            }
        }
    }
}

@Composable
fun BackupScreen(repo: ZfqRepository, nav: NavHostController, pickFolder: () -> Unit) {
    var message by remember { mutableStateOf("Uninstall ke baad folder khud select karna hoga. Android guarantee nahi karta ke private app data bache.") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Screen("Backup & Restore", nav) {
        Button(onClick = pickFolder, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(Crimson)) { Text("Select .zfq_database folder") }
        Button(onClick = {
            scope.launch {
                val store = FolderStore(context)
                store.ensureLayout()
                message = store.backupDatabase(repo.allForExport())
            }
        }, Modifier.fillMaxWidth()) { Text("Backup now") }
        Text(message, color = Soft, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun FirebaseScreen(repo: ZfqRepository, nav: NavHostController) {
    var project by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val connector = remember { FirebaseConnector(context, repo) }
    LaunchedEffect(Unit) { message = connector.status() }
    Screen("Firebase Connection", nav) {
        Text("Firebase optional hai. App bina internet ke bhi chalti hai.", color = Soft)
        Field("Firebase Project ID", project) { project = it }
        Field("Admin email", email) { email = it }
        Button(onClick = { scope.launch { message = connector.connect(project, email) } }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(Crimson)) {
            Text("Connect Firebase")
        }
        Button(onClick = { scope.launch { message = connector.syncNow() } }, Modifier.fillMaxWidth()) { Text("Sync now") }
        Text(message, color = Gold, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun SettingsScreen(repo: ZfqRepository, nav: NavHostController, pickFolder: () -> Unit) {
    Screen("Settings", nav) {
        val items = listOf("Firebase Connection" to "firebase", "Backup & Restore" to "backup", "Activity Logs" to "logs")
        items.forEach { (label, route) ->
            Button(onClick = { nav.navigate(route) }, Modifier.fillMaxWidth().padding(bottom = 8.dp), colors = ButtonDefaults.buttonColors(Card)) {
                Text(label)
            }
        }
        Button(onClick = pickFolder, Modifier.fillMaxWidth()) { Text("Change database folder") }
        Text("ZULFIQAR E SPORTS 1.0.0\nLocal first. Firebase sync optional.", color = Soft, modifier = Modifier.padding(top = 12.dp))
    }
}
