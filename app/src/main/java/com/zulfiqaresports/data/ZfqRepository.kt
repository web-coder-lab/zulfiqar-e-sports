package com.zulfiqaresports.data

import android.content.Context
import android.provider.Settings
import com.google.gson.Gson
import com.zulfiqaresports.domain.ScoreWeights
import com.zulfiqaresports.domain.ScoringEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

class ZfqRepository(private val context: Context) {
    private val db = ZfqDatabase.get(context)
    private val gson = Gson()
    val deviceId: String = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "device"

    fun players(): Flow<List<Player>> = db.players().observeAll()
    fun tournaments(): Flow<List<Tournament>> = db.tournaments().observeAll()
    fun slots(tid: String): Flow<List<Slot>> = db.slots().observe(tid)
    fun results(tid: String): Flow<List<MatchResult>> = db.results().observe(tid)
    fun logs(): Flow<List<ActivityLog>> = db.logs().recent()
    fun pendingSync(): Flow<Int> = db.sync().pendingCount()
    fun prizes(): Flow<List<Prize>> = db.accounting().allPrizes()

    suspend fun dashboard(): DashboardStats = DashboardStats(
        players = db.players().count(),
        tournaments = db.tournaments().count(),
        completed = db.tournaments().completed(),
        kills = db.results().totalKills(),
        damage = db.results().totalDamage(),
        results = db.results().count()
    )

    suspend fun registerPlayer(name: String, display: String, phone: String, uid: String): Result<Player> {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank() || name.isBlank()) return Result.failure(IllegalArgumentException("Name aur UID zaroori hain."))
        db.players().byUid(cleanUid)?.let {
            return Result.failure(DuplicateUid(it))
        }
        val now = System.currentTimeMillis()
        val player = Player(UUID.randomUUID().toString(), name.trim(), display.ifBlank { name.trim() }, phone.trim(), cleanUid, now, now)
        db.players().insert(player)
        log("PLAYER_REGISTERED", player.id, "", "${player.originalName}|${player.uid}")
        enqueue("players", player.id, player)
        return Result.success(player)
    }

    suspend fun updatePlayer(player: Player) {
        db.players().update(player.copy(updatedAt = System.currentTimeMillis()))
        log("PLAYER_EDITED", player.id, "", player.originalName)
        enqueue("players", player.id, player)
    }

    suspend fun findPlayer(query: String) = db.players().search(query.trim())
    suspend fun player(id: String) = db.players().get(id)
    suspend fun tournament(id: String) = db.tournaments().get(id)
    suspend fun resultsList(id: String) = db.results().forTournament(id)
    suspend fun playerResults(id: String) = db.results().forPlayer(id)
    suspend fun playerContributions(id: String) = db.accounting().forPlayer(id)

    suspend fun createTournament(title: String, weights: ScoreWeights): Tournament {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val t = Tournament(id, title.ifBlank { "Tournament" }, now, now, "OPEN", weights.version, weights.kills, weights.damage, weights.survival)
        db.tournaments().insert(t)
        db.slots().insertAll((1..48).map { n -> Slot(UUID.randomUUID().toString(), id, n, null, 0.0) })
        log("TOURNAMENT_CREATED", id, "", t.title)
        enqueue("tournaments", id, t)
        return t
    }

    suspend fun assignSlot(slot: Slot, player: Player, contribution: Double, reason: String?) {
        val previous = slot.playerId
        val updated = if (previous != null && previous != player.id) {
            slot.copy(
                playerId = player.id,
                contribution = contribution,
                replacedFromPlayerId = previous,
                replacementReason = reason,
                replacedAt = System.currentTimeMillis(),
                replacedBy = deviceId
            )
        } else slot.copy(playerId = player.id, contribution = contribution)
        db.slots().update(updated)
        db.accounting().addContribution(
            Contribution(UUID.randomUUID().toString(), slot.tournamentId, player.id, contribution, reason ?: "", System.currentTimeMillis())
        )
        log(if (previous == null) "SLOT_FILLED" else "PLAYER_REPLACED", slot.id, previous ?: "", player.id)
        enqueue("slots", slot.id, updated)
    }

    suspend fun saveResult(tournamentId: String, playerId: String, kills: Int, damage: Int, survival: Int) {
        val existing = db.results().forTournament(tournamentId).firstOrNull { it.playerId == playerId }
        val row = MatchResult(
            existing?.id ?: UUID.randomUUID().toString(),
            tournamentId, playerId, kills, damage, survival, 0.0, 0, true, System.currentTimeMillis()
        )
        db.results().upsert(row)
        log("RESULT_ENTERED", row.id, "", "$kills/$damage/$survival")
        enqueue("results", row.id, row)
    }

    suspend fun finalizeTournament(tournament: Tournament): Result<Unit> {
        val slots = db.slots().list(tournament.id)
        if (slots.any { it.playerId == null }) {
            return Result.failure(IllegalStateException("48 slots mein se kuch khali hain."))
        }
        val results = db.results().forTournament(tournament.id)
        val ids = slots.mapNotNull { it.playerId }.toSet()
        if (results.map { it.playerId }.toSet() != ids) {
            return Result.failure(IllegalStateException("Har player ka result complete karein."))
        }
        val weights = ScoreWeights(tournament.killWeight, tournament.damageWeight, tournament.survivalWeight)
        val scored = ScoringEngine.score(results.map { Triple(it.playerId, Triple(it.kills, it.damage, it.survivalSeconds), Unit) }, weights)
        scored.forEach { row ->
            val old = results.first { it.playerId == row.playerId }
            db.results().upsert(old.copy(score = row.score, rank = row.rank))
        }
        db.tournaments().update(tournament.copy(status = "FINALIZED", finalizedAt = System.currentTimeMillis()))
        log("TOURNAMENT_FINALIZED", tournament.id, tournament.status, "FINALIZED")
        return Result.success(Unit)
    }

    suspend fun lifetime(): List<LifetimeRow> {
        val resultsByPlayer = mutableMapOf<String, MutableList<MatchResult>>()
        val tournamentList = db.tournaments().observeAll().first()
        for (t in tournamentList.filter { it.status == "FINALIZED" }) {
            for (r in db.results().forTournament(t.id)) {
                resultsByPlayer.getOrPut(r.playerId) { mutableListOf() }.add(r)
            }
        }
        val playerList = db.players().observeAll().first()
        return playerList.map { p ->
            val rows = resultsByPlayer[p.id].orEmpty()
            LifetimeRow(
                player = p,
                tournaments = rows.size,
                kills = rows.sumOf { it.kills },
                damage = rows.sumOf { it.damage },
                survival = rows.sumOf { it.survivalSeconds },
                bestScore = rows.maxOfOrNull { it.score } ?: 0.0
            )
        }.sortedByDescending { it.kills }
    }

    suspend fun addPrize(tournamentId: String, title: String, amount: Double, note: String) {
        val prize = Prize(UUID.randomUUID().toString(), tournamentId, title, amount, true, "RECORDED", note, System.currentTimeMillis())
        db.accounting().addPrize(prize)
        log("PRIZE_RECORDED", prize.id, "", "$title:$amount")
        enqueue("prizes", prize.id, prize)
    }

    suspend fun setting(key: String) = db.settings().get(key)
    suspend fun putSetting(key: String, value: String) = db.settings().put(Setting(key, value))

    suspend fun allForExport(): ExportBundle {
        val players = db.players().observeAll().first()
        val tournaments = db.tournaments().observeAll().first()
        val slots = mutableListOf<Slot>()
        val results = mutableListOf<MatchResult>()
        for (t in tournaments) {
            slots += db.slots().list(t.id)
            results += db.results().forTournament(t.id)
        }
        return ExportBundle(players, tournaments, slots, results)
    }

    private suspend fun log(type: String, recordId: String, old: String, new: String) {
        db.logs().insert(
            ActivityLog(UUID.randomUUID().toString(), type, recordId, "local-admin", old, new, deviceId, System.currentTimeMillis(), "LOCAL")
        )
    }

    private suspend fun enqueue(collection: String, id: String, payload: Any) {
        db.sync().enqueue(SyncItem(UUID.randomUUID().toString(), collection, id, gson.toJson(payload), System.currentTimeMillis(), "PENDING"))
    }

    suspend fun pendingItems() = db.sync().pending()
    suspend fun markSynced(id: String) = db.sync().mark(id, "SYNCED", "")
    suspend fun markFailed(id: String, error: String) = db.sync().mark(id, "FAILED", error)
}

data class DashboardStats(
    val players: Int,
    val tournaments: Int,
    val completed: Int,
    val kills: Int,
    val damage: Int,
    val results: Int
)

data class LifetimeRow(
    val player: Player,
    val tournaments: Int,
    val kills: Int,
    val damage: Int,
    val survival: Int,
    val bestScore: Double
)

data class ExportBundle(
    val players: List<Player>,
    val tournaments: List<Tournament>,
    val slots: List<Slot>,
    val results: List<MatchResult>
)

class DuplicateUid(val existing: Player) : Exception("Ye UID pehle se registered hai.")
