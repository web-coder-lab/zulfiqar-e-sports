package com.zulfiqaresports.app.domain

import com.zulfiqaresports.app.data.local.RecordEntity
import com.zulfiqaresports.app.data.local.RecordSlotRow
import kotlin.math.abs
import kotlin.math.round

data class RankedPlayer(
    val rank: Int,
    val slotNumber: Int,
    val playerId: String,
    val playerName: String,
    val uid: String,
    val kills: Int,
    val damage: Int,
    val survivalSeconds: Int,
    val booyah: Boolean?,
    val killsPoints: Double,
    val damagePoints: Double,
    val survivalPoints: Double,
    val totalScore: Double
)

data class RecordRanking(
    val record: RecordEntity,
    val assignedCount: Int,
    val completeCount: Int,
    val isFinal: Boolean,
    val players: List<RankedPlayer>
)

/**
 * Transparent record-local scoring:
 * category points = (player metric / highest metric among complete players) * category weight.
 * BOOYAH is shown as context only and never changes score or rank.
 */
object ScoreCalculator {
    fun calculate(record: RecordEntity, slots: List<RecordSlotRow>): RecordRanking {
        val assigned = slots.filter { it.slot.playerId != null }
        val complete = assigned.filter {
            it.slot.kills != null && it.slot.damage != null && it.slot.survivalSeconds != null &&
                !it.playerName.isNullOrBlank() && !it.freeFireUid.isNullOrBlank()
        }

        val maxKills = complete.maxOfOrNull { it.slot.kills ?: 0 } ?: 0
        val maxDamage = complete.maxOfOrNull { it.slot.damage ?: 0 } ?: 0
        val maxSurvival = complete.maxOfOrNull { it.slot.survivalSeconds ?: 0 } ?: 0

        val scored = complete.map { row ->
            val kills = row.slot.kills ?: 0
            val damage = row.slot.damage ?: 0
            val survival = row.slot.survivalSeconds ?: 0
            val killsPoints = normalizedPoints(kills, maxKills, record.killsWeight)
            val damagePoints = normalizedPoints(damage, maxDamage, record.damageWeight)
            val survivalPoints = normalizedPoints(survival, maxSurvival, record.survivalWeight)
            val rawTotal = killsPoints + damagePoints + survivalPoints
            RankedPlayer(
                rank = 0,
                slotNumber = row.slot.slotNumber,
                playerId = row.slot.playerId.orEmpty(),
                playerName = row.playerName.orEmpty(),
                uid = row.freeFireUid.orEmpty(),
                kills = kills,
                damage = damage,
                survivalSeconds = survival,
                booyah = row.slot.booyah,
                killsPoints = round2(killsPoints),
                damagePoints = round2(damagePoints),
                survivalPoints = round2(survivalPoints),
                totalScore = round(rawTotal * 1_000_000.0) / 1_000_000.0
            )
        }.sortedWith(
            compareByDescending<RankedPlayer> { it.totalScore }
                .thenByDescending { it.kills }
                .thenByDescending { it.damage }
                .thenByDescending { it.survivalSeconds }
                .thenBy { it.uid }
        )

        var previous: RankedPlayer? = null
        var currentRank = 0
        val ranked = scored.mapIndexed { index, player ->
            val prior = previous
            val samePerformance = prior != null &&
                abs(prior.totalScore - player.totalScore) < 0.000001 &&
                prior.kills == player.kills &&
                prior.damage == player.damage &&
                prior.survivalSeconds == player.survivalSeconds
            if (!samePerformance) currentRank = index + 1
            previous = player
            player.copy(rank = currentRank)
        }

        val isFinal = assigned.size == PLAYER_CAPACITY && complete.size == PLAYER_CAPACITY
        return RecordRanking(
            record = record,
            assignedCount = assigned.size,
            completeCount = complete.size,
            isFinal = isFinal,
            players = ranked
        )
    }

    private fun normalizedPoints(value: Int, maximum: Int, weight: Int): Double {
        if (maximum <= 0 || weight <= 0) return 0.0
        return value.toDouble() / maximum.toDouble() * weight.toDouble()
    }

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0

    private const val PLAYER_CAPACITY = 48
}
