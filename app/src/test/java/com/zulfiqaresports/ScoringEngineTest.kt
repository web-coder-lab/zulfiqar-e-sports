package com.zulfiqaresports

import com.zulfiqaresports.domain.ScoreWeights
import com.zulfiqaresports.domain.ScoringEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class ScoringEngineTest {
    @Test
    fun higherStatsRankFirst() {
        val rows = listOf(
            Triple("a", Triple(8, 1000, 400), Unit),
            Triple("b", Triple(12, 1500, 500), Unit),
            Triple("c", Triple(12, 1400, 500), Unit)
        )
        val scored = ScoringEngine.score(rows, ScoreWeights())
        assertEquals("b", scored.first().playerId)
        assertEquals(1, scored.first().rank)
        assertEquals(3, scored.size)
    }
}
