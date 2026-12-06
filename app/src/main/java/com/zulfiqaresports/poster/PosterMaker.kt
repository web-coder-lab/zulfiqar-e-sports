package com.zulfiqaresports.poster

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.zulfiqaresports.data.LifetimeRow
import com.zulfiqaresports.data.MatchResult
import com.zulfiqaresports.data.Player
import com.zulfiqaresports.data.Tournament

object PosterMaker {
    fun winner(tournament: Tournament, player: Player, result: MatchResult): Bitmap =
        card("WINNER", tournament.title, player.displayName, player.uid, result)

    fun top3(tournament: Tournament, rows: List<Pair<Player, MatchResult>>): Bitmap {
        val bmp = Bitmap.createBitmap(1080, 1600, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D4AF37"); textSize = 64f; typeface = Typeface.DEFAULT_BOLD }
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 42f }
        val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C1121F"); textSize = 36f }
        c.drawText("ZULFIQAR E SPORTS", 60f, 120f, gold)
        c.drawText("TOP 3  •  ${tournament.title}", 60f, 200f, red)
        rows.take(3).forEachIndexed { i, (p, r) ->
            val y = 360f + i * 320f
            c.drawText("#${r.rank}  ${p.displayName}", 60f, y, white)
            c.drawText("Kills ${r.kills}   Damage ${r.damage}   Survival ${r.survivalSeconds}s", 60f, y + 70f, gold)
        }
        return bmp
    }

    fun leaderboard(tournament: Tournament, rows: List<Pair<Player, MatchResult>>): List<Bitmap> {
        val pages = rows.chunked(12)
        return pages.mapIndexed { page, chunk ->
            val bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(Color.BLACK)
            val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D4AF37"); textSize = 48f; typeface = Typeface.DEFAULT_BOLD }
            val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 32f }
            c.drawText("ZULFIQAR E SPORTS", 40f, 90f, gold)
            c.drawText("${tournament.title}  •  Page ${page + 1}/${pages.size}", 40f, 150f, white)
            chunk.forEachIndexed { i, (p, r) ->
                val y = 240f + i * 130f
                c.drawText("${r.rank}. ${p.displayName}", 40f, y, white)
                c.drawText("K ${r.kills}  D ${r.damage}  S ${r.survivalSeconds}s  Score ${"%.2f".format(r.score)}", 40f, y + 46f, gold)
            }
            bmp
        }
    }

    fun playerCard(player: Player, row: LifetimeRow): Bitmap =
        simple("PLAYER CARD", player.displayName, "UID ${player.uid}\nMatches ${row.tournaments}\nKills ${row.kills}\nDamage ${row.damage}")

    private fun card(label: String, title: String, name: String, uid: String, result: MatchResult): Bitmap =
        simple(label, name, "$title\nUID $uid\nKills ${result.kills}\nDamage ${result.damage}\nSurvival ${result.survivalSeconds}s\nRank ${result.rank}")

    private fun simple(label: String, title: String, body: String): Bitmap {
        val bmp = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D4AF37"); textSize = 56f; typeface = Typeface.DEFAULT_BOLD }
        val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C1121F"); textSize = 40f; typeface = Typeface.DEFAULT_BOLD }
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 42f }
        c.drawText("ZULFIQAR E SPORTS", 60f, 120f, gold)
        c.drawText(label, 60f, 200f, red)
        c.drawText(title, 60f, 320f, white)
        body.lines().forEachIndexed { i, line -> c.drawText(line, 60f, 430f + i * 70f, white) }
        return bmp
    }
}
