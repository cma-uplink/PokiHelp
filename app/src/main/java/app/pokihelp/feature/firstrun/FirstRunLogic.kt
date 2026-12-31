package app.pokihelp.feature.firstrun

import app.pokihelp.core.data.FirstRunAnswers
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.LiveMovers
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.domain.displayName
import kotlin.math.roundToInt
import app.pokihelp.core.data.Preferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Where the first-run flow stands: the format, a Pokémon to build around, light or dark, the Default or Pro view, one page for sounds,
 * notifications and pictures, the finished team, then the app itself. The Pokémon comes early so its team is built behind the other questions.
 */
enum class FirstRunStep { FORMAT, PICK, LOOK, VIEW, EXTRAS, TEAM, DONE }

/** How many questions there are: the step squares. The team at the end is an answer, not a question. */
val FIRST_RUN_QUESTIONS = FirstRunStep.TEAM.ordinal

/**
 * Killed after an answer: the next launch resumes at the next question. A finished flow is done even without
 * the newer keys: that user finished first run before those steps existed.
 */
fun firstRunStep(a: FirstRunAnswers): FirstRunStep = when {
    !a.format -> FirstRunStep.FORMAT
    a.done -> FirstRunStep.DONE
    !a.pick -> FirstRunStep.PICK
    !a.look -> FirstRunStep.LOOK
    !a.view -> FirstRunStep.VIEW
    !a.extras -> FirstRunStep.EXTRAS
    a.team -> FirstRunStep.TEAM
    else -> FirstRunStep.DONE
}

/**
 * The step as the answers in [prefs] come in. A settings file that can't be read belongs to someone who used the app: no questions
 * then, as no answer could be saved and they would come back at every start. The damaged-data pop-up asks what to do instead.
 */
fun firstRunSteps(prefs: Preferences): Flow<FirstRunStep> = combine(prefs.unreadable, prefs.firstRunAnswers) { unreadable, answers ->
    if (unreadable) FirstRunStep.DONE else firstRunStep(answers)
}

/**
 * Launcher shortcuts act only once first run is done: until then the app sits under the first-run
 * overlay (and before the step is known, the NavHost has no graph yet). Null is "not loaded yet".
 */
fun shouldHandleExternalNav(step: FirstRunStep?): Boolean = step == FirstRunStep.DONE

/** A fresh Play or split-APK install can show update time a few ms after install time, so only a real gap counts. */
private const val UPGRADE_GAP_MS = 60_000L

/** An update over an older install: that user has used the app, so the first-run screens are skipped. */
fun isUpgrade(firstInstallTime: Long, lastUpdateTime: Long): Boolean = lastUpdateTime - firstInstallTime > UPGRADE_GAP_MS

/** Download size shown on the offer, in whole megabytes. */
// Measured 2026-12-23 on the emulator: a full Download now pass saved 1485 files, 17,784,504 bytes.
const val OFFLINE_PICTURES_APPROX_MB = 18

/** The step shown after [shown] is answered while [stored] is the first open one: the next step after going back, or null to follow [stored]. */
fun stepAfter(shown: FirstRunStep, stored: FirstRunStep): FirstRunStep? = FirstRunStep.entries[shown.ordinal + 1].takeIf { it < stored }

/** The step before [shown], or null on the first (system back then leaves the app). */
fun stepBefore(shown: FirstRunStep): FirstRunStep? = FirstRunStep.entries.getOrNull(shown.ordinal - 1)

/** A Pokémon on the detail question's two sample cards. [places]: moved up (or down, negative); null or 0 is not shown. */
data class DetailSample(val name: String, val id: String?, val types: List<String>, val stats: List<Int>, val item: String?, val rank: Int?, val places: Int?)

/** What the six base stats of a [DetailSample] are, in its order. */
internal val STAT_LABELS = listOf("HP", "Atk", "Def", "SpA", "SpD", "Spe")

/** The two Pokémon the first-run cards show. */
internal val SAMPLE_IDS = listOf("garchomp", "incineroar")

/** The detail question's rows from the app's own data: ranks and places only, as this page names no source. Empty until [data] is there. */
fun detailSamples(data: GameData?, shown: ShownUsage?, movers: LiveMovers?): List<DetailSample> {
    if (data == null) return emptyList()
    val format = shown?.format
    return SAMPLE_IDS.mapNotNull(data.speciesById::get).map { sp ->
        val mon = format?.pokemon?.firstOrNull { it.id == sp.id }
        val places = if (shown?.live == true) movers?.rows?.firstOrNull { it.mon.id == sp.id && it.places && it.kind != Mover.NEW }?.delta?.roundToInt() else mon?.prevRank?.let { it - mon.rank }
        val s = sp.baseStats
        DetailSample(displayName(sp), sp.id, sp.types, listOf(s.hp, s.atk, s.def, s.spa, s.spd, s.spe), mon?.items?.maxByOrNull { it.p }?.let { data.itemsById[it.id]?.name }, mon?.rank, places)
    }
}
