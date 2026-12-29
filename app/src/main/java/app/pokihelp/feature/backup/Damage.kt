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

/** The parts of the user's data that can be damaged, in the order they are named. */
enum class DamagedPart(val words: String) {
    Teams("teams"), Matches("matches"), MyPokemon("My Pokémon"), Seasons("seasons"), Blocks("the Don't suggest list"), SavedCalcs("saved calcs"), Settings("settings")
}

/** "Teams and matches could not be read." */
fun damageText(parts: List<DamagedPart>): String = inWords(parts.map { it.words }).replaceFirstChar { it.uppercase() } + " could not be read."

/** For "This removes your …": the damaged parts, without a second article. */
fun startFreshWords(parts: List<DamagedPart>): String = inWords(parts.map { if (it == DamagedPart.Settings) "settings, favorites and saved calcs" else it.words.removePrefix("the ") })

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

    /** False when one of [parts] could not be emptied; that one is unchanged. */
    suspend fun startFresh(parts: List<DamagedPart>): Boolean = parts.map { p ->
        when (p) {
            DamagedPart.Teams -> teams.startFresh()
            DamagedPart.Matches -> matches.startFresh()
            DamagedPart.MyPokemon -> collection.startFresh()
            DamagedPart.Seasons -> seasons.startFresh()
            DamagedPart.Blocks -> blocks.startFresh()
            DamagedPart.SavedCalcs, DamagedPart.Settings -> preferences.startFresh()
        }
    }.all { it }
}
