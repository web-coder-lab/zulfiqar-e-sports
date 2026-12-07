package com.zulfiqaresports.app.results.model

/**
 * Deliberately contains only fields that are safe for result reports.
 * Do not add phone numbers, passwords, private account details, contributions,
 * or payout information to this export model.
 */
data class ResultPlayer(
    val playerId: String,
    val displayName: String,
    val uid: String,
    val kills: Int,
    val damage: Int,
    val survivalSeconds: Int,
    val booyah: Boolean,
    val score: Double
)

data class ResultReport(
    val recordId: String,
    val recordName: String,
    val generatedAtEpochMillis: Long,
    val players: List<ResultPlayer>,
    val scoringRuleLabel: String
)

data class RankedPlayer(
    val rank: Int,
    val player: ResultPlayer
)

enum class ReportAudience {
    PUBLIC,
    ADMIN
}
