package app.pokihelp.feature.meta

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.feature.teams.share.CardMeasure
import app.pokihelp.feature.teams.share.CardOp
import app.pokihelp.feature.teams.share.CardPage
import app.pokihelp.feature.teams.share.CardPen
import app.pokihelp.feature.teams.share.CardRect
import app.pokihelp.feature.teams.share.CardShareSheet
import app.pokihelp.feature.teams.share.CardSpec
import app.pokihelp.feature.teams.share.CardSprite
import app.pokihelp.feature.teams.share.CardText
import app.pokihelp.feature.teams.share.renderCard

/** One sprite on the tiers picture. */
data class TierCardMember(val spriteId: String, val type: String)

/** One tier on the picture: its letter, the sprites shown and how many more were left off ([TIER_CARD_D_MAX]). */
data class TierCardTier(val name: String, val members: List<TierCardMember>, val more: Int = 0)

/** What the tiers picture shows: [subLine] under the title, [source] the foot's source line (the live credit, or the battles). */
data class TierCardInput(val subLine: String, val tiers: List<TierCardTier>, val source: String, val dark: Boolean) {
    /** Every sprite in drawing order; [CardOp.Sprite.member] indexes this list. */
    val members: List<TierCardMember> get() = tiers.flatMap { it.members }
}

/** The rest of a long list stays in the app: the picture shows this many of tier D, then "+N more". */
const val TIER_CARD_D_MAX = 14
const val TIER_CARD_TITLE = "Tier list"

fun tierCardInput(tiers: List<Tier>, subLine: String, source: String, dark: Boolean): TierCardInput = TierCardInput(
    subLine,
    tiers.map { t ->
        val shown = if (t.name == TIER_NAMES.last()) t.rows.take(TIER_CARD_D_MAX) else t.rows
        TierCardTier(t.name, shown.map { TierCardMember(it.species.spriteId, it.species.types.first()) }, t.rows.size - shown.size)
    },
    source, dark,
)

/** "+12 more". */
fun moreText(n: Int): String = "+$n more"

/** The picture's sub-line: "Doubles · Smogon · M-C · Nov 2026", or "Doubles · updated 22 Dec 2026" for live ranks. */
fun tierCardSubLine(s: MetaState): String {
    val format = if (s.doubles) "Doubles" else "Singles"
    s.live?.let { return "$format · updated ${dateText(it.updated)}" }
    val f = s.format ?: return format
    return "$format · ${shortSourceText(s.file?.label.orEmpty().ifEmpty { "Smogon" }, f)}"
}

/** The picture's source line: the live credit with the site, as their API rules ask, else "From N battles · <month>". */
fun tierCardSource(s: MetaState): String =
    if (s.live != null) "$BATTLE_DATA_CREDIT · championsbattledata.com" else s.format?.let(::battlesLine) ?: s.file?.label.orEmpty()

/** A laid-out tiers picture: [rows] are the tiers' rows and [sprites] the frames (for tests). */
data class TierCardLayout(val rows: List<CardRect>, val sprites: List<CardRect>, override val ops: List<CardOp>) : CardPage

/**
 * The tier list (V7b): the grade tile, then the sprites, up to seven to a line. A list too long for the page at that size gets sprites of
 * 24 dp, ten to a line, then less room between the tiers, and one that is still too long shows fewer of each tier, with "+N more" for the rest.
 */
fun tierCardLayout(input: TierCardInput, measure: CardMeasure): TierCardLayout {
    fun draw(side: Int, cap: Int, gap: Int): Pair<TierCardLayout, Boolean> {
        val pen = CardPen(input.dark, measure)
        val u = CardSpec.U
        val notes = listOfNotNull(input.source.takeIf { it.isNotBlank() })
        var y = pen.header(TIER_CARD_TITLE, input.subLine) + 8 * u
        val x = pen.left + CardPen.GRADE + 10 * u
        val step = side + 4 * u
        val perLine = (pen.right - x + 4 * u) / step
        val rows = mutableListOf<CardRect>()
        val sprites = mutableListOf<CardRect>()
        var member = 0
        for (whole in input.tiers) {
            val t = TierCardTier(whole.name, whole.members.take(cap), whole.more + (whole.members.size - cap).coerceAtLeast(0))
            val moreW = if (t.more > 0) pen.w(moreText(t.more), CardText.Cap) else 0
            val last = (t.members.size - 1) / perLine
            // "+N more" stands after the last sprite, or under them when that line is full.
            val lastX = x + (t.members.size - last * perLine) * step
            val moreBelow = t.more > 0 && lastX + moreW > pen.right
            val grid = (last + 1) * step - 4 * u + if (moreBelow) CardText.Cap.lineHeight else 0
            val h = maxOf(CardPen.GRADE, grid)
            val top = y + gap * u
            pen.grade(t.name, tierTone(t.name), pen.left, top + (h - CardPen.GRADE) / 2)
            val gridTop = top + (h - grid) / 2
            t.members.forEachIndexed { i, m ->
                val r = CardRect(x + i % perLine * step, gridTop + i / perLine * step, side, side)
                pen.sprite(r, member + i, m.type)
                sprites += r
            }
            member += whole.members.size
            if (t.more > 0) pen.text(moreText(t.more), if (moreBelow) x else lastX, if (moreBelow) gridTop + (last + 1) * step - 4 * u else gridTop + last * step + (side - CardText.Cap.lineHeight) / 2, CardText.Cap, pen.pal.muted)
            y = top + h + gap * u
            pen.rule(y)
            y += CardSpec.LINE
            rows += CardRect(pen.left, top, pen.right - pen.left, h)
        }
        pen.footer(notes)
        return TierCardLayout(rows, sprites, pen.ops.toList()) to (y <= CardSpec.HEIGHT - CardSpec.EDGE - pen.footerHeight(notes))
    }
    val tries = sequenceOf(Triple(32, Int.MAX_VALUE, 6), Triple(24, Int.MAX_VALUE, 6)) + (listOf(Int.MAX_VALUE) + (30 downTo 5 step 5)).map { Triple(24, it, 3) }
    val drawn = tries.map { (side, cap, gap) -> draw(side * CardSpec.U, cap, gap) }
    return (drawn.firstOrNull { it.second } ?: drawn.last()).first
}

/** The tiers picture as a bitmap; see [renderCard]. */
suspend fun renderTierCard(context: Context, input: TierCardInput): Bitmap =
    renderCard(context, input.members.map { CardSprite(it.spriteId) }) { measure -> tierCardLayout(input, measure) }

/** "Share tiers": the picture's preview, in the app's theme. */
@Composable
internal fun TierShareSheet(s: MetaState, tiers: List<Tier>, onMessage: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    CardShareSheet(
        "$TIER_CARD_TITLE picture: " + tiers.joinToString("; ") { t -> "${t.name}: " + t.rows.joinToString(", ") { it.name } }, listOf(s, tiers),
        { dark -> renderTierCard(context, tierCardInput(tiers, tierCardSubLine(s), tierCardSource(s), dark)) },
        TIER_CARD_TITLE, "Share tiers picture", "tier-card.png", onMessage, onDismiss,
    )
}
