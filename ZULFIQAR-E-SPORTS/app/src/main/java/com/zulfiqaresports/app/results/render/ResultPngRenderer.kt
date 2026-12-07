package com.zulfiqaresports.app.results.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.zulfiqaresports.app.results.domain.ReportFormatters
import com.zulfiqaresports.app.results.domain.ResultRanking
import com.zulfiqaresports.app.results.model.ReportAudience
import com.zulfiqaresports.app.results.model.ResultReport

/** Renders one tall, shareable result image for all 48 players. */
object ResultPngRenderer {
    private const val WIDTH = 1440
    private const val HEADER_HEIGHT = 420
    private const val ROW_HEIGHT = 58
    private const val FOOTER_HEIGHT = 116

    private const val BACKGROUND = 0xFF0B0B0F.toInt()
    private const val PANEL = 0xFF17171E.toInt()
    private const val PANEL_ALT = 0xFF202029.toInt()
    private const val RED = 0xFFE04450.toInt()
    private const val GOLD = 0xFFE2B957.toInt()
    private const val WHITE = 0xFFF5F5F7.toInt()
    private const val MUTED = 0xFFA8A8B1.toInt()
    private const val GREEN = 0xFF69C58A.toInt()

    fun render(report: ResultReport, audience: ReportAudience): Bitmap {
        val ranked = ResultRanking.rank(report.players)
        val height = HEADER_HEIGHT + (ranked.size * ROW_HEIGHT) + FOOTER_HEIGHT
        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        canvas.drawColor(BACKGROUND)

        val titlePaint = paint(58f, WHITE, bold = true)
        val subtitlePaint = paint(27f, MUTED)
        val labelPaint = paint(21f, MUTED, bold = true)
        val rowPaint = paint(23f, WHITE)
        val smallPaint = paint(19f, MUTED)
        val scorePaint = paint(23f, GOLD, bold = true)
        val centerPaint = paint(22f, WHITE, bold = true).apply { textAlign = Paint.Align.CENTER }

        canvas.drawRoundRect(RectF(36f, 28f, WIDTH - 36f, 330f), 28f, 28f, fill(PANEL))
        canvas.drawRoundRect(RectF(36f, 28f, 52f, 330f), 8f, 8f, fill(RED))
        canvas.drawText("ZULFIQAR E SPORTS", 88f, 112f, titlePaint)
        canvas.drawText(report.recordName.take(58), 90f, 166f, paint(34f, WHITE, bold = true))
        canvas.drawText("Record ID: ${report.recordId.take(48)}", 90f, 220f, subtitlePaint)
        canvas.drawText("Generated: ${ReportFormatters.generatedAt(report.generatedAtEpochMillis)}", 90f, 264f, subtitlePaint)
        val audienceLabel = if (audience == ReportAudience.PUBLIC) "PUBLIC RESULT" else "ADMIN COPY"
        canvas.drawText(audienceLabel, 90f, 307f, paint(20f, RED, bold = true))

        val tableTop = 354f
        canvas.drawRoundRect(RectF(36f, tableTop, WIDTH - 36f, tableTop + 48f), 12f, 12f, fill(RED))
        val headerBaseline = tableTop + 32f
        canvas.drawText("RANK", 58f, headerBaseline, labelPaint.apply { color = WHITE })
        canvas.drawText("PLAYER", 158f, headerBaseline, labelPaint)
        canvas.drawText("FREE FIRE UID", 520f, headerBaseline, labelPaint)
        canvas.drawText("BOOYAH", 850f, headerBaseline, labelPaint)
        canvas.drawText("KILLS", 930f, headerBaseline, labelPaint)
        canvas.drawText("DAMAGE", 1032f, headerBaseline, labelPaint)
        canvas.drawText("SURVIVAL", 1155f, headerBaseline, labelPaint)
        canvas.drawText("SCORE", 1330f, headerBaseline, labelPaint)
        labelPaint.color = MUTED

        ranked.forEachIndexed { index, item ->
            val top = tableTop + 58f + index * ROW_HEIGHT
            val bottom = top + ROW_HEIGHT - 5f
            val background = if (index % 2 == 0) PANEL else PANEL_ALT
            canvas.drawRoundRect(RectF(36f, top, WIDTH - 36f, bottom), 9f, 9f, fill(background))

            val rankColor = when (item.rank) {
                1 -> GOLD
                2 -> 0xFFC7D0D9.toInt()
                3 -> 0xFFCD936B.toInt()
                else -> WHITE
            }
            val rankPaint = paint(23f, rankColor, bold = true).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText(item.rank.toString(), 87f, top + 36f, rankPaint)
            canvas.drawText(item.player.displayName.take(24), 158f, top + 36f, rowPaint)
            canvas.drawText(item.player.uid.take(22), 520f, top + 36f, smallPaint)
            canvas.drawText(if (item.player.booyah) "YES" else "—", 874f, top + 36f, paint(18f, if (item.player.booyah) GREEN else MUTED, bold = true).apply { textAlign = Paint.Align.CENTER })
            canvas.drawText(item.player.kills.toString(), 950f, top + 36f, centerPaint)
            canvas.drawText(item.player.damage.toString(), 1074f, top + 36f, centerPaint)
            canvas.drawText(ReportFormatters.survivalTime(item.player.survivalSeconds), 1175f, top + 36f, smallPaint)
            canvas.drawText(ReportFormatters.score(item.player.score), 1330f, top + 36f, scorePaint)
        }

        val footerTop = HEADER_HEIGHT + ranked.size * ROW_HEIGHT
        canvas.drawRoundRect(
            RectF(36f, footerTop.toFloat(), WIDTH - 36f, (footerTop + FOOTER_HEIGHT - 12).toFloat()),
            18f, 18f, fill(PANEL)
        )
        val killsTotal = ranked.sumOf { it.player.kills }
        val damageTotal = ranked.sumOf { it.player.damage.toLong() }
        canvas.drawText("PLAYERS: ${ranked.size}/48", 64f, footerTop + 52f, subtitlePaint)
        canvas.drawText("TOTAL KILLS: $killsTotal", 440f, footerTop + 52f, subtitlePaint)
        canvas.drawText("TOTAL DAMAGE: $damageTotal", 850f, footerTop + 52f, subtitlePaint)
        canvas.drawText("${report.scoringRuleLabel.take(64)} · BOOYAH does not decide rank", 64f, footerTop + 88f, smallPaint)

        return bitmap
    }

    private fun paint(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        else android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
}
