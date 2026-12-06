package com.zulfiqaresports.domain

data class ScoreWeights(val kills: Double = 0.50, val damage: Double = 0.30, val survival: Double = 0.20) {
    val version: String get() = "v1-k${kills}-d${damage}-s${survival}"
}

data class ScoredRow(
    val playerId: String,
    val kills: Int,
    val damage: Int,
    val survivalSeconds: Int,
    val score: Double,
    val rank: Int
)

object ScoringEngine {
    fun score(
        rows: List<Triple<String, Triple<Int, Int, Int>, Unit>>,
        weights: ScoreWeights
    ): List<ScoredRow> {
        if (rows.isEmpty()) return emptyList()
        val maxKills = rows.maxOf { it.second.first }.coerceAtLeast(1)
        val maxDamage = rows.maxOf { it.second.second }.coerceAtLeast(1)
        val maxSurvival = rows.maxOf { it.second.third }.coerceAtLeast(1)
        val scored = rows.map { (id, stats, _) ->
            val (k, d, s) = stats
            val score = weights.kills * (k.toDouble() / maxKills) +
                weights.damage * (d.toDouble() / maxDamage) +
                weights.survival * (s.toDouble() / maxSurvival)
            ScoredRow(id, k, d, s, score, 0)
        }
        val ordered = scored.sortedWith(
            compareByDescending<ScoredRow> { it.score }
                .thenByDescending { it.kills }
                .thenByDescending { it.damage }
                .thenByDescending { it.survivalSeconds }
                .thenBy { it.playerId }
        )
        return ordered.mapIndexed { index, row -> row.copy(rank = index + 1) }
    }
}
