package app.pokihelp.core.designsystem

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.toSize

/** What a guide card points at: one name for each control, so a card can never light another one. */
enum class TourSpot {
    // The app's bars and Home
    HomeTab, DexTab, CalcTab, TeamsTab, MetaTab, Search, Help, Settings, AllTools,

    // Teams and the builder
    NewTeam, BuildButton,
    BuilderSearch, BuilderLimits, BuilderSteps, BuilderSix, BuilderMain, BuilderLocks, BuilderEditSet, BuilderJob, BuilderSpeed, BuilderStops,
    BuilderBest, BuilderWhy, BuilderNotForMe, BuilderAlso, BuilderOwn, BuilderVerdict, BuilderGaps, BuilderNext, BuilderFinish,
    FinishedTeams, FinishedGrade, FinishedWhy,

    // A team and its slot editor
    AddFirst, TeamSix, TeamTabs, TeamGrade, TeamChecks, TeamImprove, TeamDefense, TeamOffense, TeamThreats, TeamSpeed, TeamDamage,
    SlotHead, SlotAbility, SlotItem, SlotNature, SlotMoves, SlotPoints, SlotTune, NatureTable,

    // The type chart, the Dex, a Pokémon and Meta
    TypePicker, TypeDouble, TypeHalf, TypeZero,
    DexTabs, DexSearch, DexFilters, PokemonTypes, PokemonForms, PokemonTabs, PokemonStats, PokemonSpread, PokemonAbility, PokemonUsage, PokemonMatchups,
    MetaUsage, MetaTiers, MetaTeams,

    // Calc: put these on the page's parts with Modifier.tourSpot. Until then the cards of CalcLesson stand centred.
    CalcAttacker, CalcMove, CalcDefender, CalcResult, CalcReverse,
}

/**
 * Where each [TourSpot] is on screen right now, in root coordinates, so the guide can cut it out of its scrim and put its card
 * beside it. Targets add themselves with [tourSpot] while they are laid out and leave when they leave the composition.
 */
@OptIn(ExperimentalFoundationApi::class)
object TourSpots {
    private class Target(val spot: TourSpot, val bounds: Rect, val size: Size, val requester: BringIntoViewRequester, val cover: TourCover?) {
        /** What a pinned header leaves of it. */
        val seen: Rect get() = cover?.let { bounds.copy(top = maxOf(bounds.top, it.bottom)) } ?: bounds
    }

    private val spots = mutableStateMapOf<Any, Target>()

    /** True while a lesson runs, so the shell can hide the app underneath from TalkBack. */
    var showing by mutableStateOf(false)

    /** The spot a card points at now, so a nav key can show its lit picture; null without one. */
    var lit by mutableStateOf<TourSpot?>(null)

    /** The spot the next card needs, while it is looked for: a lazy list scrolls to it ([RevealTourSpots]). */
    var wanted by mutableStateOf<TourSpot?>(null)

    /** The visible bounds of [spot] in root coordinates, or null when no target of it is on screen. */
    fun boundsOf(spot: TourSpot): Rect? = spots.values.firstOrNull { it.spot == spot && it.bounds.width > 0f && it.seen.height > 0f }?.seen

    /** Whether the page has [spot] at all, on screen or scrolled out of sight. */
    fun has(spot: TourSpot): Boolean = spots.values.any { it.spot == spot && it.size.height > 0f }

    /** Scrolls [spot] into view with [room] px free under it, for the card. */
    suspend fun bringIntoView(spot: TourSpot, room: Float) {
        val t = spots.values.firstOrNull { it.spot == spot && it.size.height > 0f } ?: return
        val top = -(t.cover?.height ?: (room / 16))
        t.requester.bringIntoView(Rect(0f, top, t.size.width, 1f)) // one taller than the page starts at its own top
        t.requester.bringIntoView(Rect(0f, top, t.size.width, t.size.height + room))
    }

    internal fun put(token: Any, spot: TourSpot, bounds: Rect, size: Size, requester: BringIntoViewRequester, cover: TourCover? = null) {
        val old = spots[token]
        if (old == null || old.spot != spot || old.bounds != bounds || old.size != size) spots[token] = Target(spot, bounds, size, requester, cover)
    }

    internal fun drop(token: Any) { spots.remove(token) }
}

/** A header that comes to lie over the top of a page's list: the room it takes there, and where it ends right now (root px, 0 while it is away). */
class TourCover {
    var height by mutableStateOf(0f)
    var bottom by mutableStateOf(0f)
}

/** The header that can lie over the [tourSpot]s below; null: none. */
val LocalTourCover = staticCompositionLocalOf<TourCover?> { null }

/** Marks this element as the target of [spot] for the guide (null: no target, nothing added). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.tourSpot(spot: TourSpot?): Modifier {
    if (spot == null) return this
    val token = remember { Any() }
    val requester = remember { BringIntoViewRequester() }
    val cover = LocalTourCover.current
    DisposableEffect(token, spot) { onDispose { TourSpots.drop(token) } }
    // boundsInRoot is clipped by every parent, so a target scrolled out of sight has no area.
    return this.bringIntoViewRequester(requester).onGloballyPositioned { TourSpots.put(token, spot, it.boundsInRoot(), it.size.toSize(), requester, cover) }
}

/** A lazy list only has the items near the screen: when the guide wants one of [spots] that is not there, [list] scrolls on until it is. */
@Composable
fun RevealTourSpots(list: LazyListState, vararg spots: TourSpot) {
    val wanted = TourSpots.wanted?.takeIf { it in spots } ?: return
    LaunchedEffect(wanted, list) {
        for (i in 0 until list.layoutInfo.totalItemsCount) {
            if (TourSpots.has(wanted)) break
            list.scrollToItem(i)
            withFrameNanos {}
        }
    }
}
