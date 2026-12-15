package app.pokihelp.core.data.meta

import app.pokihelp.core.data.TeamSlot

/** Small hand-made meta files for the tests. */
object MetaFixtures {
    fun mon(
        id: String, rank: Int, usage: Double, prevUsage: Double? = usage, base: String? = null,
        items: List<Share> = emptyList(), abilities: List<Share> = emptyList(), moves: List<Share> = emptyList(),
        spreads: List<SpreadShare> = emptyList(),
    ) = UsageMon(id, rank, usage, prevUsage = prevUsage, base = base, abilities = abilities, items = items, moves = moves, spreads = spreads, teammates = emptyList())

    fun format(vararg mons: UsageMon) = UsageFormat("gen9championsvgc2026regmd", "Reg M-D", "2026-11", 1630, 1000, listOf("2026-11"), pokemon = mons.toList())

    fun usageFile(label: String = "Smogon", version: Long = 1, doubles: UsageFormat? = format(mon("garchomp", 1, 0.3)), singles: UsageFormat? = null) =
        UsageFile(1, version, "", label, "Smogon / Pokémon Showdown usage stats", "https://www.smogon.com/stats/2026-11/", doubles, singles)

    fun regulationFile(version: Long = 1) = RegulationFile(
        1, version, "", "Pokémon Showdown formats", "https://pokemonshowdown.com/",
        listOf(
            Regulation("regma", "Reg M-A", end = "2026-06-17", legal = LegalIds(listOf("garchomp"), listOf("lifeorb"))),
            Regulation("regmb", "Reg M-B", "2026-06-17", added = LegalIds(listOf("sneasler")), removed = LegalIds(), legal = LegalIds(listOf("garchomp", "sneasler"), listOf("lifeorb"))),
        ),
    )

    fun effectFile(version: Long = 1) = EffectFile(
        1, version, "", "Pokémon Showdown battle code (Champions)", "https://pokemonshowdown.com/",
        listOf(BattleEffect("brn", EffectKind.STATUS, "Burn", "Loses HP each turn.", causes = EffectLinks(moves = listOf("willowisp")))),
    )

    fun team(placing: Int, vararg species: String) = TourTeam(placing, 5, 1, 0, species.map { TeamSlot(speciesId = it) })

    fun tournament(id: String, players: Int, date: String = "2026-12-01", teams: List<TourTeam>) =
        Tournament(id, "Cup $id", date, players, "https://play.limitlesstcg.com/tournament/$id/standings", "Reg M-D", 3, teams)

    /** A made-up team list entry: six team species ids and a record. */
    data class Row(val six: List<String>, val wins: Int, val losses: Int, val ties: Int = 0)

    fun teamListFile(rows: List<Row>, regulation: String = "Reg M-D", version: Long = 1): TeamListFile {
        val species = rows.flatMap { it.six }.distinct().sorted()
        val teams = rows.map { r -> r.six.map(species::indexOf).sorted() + listOf(r.wins, r.losses, r.ties) }
        return TeamListFile(1, version, "", "Limitless", "Limitless tournament results", "https://play.limitlesstcg.com/tournaments/completed?game=VGC",
            regulation, species, listOf(TeamListEvent("2026-12-14", maxOf(rows.size, 16), teams)))
    }

    fun tournamentFile(label: String = "Limitless", version: Long = 1, tournaments: List<Tournament> = listOf(tournament("a", 64, teams = listOf(team(1, "garchomp"))))) =
        TournamentFile(1, version, "", label, "Limitless tournament results", "https://play.limitlesstcg.com/tournaments/completed?game=VGC", "Reg M-D", tournaments)
}
