package app.pokihelp.feature.backup

import app.pokihelp.core.data.BlocksStore
import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.SettingsDamage
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.feature.ranked.SeasonStore
import app.pokihelp.feature.teams.inWords
import kotlinx.coroutines.flow.first
import app.pokihelp.feature.teams.BackupRead
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** The parts of the user's data that can be damaged, in the order they are named. */
enum class DamagedPart(val words: String) {
    Teams("teams"), Matches("matches"), MyPokemon("My Pokémon"), Seasons("seasons"), Blocks("the Don't suggest list"), SavedCalcs("saved calcs"), Settings("settings")
}

/** "Teams and matches could not be read." */
fun damageText(parts: List<DamagedPart>): String = inWords(parts.map { it.words }).replaceFirstChar { it.uppercase() } + " could not be read."

/** For "This removes your …": the damaged parts, without a second article. */
fun startFreshWords(parts: List<DamagedPart>): String = inWords(parts.map { if (it == DamagedPart.Settings) "settings, favorites and saved calcs" else it.words.removePrefix("the ") })

/** After a Start fresh that didn't work for [parts]; the others are empty now. */
internal fun notEmptiedText(parts: List<DamagedPart>): String = "Could not start fresh with ${inWords(parts.map { it.words })}. Nothing was changed there."

/** The end of every Start fresh question. */
internal const val COPY_KEPT = "A copy of the damaged file is kept. You can save it in Settings, Backup."

/** The parts this file can fill again. Saved calcs live in the settings file, so they fill either. */
internal fun BackupRead.Ok.parts(): Set<DamagedPart> = buildSet {
    if (teams.isNotEmpty()) add(DamagedPart.Teams)
    if (extras.matches.isNotEmpty()) add(DamagedPart.Matches)
    if (owned.isNotEmpty()) add(DamagedPart.MyPokemon)
    if (extras.seasons.isNotEmpty()) add(DamagedPart.Seasons)
    if (extras.blocks.isNotEmpty()) add(DamagedPart.Blocks)
    if (extras.savedCalcs.isNotEmpty()) { add(DamagedPart.SavedCalcs); add(DamagedPart.Settings) }
    if (extras.settings.isNotEmpty() || extras.favorites.isNotEmpty() || extras.shinySpecies.isNotEmpty()) add(DamagedPart.Settings)
}

/** The damaged files themselves: every copy kept aside in [dir], and of [live] (each part's file) those that can't be read now. */
class DamagedFiles(private val dir: File, private val live: Map<DamagedPart, File>) {
    fun find(damaged: List<DamagedPart>): List<File> =
        dir.listFiles { f -> f.name.endsWith(".copy") }.orEmpty().sortedBy { it.name } + damaged.mapNotNull { live[it] }.distinct().filter { it.isFile }
}

/** One zip of [files], byte for byte, for the user to keep or to have repaired. */
internal fun zipFiles(files: List<File>, out: OutputStream) = ZipOutputStream(out).use { zip ->
    files.forEach { f -> zip.putNextEntry(ZipEntry(f.name)); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry() }
}

/** Finds the stores that can't be read, and empties exactly those at the user's word; each keeps its damaged file aside (see StoreFile). */
class DamageCheck(
    private val teams: TeamsStore, private val matches: MatchLogStore, private val collection: CollectionStore, private val seasons: SeasonStore,
    private val blocks: BlocksStore, private val preferences: Preferences,
) {
    suspend fun find(): List<DamagedPart> {
        val settings = preferences.damage.first()
        return listOfNotNull(
            DamagedPart.Teams.takeIf { teams.teams.first().error },
            DamagedPart.Matches.takeIf { matches.state.first().error },
            DamagedPart.MyPokemon.takeIf { collection.state.first().error },
            DamagedPart.Seasons.takeIf { seasons.state.first().error },
            DamagedPart.Blocks.takeIf { blocks.state.first().error },
            DamagedPart.SavedCalcs.takeIf { settings == SettingsDamage.SAVED_CALCS },
            DamagedPart.Settings.takeIf { settings == SettingsDamage.WHOLE_FILE },
        )
    }

    /**
     * Empties [parts] and returns those that could not be emptied; these are unchanged. [refill]: a restore follows, so emptied
     * settings don't bring the first questions and the tour back.
     */
    suspend fun startFresh(parts: List<DamagedPart>, refill: Boolean = false): List<DamagedPart> = parts.filterNot { p ->
        when (p) {
            DamagedPart.Teams -> teams.startFresh()
            DamagedPart.Matches -> matches.startFresh()
            DamagedPart.MyPokemon -> collection.startFresh()
            DamagedPart.Seasons -> seasons.startFresh()
            DamagedPart.Blocks -> blocks.startFresh()
            DamagedPart.SavedCalcs -> preferences.startFresh()
            DamagedPart.Settings -> preferences.startFresh().also { if (it && refill) { preferences.markFirstRunDoneForUpgrade(); preferences.setTourSeen(true) } }
        }
    }
}
