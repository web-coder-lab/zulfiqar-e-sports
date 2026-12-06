package com.zulfiqaresports

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.zulfiqaresports.data.DashboardStats
import com.zulfiqaresports.data.DuplicateUid
import com.zulfiqaresports.data.MatchResult
import com.zulfiqaresports.data.Player
import com.zulfiqaresports.data.Slot
import com.zulfiqaresports.data.Tournament
import com.zulfiqaresports.data.ZfqRepository
import com.zulfiqaresports.domain.ScoreWeights
import com.zulfiqaresports.poster.PosterMaker
import com.zulfiqaresports.storage.FolderStore
import com.zulfiqaresports.sync.FirebaseConnector
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            FolderStore(this).saveTreeUri(uri)
            FolderStore(this).ensureLayout()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as ZulfiqarApp
        setContent {
            MaterialTheme(colorScheme = ZfqColors) {
                AppRoot(app.repository) { folderPicker.launch(null) }
            }
        }
    }
}

@Composable
fun AppRoot(repo: ZfqRepository, pickFolder: () -> Unit) {
    val nav = rememberNavController()
    Scaffold(containerColor = Black) {
        NavHost(nav, "home", Modifier.padding(it)) {
            composable("home") { HomeScreen(repo, nav) }
            composable("players") { PlayersScreen(repo, nav) }
            composable("player/{id}") { entry -> PlayerProfile(repo, entry.arguments?.getString("id").orEmpty(), nav) }
            composable("new-player") { NewPlayerScreen(repo, nav, null) }
            composable("tournaments") { TournamentList(repo, nav) }
            composable("new-tournament") { NewTournament(repo, nav) }
            composable("tournament/{id}") { entry -> TournamentScreen(repo, entry.arguments?.getString("id").orEmpty(), nav) }
            composable("results/{id}") { entry -> ResultsScreen(repo, entry.arguments?.getString("id").orEmpty(), nav) }
            composable("leaderboard") { LeaderboardScreen(repo, nav) }
            composable("accounting") { AccountingScreen(repo, nav) }
            composable("posters/{id}") { entry -> PosterScreen(repo, entry.arguments?.getString("id").orEmpty(), nav) }
            composable("logs") { LogsScreen(repo, nav) }
            composable("backup") { BackupScreen(repo, nav, pickFolder) }
            composable("firebase") { FirebaseScreen(repo, nav) }
            composable("settings") { SettingsScreen(repo, nav, pickFolder) }
        }
    }
}

@Composable
fun Screen(title: String, nav: NavHostController, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(Black).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = Gold, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (nav.previousBackStackEntry != null) TextButton(onClick = { nav.popBackStack() }) { Text("Back", color = Soft) }
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
fun HomeScreen(repo: ZfqRepository, nav: NavHostController) {
    var stats by remember { mutableStateOf(DashboardStats(0, 0, 0, 0, 0, 0)) }
    val pending by repo.pendingSync().collectAsStateWithLifecycle(0)
    LaunchedEffect(Unit) { stats = repo.dashboard() }
    Screen("ZULFIQAR E SPORTS", nav) {
        Text("Local database ready  •  Pending sync: $pending", color = Soft)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Players", stats.players.toString(), Modifier.weight(1f))
            Stat("Tournaments", stats.tournaments.toString(), Modifier.weight(1f))
            Stat("Matches", stats.completed.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Kills", stats.kills.toString(), Modifier.weight(1f))
            Stat("Damage", stats.damage.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        val actions = listOf(
            "Create Tournament" to "new-tournament",
            "Player Database" to "players",
            "Global Leaderboard" to "leaderboard",
            "Tournament History" to "tournaments",
            "Accounting" to "accounting",
            "Activity Logs" to "logs",
            "Backup & Restore" to "backup",
            "Firebase Connection" to "firebase",
            "Settings" to "settings"
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(actions) { (label, route) ->
                Button(
                    onClick = { nav.navigate(route) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (label.startsWith("Create")) Crimson else Card),
                    shape = RoundedCornerShape(14.dp)
                ) { Text(label, color = Color.White, fontSize = 16.sp) }
            }
        }
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(Card), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(value, color = Gold, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(label, color = Soft, fontSize = 12.sp)
        }
    }
}

@Composable
fun PlayersScreen(repo: ZfqRepository, nav: NavHostController) {
    val players by repo.players().collectAsStateWithLifecycle(emptyList())
    var query by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf<List<Player>>(emptyList()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(players, query) {
        shown = if (query.isBlank()) players else repo.findPlayer(query)
    }
    Screen("Player Database", nav) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Name, number ya UID") })
        Spacer(Modifier.height(8.dp))
        Button(onClick = { nav.navigate("new-player") }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(Crimson)) {
            Text("Naya player register karein")
        }
        LazyColumn(contentPadding = PaddingValues(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown) { p ->
                Card(Modifier.fillMaxWidth().clickable { nav.navigate("player/${p.id}") }, colors = CardDefaults.cardColors(Card)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(p.displayName, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("${p.originalName}  •  UID ${p.uid}", color = Soft)
                    }
                }
            }
        }
    }
}

@Composable
fun NewPlayerScreen(repo: ZfqRepository, nav: NavHostController, preset: Player?) {
    var phone by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var display by remember { mutableStateOf("") }
    var uid by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Screen("Register Player", nav) {
        Field("Mobile number", phone) { phone = it }
        Field("Player name", name) { name = it }
        Field("Stylish display name", display) { display = it }
        Field("Free Fire UID", uid) { uid = it }
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            scope.launch {
                repo.registerPlayer(name, display, phone, uid).fold(
                    onSuccess = { nav.popBackStack() },
                    onFailure = { err ->
                        message = if (err is DuplicateUid) "Ye UID pehle se registered hai. Player ka purana record kholna chahenge?" else err.message ?: "Save nahi hua."
                        if (err is DuplicateUid) nav.navigate("player/${err.existing.id}")
                    }
                )
            }
        }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(Crimson)) { Text("Save player") }
        if (message.isNotBlank()) Text(message, color = Gold, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun Field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth().padding(bottom = 8.dp), label = { Text(label) })
}

@Composable
fun PlayerProfile(repo: ZfqRepository, id: String, nav: NavHostController) {
    var player by remember { mutableStateOf<Player?>(null) }
    var kills by remember { mutableStateOf(0) }
    var damage by remember { mutableStateOf(0) }
    var matches by remember { mutableStateOf(0) }
    LaunchedEffect(id) {
        player = repo.player(id)
        val results = repo.playerResults(id)
        kills = results.sumOf { it.kills }
        damage = results.sumOf { it.damage }
        matches = results.size
    }
    Screen("Player Profile", nav) {
        val p = player
        if (p == null) Text("Player nahi mila.", color = Soft)
        else {
            Text(p.displayName, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Original: ${p.originalName}", color = Soft)
            Text("UID: ${p.uid}", color = Gold)
            Text("Phone: ${p.phone}", color = Soft)
            Text("Tournaments: $matches   Kills: $kills   Damage: $damage", color = Color.White, modifier = Modifier.padding(top = 8.dp))
        }
    }
}
