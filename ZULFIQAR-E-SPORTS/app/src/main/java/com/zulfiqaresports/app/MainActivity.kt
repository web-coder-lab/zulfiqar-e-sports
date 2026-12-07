package com.zulfiqaresports.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider
import com.zulfiqaresports.app.results.export.ResultExportService
import com.zulfiqaresports.app.results.model.ResultPlayer
import com.zulfiqaresports.app.results.model.ResultReport
import com.zulfiqaresports.app.results.ui.ResultsScreen as ExportResultsScreen
import com.zulfiqaresports.app.security.access.AdminPermission
import com.zulfiqaresports.app.security.access.AdminRole
import com.zulfiqaresports.app.security.access.RolePermissions
import com.zulfiqaresports.app.security.api.AdminAccount
import com.zulfiqaresports.app.security.api.AdminSession
import com.zulfiqaresports.app.security.audit.AuditActorStore
import com.zulfiqaresports.app.security.backup.BackupScreen
import com.zulfiqaresports.app.security.backup.DecodedBackup
import com.zulfiqaresports.app.security.backup.RestoreConfirmScreen
import com.zulfiqaresports.app.security.ui.AdminAccessScreen
import com.zulfiqaresports.app.security.ui.AdminAccountsScreen
import com.zulfiqaresports.app.security.ui.AdminAuditScreen
import com.zulfiqaresports.app.security.ui.AdminLoginScreen
import com.zulfiqaresports.app.security.ui.AdminBootstrapScreen
import com.zulfiqaresports.app.security.ui.AdminToolsScreen
import com.zulfiqaresports.app.sync.model.ProviderStatus
import com.zulfiqaresports.app.sync.conflicts.ConflictReviewItem
import com.zulfiqaresports.app.sync.conflicts.SyncConflictReviewScreen
import com.zulfiqaresports.app.sync.ui.DatabaseConnectionsScreen
import com.zulfiqaresports.app.sync.worker.SyncRuntime
import com.zulfiqaresports.app.sync.worker.SyncWorkScheduler
import com.zulfiqaresports.app.ui.players.PlayerRegistryViewModel
import com.zulfiqaresports.app.ui.records.RecordWorkflowViewModel
import com.zulfiqaresports.app.ui.screens.HomeScreen
import com.zulfiqaresports.app.ui.screens.MatchStatisticsScreen
import com.zulfiqaresports.app.ui.screens.NewRecordScreen
import com.zulfiqaresports.app.ui.screens.PlayersScreen
import com.zulfiqaresports.app.ui.screens.RecordEditorScreen
import com.zulfiqaresports.app.ui.screens.RecordReviewScreen
import com.zulfiqaresports.app.ui.screens.RecordsScreen
import com.zulfiqaresports.app.ui.screens.ResultsScreen
import com.zulfiqaresports.app.ui.screens.RecordRankingScreen
import com.zulfiqaresports.app.ui.screens.ScoringRulesScreen
import com.zulfiqaresports.app.ui.screens.ServerSettingsScreen
import com.zulfiqaresports.app.ui.screens.SettingsScreen
import com.zulfiqaresports.app.ui.theme.ZulfiqarTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Destination {
    HOME, RECORDS, PLAYERS, RESULTS, SETTINGS, SCORING_RULES, RECORD_RANKING,
    NEW_RECORD, RECORD_EDITOR, RECORD_REVIEW, MATCH_STATS, FINAL_REPORT,
    SERVER_SETTINGS, DATABASE_CONNECTIONS, ADMIN_LOGIN, ADMIN_BOOTSTRAP, ADMIN_TOOLS,
    ADMIN_ACCOUNTS, ADMIN_AUDIT, ADMIN_ACCESS, BACKUP, RESTORE_CONFIRM, SYNC_CONFLICTS
}

class MainActivity : ComponentActivity() {
    private val playerRegistryViewModel: PlayerRegistryViewModel by lazy {
        ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(application))
            .get(PlayerRegistryViewModel::class.java)
    }
    private val recordWorkflowViewModel: RecordWorkflowViewModel by lazy {
        ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(application))
            .get(RecordWorkflowViewModel::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 9, 12)
        window.navigationBarColor = android.graphics.Color.rgb(8, 9, 12)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContent { ZulfiqarTheme { ZulfiqarApp(playerRegistryViewModel, recordWorkflowViewModel) } }
    }
}

@Composable
private fun ZulfiqarApp(
    playerRegistryViewModel: PlayerRegistryViewModel,
    recordWorkflowViewModel: RecordWorkflowViewModel
) {
    var destinationName by rememberSaveable { mutableStateOf(Destination.HOME.name) }
    val destination = Destination.valueOf(destinationName)
    val navigate: (Destination) -> Unit = { destinationName = it.name }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingExportReport by remember { mutableStateOf<ResultReport?>(null) }
    var pendingBackupPassphrase by remember { mutableStateOf<CharArray?>(null) }
    var inspectedBackup by remember { mutableStateOf<DecodedBackup?>(null) }
    var serverUrl by remember { mutableStateOf(AppRuntime.serverUrl(context)) }
    var serverUrlError by remember { mutableStateOf<String?>(null) }
    var adminSession by remember { mutableStateOf<AdminSession?>(null) }
    var adminLoginError by remember { mutableStateOf<String?>(null) }
    var adminLoginBusy by remember { mutableStateOf(false) }
    var adminBootstrapBusy by remember { mutableStateOf(false) }
    var adminBootstrapError by remember { mutableStateOf<String?>(null) }
    var providerStatuses by remember { mutableStateOf<List<ProviderStatus>>(emptyList()) }
    var adminAccounts by remember { mutableStateOf<List<AdminAccount>>(emptyList()) }
    var auditEvents by remember { mutableStateOf(emptyList<com.zulfiqaresports.app.security.api.AuditEvent>()) }
    var localAuditEvents by remember { mutableStateOf(emptyList<com.zulfiqaresports.app.security.audit.AdminAuditLogEntity>()) }
    var securityError by remember { mutableStateOf<String?>(null) }
    var backupBusy by remember { mutableStateOf(false) }
    var conflictItems by remember { mutableStateOf<List<ConflictReviewItem>>(emptyList()) }
    var conflictBusyChangeId by remember { mutableStateOf<String?>(null) }
    var conflictError by remember { mutableStateOf<String?>(null) }

    val pngDocumentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val report = pendingExportReport
        if (uri != null && report != null) scope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { ResultExportService.exportPng(context, uri, report) } }
            result.onSuccess {
                val actor = AuditActorStore.current(context)
                AppRuntime.auditLogger(context).log(actor.actorId, actor.role, "results.png_exported", "record", report.recordId, mapOf("recordId" to report.recordId))
            }
            Toast.makeText(context, result.fold({ "PNG result successfully save ho gaya." }, { "PNG export fail: ${it.message}" }), Toast.LENGTH_LONG).show()
            pendingExportReport = null
        } else pendingExportReport = null
    }
    val pdfDocumentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val report = pendingExportReport
        if (uri != null && report != null) scope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { ResultExportService.exportPdf(context, uri, report) } }
            result.onSuccess {
                val actor = AuditActorStore.current(context)
                AppRuntime.auditLogger(context).log(actor.actorId, actor.role, "results.pdf_exported", "record", report.recordId, mapOf("recordId" to report.recordId))
            }
            Toast.makeText(context, result.fold({ "PDF result successfully save ho gaya." }, { "PDF export fail: ${it.message}" }), Toast.LENGTH_LONG).show()
            pendingExportReport = null
        } else pendingExportReport = null
    }
    val backupCreateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val passphrase = pendingBackupPassphrase
        pendingBackupPassphrase = null
        if (uri != null && passphrase != null) scope.launch {
            backupBusy = true
            val result = runCatching { AppRuntime.backupRepository(context).writeBackup(uri, passphrase) }
            result.onSuccess { backup ->
                val actor = AuditActorStore.current(context)
                AppRuntime.auditLogger(context).log(actor.actorId, actor.role, "backup.created", "backup", null, mapOf("fileCount" to backup.fileCount.toString(), "schemaVersion" to backup.schemaVersion.toString()))
            }
            Toast.makeText(context, result.fold({ "Encrypted backup save ho gaya · ${it.fileCount} files" }, { "Backup fail: ${it.message}" }), Toast.LENGTH_LONG).show()
            backupBusy = false
        } else passphrase?.fill('\u0000')
    }
    val backupOpenLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val passphrase = pendingBackupPassphrase
        pendingBackupPassphrase = null
        if (uri != null && passphrase != null) scope.launch {
            backupBusy = true
            val result = runCatching { AppRuntime.backupRepository(context).inspectBackup(uri, passphrase) }
            result.onSuccess { inspectedBackup = it; navigate(Destination.RESTORE_CONFIRM) }
            result.onFailure { Toast.makeText(context, "Backup check failed: ${it.message}", Toast.LENGTH_LONG).show() }
            backupBusy = false
        } else passphrase?.fill('\u0000')
    }

    LaunchedEffect(serverUrl) {
        adminSession = null
        if (serverUrl.isNotBlank()) {
            val session = withContext(Dispatchers.IO) {
                runCatching { AppRuntime.securityApi(context).currentAdmin() }.getOrNull()
            }
            adminSession = session
            if (session != null) {
                AuditActorStore.save(context, session)
                AppRuntime.configureSync(context, serverUrl)
            } else {
                AuditActorStore.clear(context)
            }
        }
    }

    LaunchedEffect(destination, adminSession) {
        val session = adminSession
        if (session != null) {
            when (destination) {
                Destination.DATABASE_CONNECTIONS -> runCatching {
                    providerStatuses = AppRuntime.syncApi(context).providerStatuses()
                }.onFailure { securityError = it.message }
                Destination.ADMIN_ACCOUNTS -> runCatching {
                    adminAccounts = AppRuntime.securityApi(context).listAdmins()
                }.onFailure { securityError = it.message }
                Destination.ADMIN_AUDIT -> runCatching {
                    auditEvents = AppRuntime.securityApi(context).auditEvents()
                    localAuditEvents = com.zulfiqaresports.app.data.local.ZulfiqarDatabase
                        .getInstance(context).adminAuditLogDao().readSince(0L, 500)
                }.onFailure { securityError = it.message }
                Destination.SYNC_CONFLICTS -> {
                    if (session.role == AdminRole.OWNER || session.role == AdminRole.ADMINISTRATOR) {
                        runCatching { conflictItems = AppRuntime.conflictManager(context).loadConflicts(); conflictError = null }
                            .onFailure { conflictError = it.message ?: "Conflict list load nahi hui." }
                    } else {
                        conflictItems = emptyList()
                        conflictError = "Current admin role cannot resolve sync conflicts."
                    }
                }
                else -> Unit
            }
        }
    }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    when (destination) {
        Destination.HOME -> HomeScreen(
            recordViewModel = recordWorkflowViewModel,
            playerViewModel = playerRegistryViewModel,
            onNewRecord = { navigate(Destination.NEW_RECORD) },
            onOpenSettings = { navigate(Destination.SETTINGS) },
            onOpenRecords = { navigate(Destination.RECORDS) },
            onOpenRecord = { recordId -> recordWorkflowViewModel.openRecord(recordId); navigate(Destination.RECORD_EDITOR) },
            onOpenPlayers = { navigate(Destination.PLAYERS) },
            selectedTabName = "HOME",
            onTabSelected = { name -> navigate(Destination.valueOf(name)) }
        )
        Destination.NEW_RECORD -> NewRecordScreen(
            viewModel = recordWorkflowViewModel,
            onBack = { navigate(Destination.HOME) },
            onOpenSettings = { navigate(Destination.SETTINGS) },
            onRecordCreated = { recordId -> recordWorkflowViewModel.openRecord(recordId); navigate(Destination.RECORD_EDITOR) }
        )
        Destination.RECORD_EDITOR -> RecordEditorScreen(
            viewModel = recordWorkflowViewModel,
            onBack = { navigate(Destination.RECORDS) },
            onReview = { navigate(Destination.RECORD_REVIEW) },
            onOpenSettings = { navigate(Destination.SETTINGS) }
        )
        Destination.RECORD_REVIEW -> RecordReviewScreen(
            viewModel = recordWorkflowViewModel,
            onBack = { navigate(Destination.RECORD_EDITOR) },
            onOpenSettings = { navigate(Destination.SETTINGS) },
            onOpenStatistics = { navigate(Destination.MATCH_STATS) }
        )
        Destination.MATCH_STATS -> MatchStatisticsScreen(
            viewModel = recordWorkflowViewModel,
            onBack = { navigate(Destination.RECORD_REVIEW) },
            onOpenSettings = { navigate(Destination.SETTINGS) }
        )
        Destination.RECORDS -> RecordsScreen(
            viewModel = recordWorkflowViewModel,
            onOpenRecord = { recordId -> recordWorkflowViewModel.openRecord(recordId); navigate(Destination.RECORD_EDITOR) },
            onOpenSettings = { navigate(Destination.SETTINGS) },
            selectedTab = "RECORDS",
            onTabSelected = { name -> navigate(Destination.valueOf(name)) }
        )
        Destination.PLAYERS -> PlayersScreen(
            viewModel = playerRegistryViewModel,
            onOpenSettings = { navigate(Destination.SETTINGS) },
            selectedTab = "PLAYERS",
            onTabSelected = { name -> navigate(Destination.valueOf(name)) }
        )
        Destination.RESULTS -> ResultsScreen(
            viewModel = recordWorkflowViewModel,
            onOpenRanking = { recordId -> recordWorkflowViewModel.openRecord(recordId); navigate(Destination.RECORD_RANKING) },
            onOpenSettings = { navigate(Destination.SETTINGS) },
            selectedTab = "RESULTS",
            onTabSelected = { name -> navigate(Destination.valueOf(name)) }
        )
        Destination.RECORD_RANKING -> RecordRankingScreen(
            viewModel = recordWorkflowViewModel,
            onBack = { navigate(Destination.RESULTS) },
            onOpenSettings = { navigate(Destination.SETTINGS) },
            onOpenFinalReport = { navigate(Destination.FINAL_REPORT) }
        )
        Destination.FINAL_REPORT -> {
            val ranking by recordWorkflowViewModel.activeRanking.collectAsState()
            val report = remember(ranking) {
                ranking?.takeIf { it.isFinal }?.let { value -> ResultReport(
                    recordId = value.record.displayId,
                    recordName = value.record.recordName,
                    generatedAtEpochMillis = System.currentTimeMillis(),
                    scoringRuleLabel = "Kills ${value.record.killsWeight}% · Damage ${value.record.damageWeight}% · Survival ${value.record.survivalWeight}%",
                    players = value.players.map { player -> ResultPlayer(
                        playerId = player.playerId, displayName = player.playerName, uid = player.uid,
                        kills = player.kills, damage = player.damage, survivalSeconds = player.survivalSeconds,
                        booyah = player.booyah == true, score = player.totalScore
                    ) }
                ) }
            }
            if (report == null) {
                Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Final report abhi available nahi. Pehle 48 players ki tamam required statistics complete karein.")
                    Button(onClick = { navigate(Destination.RECORD_RANKING) }) { Text("BACK TO RANKING") }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Button(onClick = { navigate(Destination.RECORD_RANKING) }) { Text("BACK") }
                    }
                    ExportResultsScreen(
                        report = report,
                        onExportPng = { pendingExportReport = report; pngDocumentLauncher.launch(ResultExportService.suggestedPngName(report)) },
                        onExportPdf = { pendingExportReport = report; pdfDocumentLauncher.launch(ResultExportService.suggestedPdfName(report)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        Destination.SETTINGS -> SettingsScreen(
            onBack = { navigate(Destination.HOME) },
            onOpenScoringRules = { navigate(Destination.SCORING_RULES) },
            onOpenServerSettings = { navigate(Destination.SERVER_SETTINGS) },
            onOpenDatabaseConnections = { navigate(Destination.DATABASE_CONNECTIONS) },
            onOpenAdminSecurity = { if (adminSession == null) navigate(Destination.ADMIN_LOGIN) else navigate(Destination.ADMIN_TOOLS) },
            onOpenBackup = { navigate(Destination.BACKUP) }
        )
        Destination.SCORING_RULES -> ScoringRulesScreen(viewModel = recordWorkflowViewModel, onBack = { navigate(Destination.SETTINGS) })
        Destination.SERVER_SETTINGS -> ServerSettingsScreen(
            currentUrl = serverUrl,
            errorMessage = serverUrlError,
            onBack = { navigate(Destination.SETTINGS) },
            onSave = { raw ->
                runCatching { AppRuntime.saveServerUrl(context, raw) }
                    .onSuccess { saved -> serverUrl = saved; serverUrlError = null; toast("HTTPS server URL save ho gaya. Ab admin login karein."); navigate(Destination.ADMIN_LOGIN) }
                    .onFailure { serverUrlError = it.message ?: "Server URL save nahi hua." }
            }
        )
        Destination.ADMIN_LOGIN -> {
            Column(Modifier.fillMaxSize()) {
                OutlinedButton(onClick = { navigate(Destination.SETTINGS) }, modifier = Modifier.padding(12.dp)) { Text("BACK") }
                AdminLoginScreen(
                    onOpenBootstrap = { adminBootstrapError = null; navigate(Destination.ADMIN_BOOTSTRAP) },
                    onLogin = { username, password ->
                        scope.launch {
                            adminLoginBusy = true
                            adminLoginError = null
                            val result = runCatching { AppRuntime.securityApi(context).login(username, password) }
                            result.onSuccess { session ->
                                adminSession = session
                                AuditActorStore.save(context, session)
                                AppRuntime.configureSync(context, serverUrl)
                                toast("Signed in as ${session.username}")
                                navigate(Destination.ADMIN_TOOLS)
                            }.onFailure { adminLoginError = it.message ?: "Login failed" }
                            adminLoginBusy = false
                        }
                    },
                    isLoading = adminLoginBusy,
                    errorMessage = adminLoginError,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Destination.ADMIN_BOOTSTRAP -> {
            Column(Modifier.fillMaxSize()) {
                OutlinedButton(onClick = { navigate(Destination.ADMIN_LOGIN) }, modifier = Modifier.padding(12.dp)) { Text("BACK") }
                AdminBootstrapScreen(
                    onBootstrap = { setupToken, username, password ->
                        scope.launch {
                            adminBootstrapBusy = true
                            adminBootstrapError = null
                            val result = runCatching {
                                AppRuntime.securityApi(context).bootstrapOwner(setupToken, username, password)
                            }
                            result.onSuccess {
                                toast("First owner create ho gaya. Ab admin login karein.")
                                navigate(Destination.ADMIN_LOGIN)
                            }.onFailure { adminBootstrapError = it.message ?: "Owner setup failed" }
                            adminBootstrapBusy = false
                        }
                    },
                    onBackToLogin = { navigate(Destination.ADMIN_LOGIN) },
                    isLoading = adminBootstrapBusy,
                    errorMessage = adminBootstrapError,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Destination.ADMIN_TOOLS -> {
            val session = adminSession
            if (session == null) {
                Column(Modifier.padding(20.dp)) {
                    Text("Admin session available nahi.")
                    Button(onClick = { navigate(Destination.ADMIN_LOGIN) }) { Text("SIGN IN") }
                }
            } else AdminToolsScreen(
                session = session,
                onAccounts = { navigate(Destination.ADMIN_ACCOUNTS) },
                onAudit = { navigate(Destination.ADMIN_AUDIT) },
                onAccess = { navigate(Destination.ADMIN_ACCESS) },
                onLogout = {
                    scope.launch {
                        runCatching { AppRuntime.securityApi(context).logout() }
                        adminSession = null
                        AuditActorStore.clear(context)
                        SyncRuntime.repository = null
                        SyncWorkScheduler.cancel(context)
                        navigate(Destination.ADMIN_LOGIN)
                    }
                }
            )
        }
        Destination.ADMIN_ACCOUNTS -> {
            val session = adminSession
            if (session == null) BackToLogin { navigate(Destination.ADMIN_LOGIN) }
            else Column(Modifier.fillMaxSize()) {
                OutlinedButton(onClick = { navigate(Destination.ADMIN_TOOLS) }, modifier = Modifier.padding(12.dp)) { Text("BACK") }
                securityError?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
                AdminAccountsScreen(
                    accounts = adminAccounts,
                    canManage = session.role == AdminRole.OWNER,
                    onCreate = { username, password, role -> scope.launch {
                        val r = runCatching { AppRuntime.securityApi(context).createAdmin(username, password, role) }
                        r.onSuccess { adminAccounts = AppRuntime.securityApi(context).listAdmins() }
                            .onFailure { toast("Create admin failed: ${it.message}") }
                    } },
                    onRoleChange = { id, role -> scope.launch {
                        runCatching { AppRuntime.securityApi(context).updateAdmin(id, role = role) }
                            .onSuccess { adminAccounts = AppRuntime.securityApi(context).listAdmins() }
                            .onFailure { toast("Role update failed: ${it.message}") }
                    } },
                    onActiveChange = { id, active -> scope.launch {
                        runCatching { AppRuntime.securityApi(context).updateAdmin(id, active = active) }
                            .onSuccess { adminAccounts = AppRuntime.securityApi(context).listAdmins() }
                            .onFailure { toast("Account update failed: ${it.message}") }
                    } },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Destination.ADMIN_AUDIT -> {
            val session = adminSession
            if (session == null) BackToLogin { navigate(Destination.ADMIN_LOGIN) }
            else Column(Modifier.fillMaxSize()) {
                OutlinedButton(onClick = { navigate(Destination.ADMIN_TOOLS) }, modifier = Modifier.padding(12.dp)) { Text("BACK") }
                securityError?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
                AdminAuditScreen(
                    events = auditEvents,
                    localEvents = localAuditEvents,
                    canView = RolePermissions.allows(session.role, AdminPermission.VIEW_AUDIT_LOGS),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Destination.ADMIN_ACCESS -> {
            val session = adminSession
            if (session == null) BackToLogin { navigate(Destination.ADMIN_LOGIN) }
            else Column(Modifier.fillMaxSize()) {
                OutlinedButton(onClick = { navigate(Destination.ADMIN_TOOLS) }, modifier = Modifier.padding(12.dp)) { Text("BACK") }
                AdminAccessScreen(session.username, session.role, Modifier.weight(1f))
            }
        }
        Destination.DATABASE_CONNECTIONS -> {
            val session = adminSession
            if (session == null) BackToLogin { navigate(Destination.ADMIN_LOGIN) }
            else Column(Modifier.fillMaxSize()) {
                OutlinedButton(onClick = { navigate(Destination.SETTINGS) }, modifier = Modifier.padding(12.dp)) { Text("BACK") }
                securityError?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
                DatabaseConnectionsScreen(
                    providers = providerStatuses,
                    onTest = { provider -> scope.launch {
                        runCatching { AppRuntime.syncApi(context).testProvider(provider) }
                            .onSuccess { toast("$provider connection test completed") }
                            .onFailure { toast("$provider test failed: ${it.message}") }
                        runCatching { providerStatuses = AppRuntime.syncApi(context).providerStatuses() }
                    } },
                    onEnable = { provider -> scope.launch {
                        if (!RolePermissions.allows(session.role, AdminPermission.MANAGE_DATABASE_CONNECTIONS)) {
                            toast("Current role cannot manage provider connections")
                        } else runCatching { AppRuntime.syncApi(context).setProviderEnabled(provider, true) }
                            .onSuccess { toast("$provider connected"); providerStatuses = AppRuntime.syncApi(context).providerStatuses() }
                            .onFailure { toast("Connect failed: ${it.message}") }
                    } },
                    onDisable = { provider -> scope.launch {
                        if (!RolePermissions.allows(session.role, AdminPermission.MANAGE_DATABASE_CONNECTIONS)) {
                            toast("Current role cannot manage provider connections")
                        } else runCatching { AppRuntime.syncApi(context).setProviderEnabled(provider, false) }
                            .onSuccess { toast("$provider disconnected"); providerStatuses = AppRuntime.syncApi(context).providerStatuses() }
                            .onFailure { toast("Disconnect failed: ${it.message}") }
                    } },
                    onSyncNow = { scope.launch {
                        val result = runCatching { SyncRuntime.repository?.syncNow() ?: error("Sync requires a signed-in admin and a saved server URL") }
                        result.onSuccess { toast("Sync complete · pushed ${it.pushed}, pulled ${it.pulled}, conflicts ${it.conflicts}") }
                            .onFailure { toast("Sync failed: ${it.message}") }
                        runCatching { providerStatuses = AppRuntime.syncApi(context).providerStatuses() }
                    } },
                    onRetryFailed = { scope.launch {
                        runCatching { AppRuntime.syncApi(context).retryPending() }
                            .onSuccess { toast("Provider retry requested"); providerStatuses = AppRuntime.syncApi(context).providerStatuses() }
                            .onFailure { toast("Retry failed: ${it.message}") }
                    } },
                    onOpenConflicts = { navigate(Destination.SYNC_CONFLICTS) },
                    canManageConnections = RolePermissions.allows(session.role, AdminPermission.MANAGE_DATABASE_CONNECTIONS),
                    canSync = session.role != AdminRole.READ_ONLY,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Destination.SYNC_CONFLICTS -> {
            val session = adminSession
            if (session == null) BackToLogin { navigate(Destination.ADMIN_LOGIN) }
            else if (session.role != AdminRole.OWNER && session.role != AdminRole.ADMINISTRATOR) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Current admin role cannot resolve conflicts.")
                    Button(onClick = { navigate(Destination.DATABASE_CONNECTIONS) }) { Text("BACK") }
                }
            } else Column(Modifier.fillMaxSize()) {
                OutlinedButton(onClick = { navigate(Destination.DATABASE_CONNECTIONS) }, modifier = Modifier.padding(12.dp)) { Text("BACK") }
                SyncConflictReviewScreen(
                    items = conflictItems,
                    busyChangeId = conflictBusyChangeId,
                    errorMessage = conflictError,
                    canResolve = true,
                    onRefresh = { scope.launch {
                        conflictError = null
                        runCatching { conflictItems = AppRuntime.conflictManager(context).loadConflicts() }
                            .onFailure { conflictError = it.message ?: "Conflicts refresh nahi hue." }
                    } },
                    onKeepLocal = { item -> scope.launch {
                        conflictBusyChangeId = item.localChange.changeId
                        val actor = AuditActorStore.current(context)
                        runCatching { AppRuntime.conflictManager(context).keepLocal(item, actor) }
                            .onSuccess { toast("Local value rebased on server version and queued for sync.") }
                            .onFailure { conflictError = it.message ?: "Local conflict resolve nahi hua." }
                        runCatching { conflictItems = AppRuntime.conflictManager(context).loadConflicts() }
                        conflictBusyChangeId = null
                    } },
                    onUseServer = { item -> scope.launch {
                        conflictBusyChangeId = item.localChange.changeId
                        val actor = AuditActorStore.current(context)
                        runCatching { AppRuntime.conflictManager(context).useServer(item, actor) }
                            .onSuccess { toast("Server value applied to this device.") }
                            .onFailure { conflictError = it.message ?: "Server conflict resolve nahi hua." }
                        runCatching { conflictItems = AppRuntime.conflictManager(context).loadConflicts() }
                        conflictBusyChangeId = null
                    } },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Destination.BACKUP -> {
            val role = adminSession?.role
            val canCreate = role?.let { RolePermissions.allows(it, AdminPermission.CREATE_BACKUP) } == true
            val canRestore = role?.let { RolePermissions.allows(it, AdminPermission.RESTORE_BACKUP) } == true
            Column(Modifier.fillMaxSize()) {
                OutlinedButton(onClick = { navigate(Destination.SETTINGS) }, modifier = Modifier.padding(12.dp)) { Text("BACK") }
                BackupScreen(
                    canCreateBackup = canCreate && !backupBusy,
                    canRestoreBackup = canRestore && !backupBusy,
                    onCreateBackup = { passphrase ->
                        pendingBackupPassphrase = passphrase
                        backupCreateLauncher.launch("ZULFIQAR-E-SPORTS-BACKUP.zfqbackup")
                    },
                    onRestoreBackup = { passphrase ->
                        pendingBackupPassphrase = passphrase
                        backupOpenLauncher.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Destination.RESTORE_CONFIRM -> {
            val backup = inspectedBackup
            if (backup == null) BackToLogin { navigate(Destination.BACKUP) }
            else RestoreConfirmScreen(
                backup = backup,
                isApplying = backupBusy,
                onCancel = { inspectedBackup = null; navigate(Destination.BACKUP) },
                onConfirm = { scope.launch {
                    backupBusy = true
                    val result = runCatching { AppRuntime.backupRepository(context).applyRestore(backup, confirmed = true) }
                    result.onSuccess {
                        val actor = AuditActorStore.current(context)
                        AppRuntime.auditLogger(context).log(actor.actorId, actor.role, "backup.restored", "backup", null, mapOf("reasonCode" to "confirmed_restore"))
                        inspectedBackup = null
                        toast("Restore complete. Local database was replaced transactionally.")
                        navigate(Destination.HOME)
                    }.onFailure { toast("Restore failed: ${it.message}") }
                    backupBusy = false
                } }
            )
        }
    }
}

@Composable
private fun BackToLogin(onBack: () -> Unit) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(Modifier.padding(top = 4.dp))
        Text("Admin session required.")
        Button(onClick = onBack) { Text("SIGN IN") }
    }
}
