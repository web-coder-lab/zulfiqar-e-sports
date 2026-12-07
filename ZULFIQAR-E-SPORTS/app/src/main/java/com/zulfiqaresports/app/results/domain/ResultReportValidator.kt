package com.zulfiqaresports.app.results.domain

import com.zulfiqaresports.app.results.model.ResultReport

object ResultReportValidator {
    const val REQUIRED_PLAYER_COUNT = 48

    /** Export is enabled only for a complete, valid 48-player result. */
    fun validateFinalReport(report: ResultReport) {
        require(report.recordId.isNotBlank()) { "Record ID is missing." }
        require(report.recordName.isNotBlank()) { "Record name is missing." }
        require(report.players.size == REQUIRED_PLAYER_COUNT) {
            "A final report requires exactly $REQUIRED_PLAYER_COUNT players. Found ${report.players.size}."
        }

        val normalizedUids = report.players.map { it.uid.trim() }
        require(normalizedUids.none { it.isEmpty() }) { "One or more Free Fire UIDs are missing." }
        require(normalizedUids.distinct().size == normalizedUids.size) {
            "Duplicate Free Fire UIDs were found in this record."
        }

        report.players.forEachIndexed { index, player ->
            require(player.playerId.isNotBlank()) { "Player ${index + 1} has no player ID." }
            require(player.displayName.isNotBlank()) { "Player ${index + 1} has no display name." }
            require(player.kills >= 0) { "Kills cannot be negative for ${player.displayName}." }
            require(player.damage >= 0) { "Damage cannot be negative for ${player.displayName}." }
            require(player.survivalSeconds >= 0) { "Survival time cannot be negative for ${player.displayName}." }
            require(player.score.isFinite() && player.score >= 0.0) {
                "Score is invalid for ${player.displayName}."
            }
        }
    }
}
