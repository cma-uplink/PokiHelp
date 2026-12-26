package app.pokihelp.feature.battle

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.feature.teams.share.decodeTeamCode
import app.pokihelp.feature.teams.readShowdownTeam
import app.pokihelp.feature.teams.slotWithSpecies
import app.pokihelp.feature.teams.teamRoster

/** Said when the copied text names none of their Pokémon (wave 2, item 3). */
const val PASTE_NOTHING = "Copy their team first: Showdown text, a team code, or their names"

/** Showdown set lines: a text with one of these is a team export, not a list of names. */
private val SET_LINE = Regex("^(Ability:|EVs:|IVs:|Tera Type:|Level:|- |[A-Za-z]+ Nature)", RegexOption.IGNORE_CASE)

/** Separators in a list of names: new lines, commas, slashes, bars, semicolons, tabs and " vs "-style dots. */
private val NAME_SPLIT = Regex("[\\n\\r,/|;\\t•·]+")

/**
 * Their team from copied text: a team code, Showdown text (with its sets), or a plain list of names ("Incineroar / Rillaboom /
 * Urshifu-Rapid-Strike"). At most six, one per Pokédex number (Species Clause); a Mega form comes in as its base holding the
 * stone. Empty when nothing in it is a Pokémon in the data. A team code or Showdown text keeps its sets, so the plan reads their
 * real moves and abilities.
 */
fun theirTeamFromText(text: String, data: GameData): List<TeamSlot> {
    val raw = text.trim()
    if (raw.isEmpty()) return emptyList()
    // A team code (anything else comes back from the decoder as it is).
    decodeTeamCode(raw)?.takeIf { it != raw }?.let { text -> readShowdownTeam(text, data)?.let { return clause(it.slots, data) } }
    if (raw.lines().any { SET_LINE.containsMatchIn(it.trim()) }) readShowdownTeam(raw, data)?.let { return clause(it.slots, data) }
    // The planner's own roster (what its picker offers), plus Mega forms, which come in as their base.
    val byKey = HashMap<String, Species>()
    (teamRoster(data) + data.species.filter { it.isMega }).forEach { s ->
        byKey.putIfAbsent(s.id, s)
        byKey.putIfAbsent(normalizeForSearch(s.name), s)
        byKey.putIfAbsent(normalizeForSearch(displayName(s)), s)
    }
    val slots = raw.split(NAME_SPLIT).mapNotNull { token ->
        val name = token.substringBefore(" @ ").replace("(M)", "").replace("(F)", "").trim()
        // "Nickname (Species)" keeps the species.
        val who = if (name.endsWith(")") && "(" in name) name.substringAfterLast("(").removeSuffix(")") else name
        val sp = byKey[normalizeForSearch(who)] ?: return@mapNotNull null
        if (sp.isMega) {
            val base = sp.battleOnly?.let { byKey[normalizeForSearch(it)] } ?: return@mapNotNull null
            slotWithSpecies(TeamSlot(), base).copy(item = sp.megaItem)
        } else slotWithSpecies(TeamSlot(), sp)
    }
    return clause(slots, data)
}

/** The first of each Pokédex number, at most six. */
private fun clause(slots: List<TeamSlot>, data: GameData): List<TeamSlot> {
    val seen = HashSet<Int>()
    return slots.filter { s -> s.speciesId?.let(data.speciesById::get)?.let { seen.add(it.num) } == true }.take(TEAM_SIZE)
}
