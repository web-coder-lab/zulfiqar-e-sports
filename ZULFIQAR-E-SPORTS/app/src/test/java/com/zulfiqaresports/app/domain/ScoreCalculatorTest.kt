package com.zulfiqaresports.app.domain

import com.zulfiqaresports.app.data.local.RecordEntity
import com.zulfiqaresports.app.data.local.RecordPlayerSlotEntity
import com.zulfiqaresports.app.data.local.RecordSlotRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreCalculatorTest {
    @Test
    fun weightedScoreUsesRecordMaximumForEachMetric() {
        val result = ScoreCalculator.calculate(
            record(),
            listOf(
                player(1, "A", 10, 1000, 1000),
                player(2, "B", 5, 500, 500)
            )
        )

        assertEquals(100.0, result.players[0].totalScore, 0.000001)
        assertEquals(50.0, result.players[1].totalScore, 0.000001)
    }

    @Test
    fun booyahDoesNotChangeScoreOrRanking() {
        val result = ScoreCalculator.calculate(
            record(),
            listOf(
                player(1, "A", 8, 700, 500, booyah = true),
                player(2, "B", 8, 700, 500, booyah = false)
            )
        )

        assertEquals(result.players[0].totalScore, result.players[1].totalScore, 0.000001)
        assertEquals(result.players[0].rank, result.players[1].rank)
    }

    @Test
    fun incompleteStatsAreExcludedFromRanking() {
        val result = ScoreCalculator.calculate(
            record(),
            listOf(
                player(1, "A", 8, 700, 500),
                player(2, "B", 9, null, 500)
            )
        )

        assertEquals(1, result.players.size)
        assertEquals(1, result.completeCount)
        assertFalse(result.isFinal)
    }

    @Test
    fun tieBreakersApplyInKillsDamageSurvivalOrder() {
        val result = ScoreCalculator.calculate(
            record(killsWeight = 0, damageWeight = 100, survivalWeight = 0),
            listOf(
                player(1, "Lower kills", 5, 900, 900),
                player(2, "Higher kills", 6, 900, 500)
            )
        )

        assertEquals("Higher kills", result.players.first().playerName)
        assertEquals(1, result.players.first().rank)
    }

    @Test
    fun completeFortyEightPlayerRecordIsFinal() {
        val result = ScoreCalculator.calculate(
            record(),
            (1..48).map { player(it, "Player $it", it, it * 100, it * 10) }
        )

        assertEquals(48, result.assignedCount)
        assertEquals(48, result.completeCount)
        assertTrue(result.isFinal)
    }

    private fun record(
        killsWeight: Int = 50,
        damageWeight: Int = 30,
        survivalWeight: Int = 20
    ) = RecordEntity(
        id = "record-1",
        displayId = "ZFQ-TEST",
        recordName = "Test record",
        createdAt = 1L,
        updatedAt = 1L,
        killsWeight = killsWeight,
        damageWeight = damageWeight,
        survivalWeight = survivalWeight
    )

    private fun player(
        slot: Int,
        name: String,
        kills: Int?,
        damage: Int?,
        survival: Int?,
        booyah: Boolean? = null
    ): RecordSlotRow = RecordSlotRow(
        slot = RecordPlayerSlotEntity(
            recordId = "record-1",
            slotNumber = slot,
            playerId = "player-$slot",
            assignedAt = 1L,
            updatedAt = 1L,
            kills = kills,
            damage = damage,
            survivalSeconds = survival,
            booyah = booyah,
            statsUpdatedAt = 1L
        ),
        playerName = name,
        freeFireUid = (10000 + slot).toString()
    )
}
