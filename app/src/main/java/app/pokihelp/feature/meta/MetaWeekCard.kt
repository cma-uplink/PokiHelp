package app.pokihelp.feature.meta

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.deltaNumber
import app.pokihelp.core.designsystem.percentText
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.teams.share.CardMeasure
import app.pokihelp.feature.teams.share.CardOp
import app.pokihelp.feature.teams.share.CardPage
import app.pokihelp.feature.teams.share.CardPen
import app.pokihelp.feature.teams.share.CardRect
import app.pokihelp.feature.teams.share.CardSpec
import app.pokihelp.feature.teams.share.CardSprite
import app.pokihelp.feature.teams.share.CardText
import app.pokihelp.feature.teams.share.renderCard

/** Smogon's numbers are monthly: its picture says month. */
const val META_MONTH_TITLE = "Meta this month"
const val META_WEEK_TITLE = "Meta this week"
const val WEEK_NEW = "New"
/** How many of the usage list the picture shows. */
const val WEEK_ROWS = 10

/** The site's name as text ("championsbattledata.com"): a picture can't hold a link, so the card names it. */
val BATTLE_DATA_HOST: String = BATTLE_DATA_SITE.removePrefix("https://").removePrefix("http://").trimEnd('/')

/**
 * One Pokémon on the picture. [share]: its percent of teams, null for live data, which has ranks only; [change]: "6" (live places), "+3.1"
 * (Smogon share points) or "New", null when it stood still.
 */
data class WeekEntry(val rank: Int, val name: String, val spriteId: String, val type: String, val share: Double?, val change: String?, val kind: Mover?)

/** The picture: [sub] the format and dates under the title, [entries] the first ten of the usage list, [source] the credit lines. */
data class MetaWeek(val sub: String, val entries: List<WeekEntry>, val source: List<String>, val live: Boolean) {
    val title: String get() = if (live) META_WEEK_TITLE else META_MONTH_TITLE
}

/** The first [WEEK_ROWS] of [rows]; with [live] the change is in places, and never a share. */
internal fun weekEntries(rows: List<UsageRow>, live: Boolean): List<WeekEntry> = rows.take(WEEK_ROWS).map { r ->
    val (kind, change) = if (live) r.arrow?.let { it.kind to (if (it.kind == Mover.NEW) WEEK_NEW else "${it.places}") } ?: (null to null)
    else r.mover?.let { it.kind to (if (it.kind == Mover.NEW) WEEK_NEW else deltaNumber(it.delta * 100)) } ?: (null to null)
    WeekEntry(r.mon.rank, r.name, r.species.spriteId, r.species.types.first(), if (live || r.rankOnly) null else r.mon.usage * 100, change, kind)
}

/** "15 Dec – 22 Dec 2026" (one year said once), "Oct – Nov 2026", or both in full across a new year. */
internal fun weekRange(from: String, to: String): String {
    val a = from.substringBeforeLast(' ')
    return if (from.substringAfterLast(' ') == to.substringAfterLast(' ') && a != from) "$a – $to" else "$from – $to"
}

private fun formatWord(doubles: Boolean) = if (doubles) "Doubles" else "Singles"

/**
 * Live ranks with the places moved since [LiveMoverState.since]. The credit their API rules ask for, word for word, then the site's
 * name and the day the ranks were built. Null when nothing moved or the list isn't there.
 */
fun liveMetaWeek(m: LiveMoverState, rows: List<UsageRow>, doubles: Boolean): MetaWeek? {
    if (m.sections.isEmpty || rows.isEmpty()) return null
    return MetaWeek(
        "${formatWord(doubles)} · ${weekRange(dateText(m.since), dateText(m.updated))}", weekEntries(rows, live = true),
        listOf(BATTLE_DATA_CREDIT, "$BATTLE_DATA_HOST · updated ${dateText(m.updated)}"), live = true,
    )
}

/** Smogon's months: shares may show. The source line names the month, and the ladder note says where the numbers come from. Null when nothing moved. */
fun smogonMetaWeek(m: MoverSections, rows: List<UsageRow>, label: String, f: UsageFormat, doubles: Boolean): MetaWeek? {
    if (m.isEmpty || rows.isEmpty()) return null
    val prev = f.months.dropLast(1).lastOrNull()
    val range = if (prev != null) weekRange(monthText(prev), monthText(f.month)) else monthText(f.month)
    return MetaWeek("${formatWord(doubles)} · $range", weekEntries(rows, live = false), listOf(shortSourceText(label, f), LADDER_NOTE), live = false)
}

/** What Movers compares, as a picture: the live list when the tab shows live moves, else Smogon's. Null when there is nothing to share. */
fun metaWeekOf(s: MetaState): MetaWeek? {
    s.liveMovers?.let { return liveMetaWeek(it, s.live?.rows.orEmpty(), s.doubles) }
    val f = s.format ?: return null
    val file = s.file ?: return null
    return smogonMetaWeek(s.movers, s.rows, file.label, f, s.doubles)
}

/** The drawn picture, with where each row went (for the tests). */
data class WeekLayout(val rows: List<CardRect>, override val ops: List<CardOp>) : CardPage

/**
 * The first ten of the usage list (V7c), a row of 30 dp each: rank, sprite, name, then its share with a bar and the change. Live data has
 * no shares, so its rows leave the bar and the percent out.
 */
fun metaWeekLayout(week: MetaWeek, dark: Boolean, measure: CardMeasure): WeekLayout {
    val pen = CardPen(dark, measure)
    val u = CardSpec.U
    var y = pen.header(week.title, week.sub) + 8 * u
    val top = week.entries.mapNotNull { it.share }.maxOrNull() ?: 0.0
    val rows = mutableListOf<CardRect>()
    // Two lines of source leave less room: the rows give up a little so that the last one ends over the foot.
    val room = CardSpec.HEIGHT - CardSpec.EDGE - pen.footerHeight(week.source) - y - 4 * u
    val h = minOf(29 * u, room / maxOf(week.entries.size, 1) - CardSpec.LINE)
    week.entries.forEachIndexed { i, e ->
        fun mid(style: CardText) = y + (h - style.lineHeight) / 2
        pen.line("${e.rank}", pen.left + 16 * u, mid(CardText.Number), 16 * u, CardText.Number, pen.pal.text, end = true)
        val sprite = CardRect(pen.left + 24 * u, y + (h - 24 * u) / 2, 24 * u, 24 * u)
        pen.sprite(sprite, i, e.type)
        val tint: Color = when (e.kind) { Mover.RISING -> pen.pal.up; Mover.FALLING -> pen.pal.down; else -> pen.pal.text }
        if (e.change != null) {
            pen.line(e.change, pen.right, mid(CardText.Cap), 32 * u, CardText.Cap, tint, end = true)
            if (e.kind != Mover.NEW) pen.arrow(e.kind == Mover.RISING, pen.right - pen.w(e.change, CardText.Cap) - 13 * u, y + h / 2, tint)
        }
        var end = pen.right - 44 * u
        if (e.share != null) {
            pen.line(percentText(e.share), end, mid(CardText.Number), 40 * u, CardText.Number, pen.pal.value, end = true)
            val bar = CardRect(end - 120 * u, y + (h - 6 * u) / 2, 72 * u, 6 * u)
            pen.bar(bar, if (top > 0) (e.share / top).toFloat() else 0f)
            end = bar.x - 8 * u
        }
        pen.line(e.name, sprite.right + 8 * u, mid(CardText.Row), end - sprite.right - 8 * u, CardText.Row, pen.pal.text)
        rows += CardRect(pen.left, y, pen.right - pen.left, h)
        pen.rule(y + h)
        y += minOf(30 * u, h + CardSpec.LINE)
    }
    pen.footer(week.source)
    return WeekLayout(rows, pen.ops.toList())
}

/** The picture as a bitmap in the light or [dark] theme; see [app.pokihelp.feature.teams.share.renderCard]. */
suspend fun renderMetaWeekCard(context: Context, week: MetaWeek, dark: Boolean): Bitmap =
    renderCard(context, week.entries.map { CardSprite(it.spriteId) }) { measure -> metaWeekLayout(week, dark, measure) }
