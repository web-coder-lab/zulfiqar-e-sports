package com.zulfiqaresports.app.results.domain

import com.zulfiqaresports.app.results.model.RankedPlayer
import com.zulfiqaresports.app.results.model.ResultPlayer

/**
 * Sort order matches the documented project rule:
 * score, then kills, then damage, then survival time.
 * BOOYAH is intentionally not a ranking factor.
 */
object ResultRanking {
    private val comparator = compareByDescending<ResultPlayer> { it.score }
        .thenByDescending { it.kills }
        .thenByDescending { it.damage }
        .thenByDescending { it.survivalSeconds }
        .thenBy { it.uid }

    fun rank(players: List<ResultPlayer>): List<RankedPlayer> {
        val sorted = players.sortedWith(comparator)
        var currentRank = 0
        var previous: ResultPlayer? = null

        return sorted.mapIndexed { index, player ->
            if (previous == null || !sameStanding(previous!!, player)) {
                currentRank = index + 1
            }
            previous = player
            RankedPlayer(rank = currentRank, player = player)
        }
    }

    private fun sameStanding(a: ResultPlayer, b: ResultPlayer): Boolean =
        a.score.compareTo(b.score) == 0 &&
            a.kills == b.kills &&
            a.damage == b.damage &&
            a.survivalSeconds == b.survivalSeconds
}
