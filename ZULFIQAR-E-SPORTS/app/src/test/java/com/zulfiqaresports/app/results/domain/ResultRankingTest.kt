package com.zulfiqaresports.app.results.domain

import com.zulfiqaresports.app.results.model.ResultPlayer
import org.junit.Assert.assertEquals
import org.junit.Test

class ResultRankingTest {
    private fun player(
        id: String,
        score: Double,
        kills: Int,
        damage: Int,
        survival: Int,
        booyah: Boolean = false
    ) = ResultPlayer(id, "Player $id", "UID$id", kills, damage, survival, booyah, score)

    @Test
    fun scoreIsPrimarySortKey() {
        val ranked = ResultRanking.rank(
            listOf(
                player("A", 40.0, 10, 500, 300),
                player("B", 60.0, 2, 100, 100)
            )
        )
        assertEquals("B", ranked.first().player.playerId)
    }

    @Test
    fun killsThenDamageThenSurvivalBreakTies() {
        val ranked = ResultRanking.rank(
            listOf(
                player("A", 50.0, 4, 500, 300),
                player("B", 50.0, 5, 100, 100),
                player("C", 50.0, 5, 200, 90),
                player("D", 50.0, 5, 200, 120)
            )
        )
        assertEquals(listOf("D", "C", "B", "A"), ranked.map { it.player.playerId })
    }

    @Test
    fun exactPerformanceTiesShareRankAndSkipNextPosition() {
        val ranked = ResultRanking.rank(
            listOf(
                player("A", 80.0, 7, 600, 400),
                player("B", 80.0, 7, 600, 400),
                player("C", 70.0, 6, 500, 300)
            )
        )
        assertEquals(listOf(1, 1, 3), ranked.map { it.rank })
    }

    @Test
    fun booyahDoesNotChangeRanking() {
        val ranked = ResultRanking.rank(
            listOf(
                player("A", 40.0, 3, 200, 100, booyah = true),
                player("B", 60.0, 5, 400, 200, booyah = false)
            )
        )
        assertEquals("B", ranked.first().player.playerId)
    }
}
