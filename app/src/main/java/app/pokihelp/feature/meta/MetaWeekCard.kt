package app.pokihelp.feature.meta

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.deltaText
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.pro.trendText
import app.pokihelp.feature.teams.share.CardMeasure
import app.pokihelp.feature.teams.share.CardOp
import app.pokihelp.feature.teams.share.CardPage
import app.pokihelp.feature.teams.share.CardPen
import app.pokihelp.feature.teams.share.CardRect
import app.pokihelp.feature.teams.share.CardSprite
import app.pokihelp.feature.teams.share.CardText
import app.pokihelp.feature.teams.share.renderCard

/** Wisp idea 15, the weekly meta card: Movers' "Share this week" draws this in the app's own card style. */
const val SHARE_THIS_WEEK = "Share this week"
/** Smogon's numbers are monthly: its card and button say month. */
const val META_MONTH_TITLE = "Meta this month"
const val SHARE_THIS_MONTH = "Share this month"
const val META_WEEK_TITLE = "Meta this week"
const val WEEK_RISING = "Rising"
const val WEEK_FALLING = "Falling"
const val WEEK_NEW = "New"
const val WEEK_RISERS = 5
const val WEEK_FALLERS = 5
const val WEEK_NEW_MAX = 3

/** The site's name as text ("championsbattledata.com"): a picture can't hold a link, so the card names it. */
val BATTLE_DATA_HOST: String = BATTLE_DATA_SITE.removePrefix("https://").removePrefix("http://").trimEnd('/')

/**
 * One Pokémon on the card. [value]: its rank ("#4") for live data, which has ranks only, or its share ("12.3%") for Smogon's
 * months; [change]: "▲ 6" (live places), "▲ +3.1" (Smogon share points) or "New".
 */
data class WeekEntry(val name: String, val spriteId: String, val type: String, val value: String, val change: String, val kind: Mover)

data class WeekSection(val title: String, val kind: Mover, val entries: List<WeekEntry>)

/** The card: [sub] the format and dates under the title, [sections] only those with entries, [source] the credit lines. */
data class MetaWeek(val sub: String, val sections: List<WeekSection>, val source: List<String>, val live: Boolean) {
    /** In drawing order: a sprite op's index points here. */
    val entries: List<WeekEntry> get() = sections.flatMap { it.entries }
    val title: String get() = if (live) META_WEEK_TITLE else META_MONTH_TITLE
    val shareLabel: String get() = if (live) SHARE_THIS_WEEK else SHARE_THIS_MONTH
}

/** Rising (top [WEEK_RISERS]), Falling (top [WEEK_FALLERS]) and New (up to [WEEK_NEW_MAX]); an empty one is left out. */
internal fun weekSections(m: MoverSections, live: Boolean): List<WeekSection> {
    fun entry(r: UsageRow): WeekEntry {
        val mover = r.mover
        val kind = mover?.kind ?: Mover.NEW
        val change = when {
            mover == null || kind == Mover.NEW -> WEEK_NEW
            live -> trendText(kind, mover.delta, places = true)
            else -> deltaText(mover.delta * 100)
        }
        // Live data has ranks only: never a share there.
        val value = if (live || r.rankOnly) "#${r.mon.rank}" else percentText(r.mon.usage)
        return WeekEntry(r.name, r.species.spriteId, r.species.types.first(), value, change, kind)
    }
    return listOf(
        WeekSection(WEEK_RISING, Mover.RISING, m.rising.take(WEEK_RISERS).map(::entry)),
        WeekSection(WEEK_FALLING, Mover.FALLING, m.falling.take(WEEK_FALLERS).map(::entry)),
        WeekSection(WEEK_NEW, Mover.NEW, m.new.take(WEEK_NEW_MAX).map(::entry)),
    ).filter { it.entries.isNotEmpty() }
}

/** "15 Dec – 22 Dec 2026" (one year said once), "Oct – Nov 2026", or both in full across a new year. */
internal fun weekRange(from: String, to: String): String {
    val a = from.substringBeforeLast(' ')
    return if (from.substringAfterLast(' ') == to.substringAfterLast(' ') && a != from) "$a – $to" else "$from – $to"
}

private fun formatWord(doubles: Boolean) = if (doubles) "Doubles" else "Singles"

/**
 * Live movers: places moved on the ladder since [LiveMoverState.since]. The credit their API rules ask for, word for word, then
 * the site's name and the day the ranks were built. Null when nothing moved.
 */
fun liveMetaWeek(m: LiveMoverState, doubles: Boolean): MetaWeek? {
    val sections = weekSections(m.sections, live = true).ifEmpty { return null }
    return MetaWeek(
        "${formatWord(doubles)} · ${weekRange(dateText(m.since), dateText(m.updated))}", sections,
        listOf(BATTLE_DATA_CREDIT, "$BATTLE_DATA_HOST · updated ${dateText(m.updated)}"), live = true,
    )
}

/** Smogon's months: shares may show. The source line names the month, and the ladder note says where the numbers come from. Null when nothing moved. */
fun smogonMetaWeek(m: MoverSections, label: String, f: UsageFormat, doubles: Boolean): MetaWeek? {
    val sections = weekSections(m, live = false).ifEmpty { return null }
    val prev = f.months.dropLast(1).lastOrNull()
    val range = if (prev != null) weekRange(monthText(prev), monthText(f.month)) else monthText(f.month)
    return MetaWeek("${formatWord(doubles)} · $range", sections, listOf(shortSourceText(label, f), LADDER_NOTE), live = false)
}

/** What Movers shows, as a card: live movers when the tab shows them, else Smogon's. Null when there is nothing to share. */
fun metaWeekOf(s: MetaState): MetaWeek? {
    s.liveMovers?.let { return liveMetaWeek(it, s.doubles) }
    val f = s.format ?: return null
    val file = s.file ?: return null
    return smogonMetaWeek(s.movers, file.label, f, s.doubles)
}

/** Card geometry beyond [app.pokihelp.feature.teams.share.CardSpec]: a 96 px sprite (gen5 at 1x) a row. */
object WeekSpec {
    const val SPRITE = 96
    const val ROW_GAP = 12
    const val SOURCE_LINES = 3
}

/** The drawn card, with where each section panel and each row went (for the tests). */
data class WeekLayout(override val width: Int, override val height: Int, override val ops: List<CardOp>, val panels: List<CardRect>, val rows: List<CardRect>) : CardPage

/**
 * Header ("Meta this week", the format and dates), then the sections two to a row like the team card's panels (a lone one sits in
 * the middle), each row a sprite, the name (one line: shrinks to the label face, then "…"), its rank or share under it and the
 * change at the end; then the source lines in full and the "Made with" footer.
 */
fun metaWeekLayout(week: MetaWeek, dark: Boolean, measure: CardMeasure): WeekLayout {
    val pen = CardPen(dark, measure)
    val s = pen.s
    val ws = WeekSpec
    val header = pen.header(week.title, week.sub)
    var y = header.bottom + s.SHADOW + s.GAP
    val inset = s.BORDER + s.PAD
    val nameLh = CardText.Name.lineHeight
    val lh = CardText.Label.lineHeight
    val panels = mutableListOf<CardRect>()
    val rows = mutableListOf<CardRect>()
    var member = 0
    fun height(sec: WeekSection) = 2 * inset + nameLh + 8 + sec.entries.size * ws.SPRITE + (sec.entries.size - 1) * ws.ROW_GAP
    for (pair in week.sections.chunked(s.COLUMNS)) {
        val h = pair.maxOf(::height)
        pair.forEachIndexed { col, sec ->
            val x = if (pair.size == 1) (s.WIDTH - s.COLUMN) / 2 else s.MARGIN + col * (s.COLUMN + s.GAP)
            val box = CardRect(x, y, s.COLUMN, h)
            pen.panel(box, pen.cardFill)
            panels += box
            val ix = x + inset
            val iw = s.COLUMN - 2 * inset
            val tint = when (sec.kind) { Mover.RISING -> pen.rise; Mover.FALLING -> pen.pal.down; Mover.NEW -> pen.pal.text }
            pen.text(sec.title, ix, y + inset, CardText.Name, tint)
            var ry = y + inset + nameLh + 8
            for (e in sec.entries) {
                val sprite = CardRect(ix, ry, ws.SPRITE, ws.SPRITE)
                pen.sprite(sprite, member++, e.type)
                val changeTint: Color = when (e.kind) { Mover.RISING -> pen.rise; Mover.FALLING -> pen.pal.down; Mover.NEW -> pen.pal.text }
                val changeW = pen.cw(e.change, CardText.Name)
                pen.text(e.change, ix + iw - changeW, ry + (ws.SPRITE - nameLh) / 2, CardText.Name, changeTint)
                val tx = sprite.right + s.PAD
                val room = ix + iw - changeW - s.PAD - tx
                val top = ry + (ws.SPRITE - nameLh - lh) / 2
                pen.oneLine(e.name, tx, top, room, pen.pal.text)
                pen.oneLine(e.value, tx, top + nameLh, room, pen.pal.muted, big = CardText.Label)
                rows += CardRect(ix, ry, iw, ws.SPRITE)
                ry += ws.SPRITE + ws.ROW_GAP
            }
        }
        y += h + s.SHADOW + s.GAP
    }
    // The source in full: wrapped, never cut, so the live credit always reads word for word.
    val textW = s.WIDTH - 2 * s.MARGIN
    week.source.forEachIndexed { i, line ->
        for (t in pen.labelLines(line, textW, ws.SOURCE_LINES)) { pen.text(t, s.MARGIN, y, CardText.Label, if (i == 0) pen.pal.text else pen.pal.muted); y += lh }
    }
    val page = pen.finish(y + s.GAP)
    return WeekLayout(page.width, page.height, page.ops, panels, rows)
}

/** The card as a bitmap in the light or [dark] theme; see [app.pokihelp.feature.teams.share.renderCard]. */
suspend fun renderMetaWeekCard(context: Context, week: MetaWeek, dark: Boolean): Bitmap =
    renderCard(context, week.entries.map { CardSprite(it.spriteId) }) { measure -> metaWeekLayout(week, dark, measure) }
