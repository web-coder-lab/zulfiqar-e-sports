package com.zulfiqaresports.app.ui.records

import android.app.Application
import android.database.sqlite.SQLiteConstraintException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zulfiqaresports.app.data.RecordRepository
import com.zulfiqaresports.app.data.local.PlayerEntity
import com.zulfiqaresports.app.data.local.RecordEntity
import com.zulfiqaresports.app.data.local.RecordListRow
import com.zulfiqaresports.app.data.local.RecordSlotRow
import com.zulfiqaresports.app.data.local.LifetimePlayerStatsRow
import com.zulfiqaresports.app.data.local.ScoringSettingsEntity
import com.zulfiqaresports.app.data.local.ZulfiqarDatabase
import com.zulfiqaresports.app.AppRuntime
import com.zulfiqaresports.app.security.audit.AuditActorStore
import com.zulfiqaresports.app.sync.data.RoomChangeJournal
import com.zulfiqaresports.app.sync.runtime.DeviceIdentity
import com.zulfiqaresports.app.domain.RecordRanking
import com.zulfiqaresports.app.domain.ScoreCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RecordWorkflowViewModel(application: Application) : AndroidViewModel(application) {
    private val database = ZulfiqarDatabase.getInstance(application)
    private val repository = RecordRepository(
        database, database.recordDao(), database.playerDao(), database.scoringSettingsDao(),
        RoomChangeJournal(database, DeviceIdentity.get(application)),
        AppRuntime.auditLogger(application),
        { AuditActorStore.current(application) }
    )

    private val _activeRecordId = MutableStateFlow<String?>(null)
    private val _playerSearchQuery = MutableStateFlow("")
    private val _message = MutableStateFlow<String?>(null)
    private val _isCreatingRecord = MutableStateFlow(false)
    private val statsWriteMutex = Mutex()

    val message: StateFlow<String?> = _message.asStateFlow()
    val isCreatingRecord: StateFlow<Boolean> = _isCreatingRecord.asStateFlow()
    val playerSearchQuery: StateFlow<String> = _playerSearchQuery.asStateFlow()

    val scoringSettings: StateFlow<ScoringSettingsEntity?> = repository.observeScoringSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lifetimeLeaderboard: StateFlow<List<LifetimePlayerStatsRow>> = repository.observeLifetimeLeaderboard()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val records: StateFlow<List<RecordListRow>> = repository.observeRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeRecord: StateFlow<RecordEntity?> = _activeRecordId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeRecord(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val slots: StateFlow<List<RecordSlotRow>> = _activeRecordId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeSlots(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeRanking: StateFlow<RecordRanking?> = combine(activeRecord, slots) { record, currentSlots ->
        record?.let { ScoreCalculator.calculate(it, currentSlots) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch { repository.ensureScoringSettings() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val availablePlayers: StateFlow<List<PlayerEntity>> = combine(
        _activeRecordId,
        _playerSearchQuery
    ) { recordId, query -> recordId to query }
        .flatMapLatest { (recordId, query) ->
            if (recordId == null) flowOf(emptyList())
            else repository.searchAvailablePlayers(recordId, query)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun openRecord(recordId: String) {
        _activeRecordId.value = recordId
        _playerSearchQuery.value = ""
    }

    fun clearMessage() {
        _message.value = null
    }

    fun updatePlayerSearch(value: String) {
        _playerSearchQuery.value = value.take(80)
    }

    fun saveDefaultScoringWeights(kills: Int, damage: Int, survival: Int) {
        viewModelScope.launch {
            try {
                repository.saveDefaultScoringWeights(kills, damage, survival)
                _message.value = "Default scoring weights save ho gaye. Yeh naye records par apply honge; purane records apne saved rules rakhenge."
            } catch (error: Exception) {
                _message.value = error.message ?: "Scoring weights save nahi ho sake."
            }
        }
    }

    fun createRecord(rawName: String, onCreated: (String) -> Unit) {
        if (_isCreatingRecord.value) return
        viewModelScope.launch {
            _isCreatingRecord.value = true
            try {
                val record = repository.createRecord(rawName)
                _activeRecordId.value = record.id
                _message.value = "Record save ho gaya. Ab 48 player slots fill karein."
                onCreated(record.id)
            } catch (error: IllegalArgumentException) {
                _message.value = error.message ?: "Record name check karein."
            } catch (_: Exception) {
                _message.value = "Record save nahi ho saka. Dobara try karein."
            } finally {
                _isCreatingRecord.value = false
            }
        }
    }

    fun assignExistingPlayer(slotNumber: Int, player: PlayerEntity) {
        val recordId = _activeRecordId.value ?: return
        viewModelScope.launch {
            try {
                statsWriteMutex.withLock {
                    repository.assignExistingPlayer(recordId, slotNumber, player.id)
                }
                _message.value = "${player.playerName} ko slot $slotNumber mein add kar diya."
                _playerSearchQuery.value = ""
            } catch (error: Exception) {
                _message.value = error.message ?: "Player slot update nahi hua."
            }
        }
    }

    fun addNewPlayerToSlot(
        slotNumber: Int,
        rawName: String,
        rawPhone: String,
        rawUid: String
    ) {
        val recordId = _activeRecordId.value ?: return
        viewModelScope.launch {
            val name = rawName.trim().replace(Regex("\\s+"), " ")
            val phone = rawPhone.trim().replace(Regex("[\\s()-]"), "")
            val uid = rawUid.trim()

            when {
                name.length !in 2..60 -> {
                    _message.value = "Player name 2 se 60 characters ka hona chahiye."
                    return@launch
                }
                !phone.matches(Regex("^\\+?[0-9]{7,15}$")) -> {
                    _message.value = "Mobile number mein 7 se 15 digits honi chahiye."
                    return@launch
                }
                !uid.matches(Regex("^[0-9]{5,20}$")) -> {
                    _message.value = "Free Fire UID 5 se 20 digits ka hona chahiye."
                    return@launch
                }
            }

            try {
                statsWriteMutex.withLock {
                    repository.createPlayerAndAssign(recordId, slotNumber, name, phone, uid)
                }
                _message.value = "$name register ho kar slot $slotNumber mein add ho gaya."
                _playerSearchQuery.value = ""
            } catch (_: SQLiteConstraintException) {
                _message.value = "Yeh Free Fire UID pehle se registered hai. Existing player select karein."
            } catch (error: Exception) {
                _message.value = error.message ?: "Naya player save nahi ho saka."
            }
        }
    }

    fun updateKills(slotNumber: Int, value: Int?) {
        updateStatValue("Kills", slotNumber) { recordId -> repository.saveKills(recordId, slotNumber, value) }
    }

    fun updateDamage(slotNumber: Int, value: Int?) {
        updateStatValue("Damage", slotNumber) { recordId -> repository.saveDamage(recordId, slotNumber, value) }
    }

    fun updateSurvivalSeconds(slotNumber: Int, value: Int?) {
        updateStatValue("Survival time", slotNumber) { recordId -> repository.saveSurvivalSeconds(recordId, slotNumber, value) }
    }

    fun updateBooyah(slotNumber: Int, value: Boolean) {
        updateStatValue("BOOYAH", slotNumber) { recordId -> repository.saveBooyah(recordId, slotNumber, value) }
    }

    private fun updateStatValue(label: String, slotNumber: Int, save: suspend (String) -> Unit) {
        val recordId = _activeRecordId.value ?: return
        viewModelScope.launch {
            try {
                statsWriteMutex.withLock { save(recordId) }
            } catch (error: Exception) {
                _message.value = error.message ?: "$label save nahi ho saka."
            }
        }
    }

    fun clearSlot(slotNumber: Int) {
        val recordId = _activeRecordId.value ?: return
        viewModelScope.launch {
            try {
                statsWriteMutex.withLock {
                    repository.clearSlot(recordId, slotNumber)
                }
                _message.value = "Slot $slotNumber khali kar diya. Purani assignment history save hai."
            } catch (error: Exception) {
                _message.value = error.message ?: "Slot clear nahi ho saka."
            }
        }
    }
}
