package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.builder.BuilderStyle

/**
 * The styles the builder may offer: only those this data, this format and the "Don't suggest" list leave the Pokémon for. [main]: the main
 * Pokémon, a species or Mega form id; null for none. Tailwind with Trick Room, and Perish Song, are Doubles plans (two fours of six, a
 * partner that covers the singer), so Singles never gets them. Perish Song needs a legal singer and a Pokémon that keeps both foes in
 * ([TRAP_ABILITIES]): a trapping move holds one of two, which is no plan to build a team on. That Pokémon is a Mega, so another Mega
 * as the main Pokémon rules the style out.
 */
fun buildableStyles(brain: DefaultTeamBrain, main: String?): List<BuilderStyle> {
    val data = brain.data
    val bans = brain.bans
    val pool = brain.roster.filter { it.id !in bans.pokemon || it.id == main }
    fun learns(move: String) = move in data.movesById && move !in bans.moves && pool.any { move in it.learnset }
    val trickRoom = learns("trickroom")
    val tailwind = learns("tailwind")
    val weather = FIELD_SETTER_ABILITIES.filterValues { it.weather }.keys
        .let { set -> pool.any { s -> listOf(s.abilities.slot0, s.abilities.slot1, s.abilities.hidden).any { it in set } } }
    fun perish(): Boolean {
        val mainForm = main?.let(data.speciesById::get)
        val ids = pool.mapTo(HashSet()) { it.id }
        val holders = data.species.filter { s ->
            s.abilities.slot0 in TRAP_ABILITIES && !s.isUpcoming && (s.id in ids || s.isMega && s.baseSpecies in ids && s.megaItem != null &&
                s.megaItem in data.itemsById && s.megaItem !in data.notInChampionsItems && s.megaItem !in bans.items)
        }
        return learns(PERISH_SONG) && holders.any { h -> mainForm == null || !mainForm.isMega || !h.isMega || h.id == mainForm.id }
    }
    return BuilderStyle.entries.filter { style ->
        when (style) {
            BuilderStyle.ANY, BuilderStyle.HYPER_OFFENSE, BuilderStyle.BALANCE -> true
            BuilderStyle.TRICK_ROOM -> trickRoom
            BuilderStyle.TAILWIND -> tailwind
            BuilderStyle.BOTH -> brain.doubles && trickRoom && tailwind
            BuilderStyle.WEATHER -> weather
            BuilderStyle.PERISH_SONG -> brain.doubles && perish()
        }
    }
}
