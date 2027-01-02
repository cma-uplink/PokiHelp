package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.ParsedQuery
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.data.meta.brainMetaTeams
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.data.meta.usableMetaTeam
import org.junit.Assert.assertNull
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.parseQuery
import app.pokihelp.feature.teams.snorlaxSlot
import app.pokihelp.feature.teams.teamOf
import app.pokihelp.feature.teams.teamRoster
import app.pokihelp.feature.teams.weavileSlot
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PickerSortsTest {
    private val data = RealData.data
    private val roster = teamRoster(data)
    private val none = ParsedQuery("", emptyList())
    private val slots = teamOf(weavileSlot, snorlaxSlot).slots

    @Test fun speciesClauseLeavesOutEveryFormOnTheTeam() {
        val ids = pickable(roster, teamOf(TeamSlot("rotomwash"), weavileSlot).slots).map { it.id }
        assertFalse(ids.any { it.startsWith("rotom") })
        assertFalse("weavile" in ids)
        assertEquals(roster.size - roster.count { it.num == 479 } - 1, ids.size)
        assertEquals(roster, pickable(roster, teamOf().slots))
    }

    @Test fun anOrderNeverDropsAPokemon() {
        val rows = pickRows(roster, linkedMapOf("weavile" to PickNumber("2"), "garchomp" to PickNumber("1")), none, emptySet(), null)
        assertEquals(listOf("weavile", "garchomp"), rows.take(2).map { it.id })
        assertEquals(roster.filter { it.id !in setOf("weavile", "garchomp") }, rows.drop(2))
    }

    @Test fun filtersNarrowAndKeepTheOrder() {
        val order = linkedMapOf("whimsicott" to PickNumber("2"), "garchomp" to PickNumber("1"))
        fun ids(q: String = "", types: Set<String> = emptySet(), mine: Set<String>? = null) = pickRows(roster, order, parseQuery(q, data), types, mine).map { it.id }
        assertEquals(listOf("whimsicott", "garchomp"), ids(mine = setOf("garchomp", "whimsicott")))
        assertEquals("garchomp", ids(types = setOf("Dragon")).first())
        assertTrue(ids("move:fakeout").all { "fakeout" in data.speciesById.getValue(it).learnset })
        assertTrue("incineroar" in ids("ability:intimidate move:fakeout"))
        assertEquals(listOf("garchomp"), ids("garchmp")) // a typo still finds it
    }

    @Test fun fitsTeamRanksEveryoneItCanTakeWithAReason() {
        val brain = BrainFactory.create(BrainContext(data, true, listOf(OwnedEntry("incineroar")), emptyList()))
        val fits = fitNumbers(brain, slots.without(2), 2) {}
        assertEquals(pickable(roster, slots).map { it.id }.toSet(), fits.keys)
        // Spec 2026-12-24: up to three lines (two good, then a warning), where 0.18 kept two.
        assertTrue(fits.values.all { it.notes.size in 1..3 && it.notes.first().points >= 0 })
        // 0.18.0 B4: sorted by the points shown. Folded forms (2026-12-24) are hidden behind their row, so only shown rows count.
        val shown = fits.values.filter { it.foldedInto == null }.map { it.value.replace('−', '-').removePrefix("+").toDouble() }
        assertEquals(shown.sortedDescending(), shown)
        // The quick answer is part of the full one: the same points, lines and parts (it may fold fewer forms, having worked out fewer).
        fitNumbers(brain, slots.without(2), 2, limit = 5) {}.forEach { (id, n) -> val f = fits.getValue(id); assertEquals(Triple(f.value, f.notes, f.parts), Triple(n.value, n.notes, n.parts)) }
        // A swap is judged by the other five, so a full team gets an order too.
        assertFalse("snorlax" in fitNumbers(brain, slots.without(0), 0) {})
        assertTrue("weavile" in fitNumbers(brain, slots.without(0), 0) {})
        assertThrows(CancellationException::class.java) { fitNumbers(brain, slots.without(2), 2) { throw CancellationException("closed") } }
    }

    @Test fun teammatePairsBothDirections() {
        val map = mapOf("garchomp" to listOf("incineroar", "rillaboom"), "whimsicott" to listOf("garchomp"))
        assertEquals(listOf("incineroar"), teammatePairs("garchomp", listOf("incineroar", "kingambit"), map))
        // The candidate is listed by a team member, not the other way round.
        assertEquals(listOf("whimsicott"), teammatePairs("garchomp", listOf("whimsicott"), map))
        assertEquals(listOf("incineroar", "whimsicott"), teammatePairs("garchomp", listOf("incineroar", "whimsicott"), map))
        assertEquals(emptyList<String>(), teammatePairs("snorlax", listOf("incineroar"), map))
        assertEquals(emptyList<String>(), teammatePairs("garchomp", listOf("incineroar"), emptyMap()))
    }

    @Test fun noTeammatesDataMeansNoReasonAndNoBonus() {
        val brain = BrainFactory.create(BrainContext(data, true, listOf(OwnedEntry("incineroar")), emptyList()))
        val base = fitNumbers(brain, slots.without(2), 2) {}
        assertTrue(base.values.none { n -> n.notes.any { it.key.startsWith("mates") } })
        assertEquals(base, fitNumbers(brain, slots.without(2), 2, teammates = emptyMap()) {})
        // A candidate that shows only "Base stats" gets the reason (lowest priority) once the data names a pair.
        val plain = base.entries.first { (_, n) -> n.notes.first().key == "power" }.key
        val withData = fitNumbers(brain, slots.without(2), 2, teammates = mapOf(plain to listOf("weavile"))) {}.getValue(plain)
        assertTrue(withData.notes.any { it.key.startsWith("mates") && it.text.startsWith("Often teamed with ") })
        assertEquals(1, withData.notes.count { it.key.startsWith("mates") })
    }

    @Test fun aMetNeedSaysWhatThePokemonBrings() {
        fun mon(id: String, ability: String?, vararg moves: String) = memberFacts(data, TeamSlot(id, ability, moves = moves.toList()))!!
        val garchomp = mon("garchomp", "roughskin", "earthquake")
        val rillaboom = mon("rillaboom", "grassysurge", "woodhammer")
        val basculegion = mon("basculegion", "swiftswim", "wavecrash")
        val pelipper = mon("pelipper", "drizzle", "hurricane", "tailwind", "icywind")
        fun text(m: app.pokihelp.core.domain.brain.Member, key: String, vararg others: app.pokihelp.core.domain.brain.Member) =
            needMet(Reason(key, "grade text", 5.0), m, others.toList(), data)?.text
        assertEquals("Brings speed control: Tailwind", text(pelipper, "speed:none"))
        assertEquals("Immune to Ground, which hits 1 of yours", text(pelipper, "weak:Ground:1.0", mon("incineroar", "intimidate", "fakeout"), basculegion))
        assertEquals("Resists Grass, which hits 1 of yours", text(mon("incineroar", "intimidate", "fakeout"), "weak:Grass:1.0", basculegion, rillaboom))
        assertEquals("Sets rain for Basculegion-M", text(pelipper, "field:RAIN", basculegion, garchomp))
        assertNull(text(pelipper, "field:RAIN", garchomp)) // nobody else gains: not a reason
        assertEquals("Uses your rain", text(basculegion, "field:RAIN", pelipper))
        assertEquals("Icy Wind: your first spread move", text(pelipper, "spread:0"))
        assertEquals("Earthquake: your second spread move", text(garchomp, "spread:1"))
        assertEquals("New answer to Kingambit", text(garchomp, "threat:kingambit:0"))
        assertEquals("A second answer to Kingambit", text(garchomp, "threat:kingambit:1"))
        assertNull(text(garchomp, "protect:1/3"))
        // Spec 2026-12-24 wording: was "Weak to Ice, like 2 of yours"; now the count of weak members with it, of the team with it.
        assertEquals("Also weak to Ice (3 of 4)", costOf(mon("dragonite", "multiscale", "outrage"), listOf(garchomp, rillaboom, basculegion))?.text)
        assertNull(costOf(pelipper, listOf(garchomp, basculegion)))
    }

    @Test fun aThirdWeakMemberCostsAndA4xOneCostsMore() {
        fun mon(id: String, ability: String?, vararg moves: String) = memberFacts(data, TeamSlot(id, ability, moves = moves.toList()))!!
        val garchomp = mon("garchomp", "roughskin", "earthquake") // 4× Ice
        val rillaboom = mon("rillaboom", "grassysurge", "woodhammer") // 2× Ice
        val incineroar = mon("incineroar", "intimidate", "fakeout") // resists Ice
        val whimsicott = mon("whimsicott", "prankster", "tailwind") // 2× Ice
        val dragonite = mon("dragonite", "multiscale", "outrage") // 4× Ice
        val iceWeakTwice = listOf(garchomp, rillaboom, incineroar)
        // Not shared yet: the second weak member is the grade's business alone.
        assertEquals(0.0, sharedWeakCost(whimsicott, listOf(garchomp, incineroar)), 0.0)
        assertEquals(0.0, sharedWeakCost(incineroar, iceWeakTwice), 0.0)
        // The third costs, a 4× one twice as much: with all else equal it ranks lower.
        assertEquals(THIRD_WEAK_COST, sharedWeakCost(whimsicott, iceWeakTwice), 0.0)
        assertEquals(2 * THIRD_WEAK_COST, sharedWeakCost(dragonite, iceWeakTwice), 0.0)
        assertTrue(sharedWeakCost(dragonite, iceWeakTwice) > sharedWeakCost(whimsicott, iceWeakTwice))
        // In the picker every candidate that pays it says why, in words without its own name.
        val brain = BrainFactory.create(BrainContext(data, true, listOf(OwnedEntry("incineroar")), emptyList()))
        val team = teamOf(TeamSlot("garchomp", "roughskin", moves = listOf("earthquake")), TeamSlot("rillaboom", "grassysurge", moves = listOf("woodhammer"))).slots
        val others = team.mapNotNull { memberFacts(data, it) }
        val fill = brain.fillGaps(team, limit = Int.MAX_VALUE).let { it.owned + it.notOwned }.associateBy { it.candidate.speciesId }
        val fits = fitNumbers(brain, team.without(2), 2) {}
        var paid = 0
        fits.forEach { (id, n) ->
            val m = memberFacts(data, fill.getValue(id).candidate.slot)!!
            val pays = sharedWeakCost(m, others) > 0
            if (pays) paid++
            // "Ice: 3 weak, nobody takes it" says it where no teammate resists the type either.
            assertEquals(id, pays, n.notes.any { it.key.startsWith("cost:") } || pays && n.notes.any { it.key.startsWith("bare:") })
            assertFalse(n.notes.any { data.speciesById.getValue(id).name in it.text })
        }
        assertTrue(paid > 0)
    }

    /**
     * A real tournament team without its sixth (Floette-Eternal): Incineroar, Rillaboom, Garchomp-Mega-Z, Basculegion and Sneasler,
     * fast, with only Incineroar slow and Garchomp and Rillaboom weak to Ice. The top ten must bring what it lacks with at most one third Ice weakness, none in the top three, without Trick Room against its own speed, and without two forms of one Pokémon.
     * Reads a frozen copy of the 21 Dec 2026 tournament and usage data: the daily data refresh rolls these teams out of the bundled file.
     */
    @Test fun aRealTeamsTopTenReadsRight() {
        val file = parseTournamentFile(File("src/test/resources/meta/real_tournaments_2026-12-21.json").readText())
        val brain = BrainFactory.create(BrainContext(data, true, emptyList(), brainMetaTeams(file, null).first.filter { usableMetaTeam(it, data) }))
        val shares = usageShares(parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText()).doubles)
        fun top(slots: List<TeamSlot>, at: Int): List<Pair<String, PickNumber>> = fitNumbers(brain, slots.without(at), at, usage = shares) {}.entries.take(10).map { it.key to it.value }
        val all = file.tournaments.flatMap { it.teams }.filter { it.slots.size == 6 }
        val team = all.first { t -> t.slots.map { it.speciesId }.containsAll(listOf("floetteeternal", "incineroar", "rillaboom", "garchomp", "basculegion", "sneasler")) }
        val gone = team.slots.indexOfFirst { it.speciesId == "floetteeternal" }
        val ten = top(team.slots, gone)
        ten.forEach { (id, n) -> println("A $id ${n.value} ${n.notes.map { it.text }}") }
        val members = ten.map { (id, _) -> memberFacts(data, fitSlot(brain, team.slots, gone, id))!! }
        assertTrue(members.take(3).none { it.takesFrom("Ice") > 1.0 } && members.count { it.takesFrom("Ice") > 1.0 } <= 1) // the grade now weighs weak spots lighter: one third Ice weakness may make the ten
        // 2026-12-26 weights: a slow Trick Room setter may make the ten as a second mode (Hatterene, 9th), never near the top.
        assertTrue(members.take(5).none { "trickroom" in it.moveIds })
        assertFalse("a fast team is told to bring Trick Room", ten.any { (_, n) -> n.notes.any { "speed control: Trick Room" in it.text } })
        // No two forms that play alike (2026-12-27: Rotom-Wash and Rotom-Frost, different types, may both make the ten).
        assertEquals(10, members.map { it.species.num to it.form.types }.distinct().size)
        ten.forEach { (id, n) -> assertFalse(n.notes.any { data.speciesById.getValue(id).name in it.text }) }
        // B: Floette-Mega, Delphox-Mega, Sinistcha, Indeedee-F, Garchomp lost Incineroar, its Fake Out and Intimidate.
        val b = all.first { t -> t.slots.map { it.speciesId }.containsAll(listOf("floetteeternal", "incineroar", "delphox", "sinistcha", "indeedeef", "garchomp")) }
        val tenB = top(b.slots, b.slots.indexOfFirst { it.speciesId == "incineroar" })
        tenB.forEach { (id, n) -> println("B $id ${n.value} ${n.notes.map { it.text }}") }
        assertTrue("incineroar" in tenB.take(3).map { it.first }) // its own points put the proven answer in the top 3 (0.18.0: usage only breaks ties)
        // C: Rillaboom, Heatran, Raichu-Mega-Y, Incineroar, Primarina lost Salamence. 0.18.0 B4: the order follows the points, so
        // the Trick Room setters that score most lead; variety and forms only order rows that show the same points.
        val c = all.first { t -> t.slots.map { it.speciesId }.containsAll(listOf("salamence", "rillaboom", "heatran", "raichu", "incineroar", "primarina")) }
        val tenC = top(c.slots, c.slots.indexOfFirst { it.speciesId == "salamence" })
        tenC.forEach { (id, n) -> println("C $id ${n.value} ${n.notes.map { it.text }}") }
        val idsC = tenC.map { it.first }
        // Spec 2026-12-24: forms that read the same fold into the best one ("+N forms"), where 0.18.0 listed them side by side,
        // the first form first (Sinistcha, then Sinistcha-Masterpiece, both +12.3; Gourgeist before its other sizes).
        val fitsC = fitNumbers(brain, c.slots.without(c.slots.indexOfFirst { it.speciesId == "salamence" }), c.slots.indexOfFirst { it.speciesId == "salamence" }, usage = shares) {}
        assertEquals("sinistcha", fitsC.getValue("sinistchamasterpiece").foldedInto)
        assertEquals(listOf("sinistchamasterpiece"), fitsC.getValue("sinistcha").forms)
        assertTrue(idsC.toString(), "sinistcha" in idsC && "sinistchamasterpiece" !in idsC)
        for (fits in listOf(fitsC, fitNumbers(brain, team.slots.without(gone), gone, usage = shares) {})) {
            val shown = fits.filterValues { it.foldedInto == null }
            val alike = shown.keys.groupBy { data.speciesById.getValue(it).baseSpecies to shown.getValue(it).notes.map { r -> r.text } }.values.filter { it.size > 1 }
            assertTrue(alike.toString(), alike.isEmpty()) // no two shown forms of one Pokémon read the same
            fits.forEach { (id, n) -> n.foldedInto?.let { k -> assertTrue(id in fits.getValue(k).forms) } }
        }
    }

    @Test fun fitsOrderFollowsThePointsItShows() { // 0.18.0 B4: usage, variety and forms only break ties
        val file = parseTournamentFile(File("src/test/resources/meta/real_tournaments_2026-12-21.json").readText())
        val brain = BrainFactory.create(BrainContext(data, true, emptyList(), brainMetaTeams(file, null).first.filter { usableMetaTeam(it, data) }))
        val shares = usageShares(parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText()).doubles)
        fun points(v: String) = v.replace('−', '-').removePrefix("+").toDouble()
        val all = file.tournaments.flatMap { it.teams }.filter { it.slots.size == 6 }
        val teams = listOf(
            listOf("floetteeternal", "incineroar", "rillaboom", "garchomp", "basculegion", "sneasler"), // A
            listOf("floetteeternal", "incineroar", "delphox", "sinistcha", "indeedeef", "garchomp"),     // B
            listOf("salamence", "rillaboom", "heatran", "raichu", "incineroar", "primarina"),            // C
        ).map { ids -> all.first { t -> t.slots.map { it.speciesId }.containsAll(ids) } }
        for (team in teams) for (at in 0..5) {
            val shown = fitNumbers(brain, team.slots.without(at), at, usage = shares) {}.values.filter { it.foldedInto == null }.map { points(it.value) } // folded forms hide
            assertEquals("team ${team.slots.map { it.speciesId }} slot $at", shown.sortedDescending(), shown)
        }
    }

    @Test fun equalPointsAreOrderedByUsageAndVariety() { // 0.18.0 B4: the old terms still decide among rows that show the same points
        fun row(id: String, gain: Double, rank: Double, need: String) = FitRow(data.speciesById.getValue(id), gain, rank, listOf(Reason(need, "", 1.0)))
        fun order(vararg rows: FitRow) = fitOrder(rows.toList()).map { it.species.id }
        // Usage: both show +10, the better-played one (higher rank) first, whatever the id order.
        assertEquals(listOf("incineroar", "garchomp"), order(row("garchomp", 10.0, 10.0, "fakeout:1"), row("incineroar", 10.0, 12.0, "fakeout:1")))
        // Variety: a third speed control row at +10 pays 8 and drops under the Fake Out row that also shows +10.
        assertEquals(listOf("pelipper", "whimsicott", "incineroar", "talonflame"), order(
            row("pelipper", 10.0, 20.0, "speed:none"), row("whimsicott", 10.0, 19.0, "speed:none"), row("talonflame", 10.0, 18.0, "speed:none"),
            row("incineroar", 10.0, 15.0, "fakeout:1"),
        ))
        // Rank less the variety cost comes before forms: the first form pays for a third speed row, so the other form leads.
        assertEquals(listOf("pelipper", "whimsicott", "sinistchamasterpiece", "sinistcha"), order(
            row("pelipper", 12.0, 12.0, "speed:none"), row("whimsicott", 11.0, 11.0, "speed:none"),
            row("sinistcha", 10.0, 14.0, "speed:none"), row("sinistchamasterpiece", 10.0, 13.0, "threat:garchomp"),
        ))
        // Points always come first: +10.4 with no usage beats +10.2 played everywhere.
        assertEquals(listOf("pelipper", "incineroar"), order(row("incineroar", 10.2, 15.0, "fakeout:1"), row("pelipper", 10.4, 10.4, "speed:none")))
        // Rows that show the same points read as equal: 10.04 and 10.0 both show "+10".
        assertEquals(listOf("incineroar", "pelipper"), order(row("pelipper", 10.04, 10.04, "speed:none"), row("incineroar", 10.0, 14.0, "fakeout:1")))
    }

    private fun fitSlot(brain: app.pokihelp.core.domain.brain.TeamBrain, slots: List<TeamSlot>, at: Int, id: String) =
        brain.fillGaps(slots.mapIndexed { i, s -> if (i == at) TeamSlot() else s }, limit = Int.MAX_VALUE).let { it.owned + it.notOwned }.first { it.candidate.speciesId == id }.candidate.slot

    @Test fun mostUsedCountsAMegaWithItsPokemon() {
        val usage = parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText())
        val used = usedNumbers(usage.doubles)
        fun share(id: String) = usage.doubles!!.pokemon.first { it.id == id }.usage
        assertEquals(percent(share("garchomp") + share("garchompmega") + share("garchompmegaz")), used.getValue("garchomp").value)
        assertFalse("garchompmegaz" in used)
        assertTrue(used.keys.all { id -> roster.any { it.id == id } })
        assertTrue(usedNumbers(null).isEmpty())
    }
}
