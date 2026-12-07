package com.zulfiqaresports.app.data

import androidx.room.withTransaction
import com.zulfiqaresports.app.data.local.PlayerDao
import com.zulfiqaresports.app.data.local.PlayerEntity
import com.zulfiqaresports.app.data.local.ZulfiqarDatabase
import com.zulfiqaresports.app.sync.data.RoomChangeJournal
import com.zulfiqaresports.app.security.audit.AdminAuditLogger
import com.zulfiqaresports.app.security.audit.AuditActor
import kotlinx.coroutines.flow.Flow

class PlayerRepository(
    private val database: ZulfiqarDatabase,
    private val playerDao: PlayerDao,
    private val journal: RoomChangeJournal,
    private val auditLogger: AdminAuditLogger,
    private val auditActor: () -> AuditActor
) {
    fun observePlayers(includeArchived: Boolean): Flow<List<PlayerEntity>> =
        playerDao.observePlayers(includeArchived)

    fun searchPlayers(
        query: String,
        digitsQuery: String,
        includeArchived: Boolean
    ): Flow<List<PlayerEntity>> = playerDao.searchPlayers(query, digitsQuery, includeArchived)

    suspend fun findByUid(uid: String): PlayerEntity? = playerDao.findByUid(uid)

    suspend fun insert(player: PlayerEntity) {
        database.withTransaction {
            playerDao.insert(player)
            journal.player(player)
            audit("player.created", "player", player.id, mapOf("playerId" to player.id))
        }
    }

    suspend fun update(player: PlayerEntity): Int = database.withTransaction {
        val before = playerDao.findById(player.id)
        val changed = playerDao.update(player)
        if (changed > 0) {
            journal.player(player)
            audit("player.updated", "player", player.id, mapOf(
                "playerId" to player.id,
                "field" to "identity",
                "oldValue" to before?.playerName.orEmpty(),
                "newValue" to player.playerName
            ))
        }
        changed
    }

    suspend fun setArchived(
        playerId: String,
        archived: Boolean,
        archivedAt: Long?,
        updatedAt: Long
    ): Int = database.withTransaction {
        val changed = playerDao.setArchived(playerId, archived, archivedAt, updatedAt)
        if (changed > 0) {
            val updated = playerDao.findById(playerId)
                ?: error("Player disappeared while updating archive state")
            journal.player(updated)
            audit(
                if (archived) "player.archived" else "player.restored",
                "player", playerId, mapOf(
                    "playerId" to playerId, "field" to "archived",
                    "oldValue" to (!archived).toString(), "newValue" to archived.toString()
                )
            )
        }
        changed
    }

    private suspend fun audit(
        action: String, targetType: String, targetId: String, metadata: Map<String, String>
    ) {
        val actor = auditActor()
        auditLogger.log(actor.actorId, actor.role, action, targetType, targetId, metadata)
    }
}
