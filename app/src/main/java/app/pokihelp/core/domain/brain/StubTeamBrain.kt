package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.calc.isCalcItem
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.koOf
import app.pokihelp.feature.calc.shortVerdict
import app.pokihelp.feature.calc.verdictOf
import app.pokihelp.feature.teams.abilityTypeModifier
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.slotWithSpecies
import app.pokihelp.feature.teams.teamDefenders
import app.pokihelp.feature.teams.teamDefense
import app.pokihelp.feature.teams.teamOffense
import app.pokihelp.feature.teams.teamRoster
import kotlin.math.ceil

private const val STUB = "Stub: real scoring arrives with the engine"

/**
 * SP0's brain (spec 4.2): deterministic, fast and believable, so the UI sub-projects can build and test before the engine.
 * SP2 replaces it in [BrainFactory]; nothing here is real advice.
 */
class StubTeamBrain(override val context: BrainContext) : TeamBrain {
    private val data = context.data
    private val doubles = context.doubles
    private val roster: List<Species> by lazy { teamRoster(data).sortedBy { it.id } }
    private val ownedIds: Set<String> by lazy { context.owned.mapTo(HashSet()) { it.speciesId } }

    private fun info(key: String, text: String = STUB) = Reason("stub:$key", text)
    private fun suggest(c: Candidate) = Suggestion(c, 1.0, listOf(info("gap")))
    private fun num(id: String?) = id?.let(data.speciesById::get)?.num

    override fun score(slots: List<TeamSlot>): TeamScore {
        val weakSpots = teamDefense(data.typeChart, teamDefenders(data, slots)).count { it.weakSpot }
        val parts = Part.entries.mapNotNull { p ->
            // The brain's own threats decide it: Singles has live threats and no meta teams.
            val max = if (p == Part.THREATS && context.threatSource().slots.isEmpty()) 0.0 else partMax(p, doubles)
            if (max == 0.0) null
            else PartScore(p, if (p == Part.TYPE_BALANCE) maxOf(0.0, max - 3.0 * weakSpots) else max / 2, max, listOf(info(p.name)))
        }
        val filled = slots.count { it.speciesId != null }
        val total = parts.sumOf { it.points }.coerceIn(0.0, 100.0)
        return TeamScore(total, parts, if (filled == TEAM_SIZE) Grade.entries.first { total >= it.min } else null, filled)
    }

    override fun checklist(slots: List<TeamSlot>): List<CheckItem> {
        val filled = slots.filter { it.speciesId != null }
        val moves = filled.flatMap { it.moves.filterNotNull() }.toSet()
        fun done(ok: Boolean) = if (ok) CheckStatus.DONE else CheckStatus.MISSING
        fun status(done: Boolean, partly: Boolean) = when { done -> CheckStatus.DONE; partly -> CheckStatus.PARTIAL; else -> CheckStatus.MISSING }
        val spread = filled.count { s -> s.moves.any { m -> data.movesById[m]?.let { it.category != "Status" && it.target in SPREAD_TARGETS } == true } }
        val protect = filled.count { s -> s.moves.any { it in PROTECT_IDS } }
        val offense = teamOffense(data, slots)
        val gaps = offense.count { it.gap }
        val weakSpots = teamDefense(data.typeChart, teamDefenders(data, slots)).count { it.weakSpot }
        val fix by lazy {
            val g = fillGaps(slots, limit = 1)
            (g.owned + g.notOwned).take(1).map { Fix.AddPokemon(it, if (slots.any { s -> s.speciesId == null }) null else slots.lastIndex, info("fix")) }
        }
        return CheckKind.entries.map { k ->
            val status = when (k) {
                CheckKind.SPEED_CONTROL -> done(SPEED_IDS.any { it in moves })
                CheckKind.FAKE_OUT -> done("fakeout" in moves)
                CheckKind.INTIMIDATE -> done(filled.any { it.ability == "intimidate" })
                CheckKind.REDIRECTION -> done("followme" in moves || "ragepowder" in moves)
                CheckKind.SPREAD -> status(spread >= 2, spread == 1)
                CheckKind.PROTECT -> status(filled.isNotEmpty() && protect >= ceil(filled.size * 2 / 3.0), protect >= 2)
                CheckKind.COVERAGE -> status(offense.isNotEmpty() && gaps == 0, offense.isNotEmpty() && gaps <= 2)
                CheckKind.WEAK_SPOTS -> status(weakSpots == 0, weakSpots == 1)
                CheckKind.THREATS -> if (filled.isEmpty()) CheckStatus.MISSING else CheckStatus.PARTIAL
            }
            CheckItem(k, status, "${k.label}: ${status.label} (stub)", if (status == CheckStatus.MISSING) fix else emptyList())
        }
    }

    /** Owned species not on the team (Species Clause by num), by id; each one's first build, else a fresh slot. */
    private fun ownedCandidates(slots: List<TeamSlot>): List<Candidate> {
        val taken = slots.mapNotNull { num(it.speciesId) }.toMutableSet()
        val rosterIds = roster.mapTo(HashSet()) { it.id }
        return context.owned.sortedBy { it.speciesId }.mapNotNull { e ->
            val sp = data.speciesById[e.speciesId]?.takeIf { it.id in rosterIds && taken.add(it.num) } ?: return@mapNotNull null
            val b = e.builds.firstOrNull()
            Candidate(b?.slot ?: slotWithSpecies(TeamSlot(), sp), true, if (b != null) BuildSource.OWNED_BUILD else BuildSource.PROPOSED, b?.label?.ifBlank { null })
        }
    }

    private fun notOwnedCandidates(slots: List<TeamSlot>): Sequence<Candidate> {
        val taken = slots.mapNotNull { num(it.speciesId) }.toMutableSet()
        return roster.asSequence().filter { it.id !in ownedIds && taken.add(it.num) }.map { Candidate(slotWithSpecies(TeamSlot(), it), false, BuildSource.PROPOSED) }
    }

    override fun fillGaps(slots: List<TeamSlot>, role: Role?, limit: Int, checkCancel: () -> Unit): GapFill =
        GapFill(ownedCandidates(slots).take(limit).map(::suggest), notOwnedCandidates(slots).take(limit).map(::suggest).toList(), context.owned.size)

    override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam {
        checkCancel()
        val byId = ownedCandidates(emptyList()).associateBy { it.speciesId }
        val owned = context.owned.mapNotNull { byId[it.speciesId] } // the collection's own order
        val all = owned + notOwnedCandidates(emptyList()).toList()
        val ordered = all.filter { it.speciesId in options.mustInclude } + all.filter { it.speciesId !in options.mustInclude }
        val nums = HashSet<Int>()
        val items = HashSet<String>()
        val picks = ordered.filter { it.speciesId !in options.exclude && nums.add(num(it.speciesId)!!) }.take(TEAM_SIZE)
            .map { c -> c.copy(slot = c.slot.copy(item = c.slot.item?.takeIf(items::add))) } // Item Clause: a repeated item is dropped
        val slots = picks.map { it.slot }
        onProgress(1f)
        return BestTeam(slots, score(slots), picks.mapIndexed { i, c -> MemberPick(i, c, listOf(info("member"))) }, picks.count { !it.owned }, false, all.size)
    }

    override fun itemsFor(slots: List<TeamSlot>, slot: Int, limit: Int): ItemAdvice {
        val heldBy = slots.withIndex().filter { it.index != slot }.mapNotNull { (i, s) -> s.item?.let { it to i } }.toMap()
        val all = STUB_ITEMS.filter { it.first in data.itemsById }.map { (id, v) -> ItemSuggestion(id, v, listOf(info("item")), heldBy[id]) }
        val free = all.filter { it.takenBySlot == null }
        return ItemAdvice(free.take(limit), all.firstOrNull { it.takenBySlot != null && it.value > (free.firstOrNull()?.value ?: 0.0) })
    }

    override fun buildFor(slots: List<TeamSlot>, slot: Int, keep: Set<Int>): BuildAdvice {
        val s = slots[slot]
        return BuildAdvice(
            moves = s.moves.filterNotNull().map { MoveSuggestion(it, 50.0, listOf(info("move"))) }, changes = emptyList(),
            ability = s.ability, abilityReasons = listOf(info("ability")),
            nature = s.nature, natureReasons = listOf(info("nature")),
            sp = s.sp, spReasons = listOf(info("sp")),
            speedTarget = null, items = itemsFor(slots, slot),
        )
    }

    /** The battle form's multiplier from [type], ability included; [MemberExposure.byAbility] when the ability changed it. */
    private fun exposure(index: Int, slot: TeamSlot, type: String): MemberExposure? {
        val form = battleSpecies(data, slot) ?: return null
        val abilityId = if (form.isMega) form.abilities.slot0 else slot.ability ?: form.abilities.slot0
        val byType = multiplier(data.typeChart, type, form.types)
        val mod = abilityTypeModifier(abilityId, type)
        val byAbility = if (mod != null && byType > 0.0) data.abilitiesById[abilityId]?.name ?: abilityId else null
        return MemberExposure(index, slot.speciesId!!, byType * (mod ?: 1.0), byAbility)
    }

    private fun sideOf(slot: TeamSlot, form: Species, moveId: String?) =
        Side(form.id, slot.nature, legalSp(data, slot.sp), (if (form.isMega) form.megaItem else slot.item?.takeIf { isCalcItem(data, it) }), moveId, intimidate = slot.ability == "intimidate")

    override fun weakness(slots: List<TeamSlot>, type: String, checkCancel: () -> Unit): WeaknessDetail {
        val members = slots.mapIndexedNotNull { i, s -> exposure(i, s, type) }
        val teamWeak = teamDefense(data.typeChart, teamDefenders(data, slots)).filter { it.weak > it.resist + it.immune || it.type == type }.map { it.type }
        val weak = members.filter { it.multiplier > 1.0 }
        val use = context.metaTeams.asSequence().flatMap { t -> t.slots.asSequence().map { t to it } }.firstNotNullOfOrNull { (team, threat) ->
            val form = battleSpecies(data, threat) ?: return@firstNotNullOfOrNull null
            val move = threat.moves.mapNotNull { it?.let(data.movesById::get) }.firstOrNull { it.type == type && it.category != "Status" && it.power > 0 }
                ?: return@firstNotNullOfOrNull null
            val attacker = sideOf(threat, form, move.id).copy(intimidate = false)
            ThreatUse(threat, team.name, move.id, weak.map { m ->
                checkCancel()
                val mine = slots[m.slot]
                val damage = damageOf(data, CalcInputs(attacker, sideOf(mine, battleSpecies(data, mine)!!, null), Field(doubles = doubles)))
                val ko = koOf(damage, sitrus = mine.item == "sitrusberry")
                val immune = damage.effectiveness == 0.0
                ThreatHit(m.slot, damage.minPercent, damage.maxPercent, ko, verdictOf(ko, immune).kind, shortVerdict(ko, immune))
            })
        }
        fun resists(c: Candidate) = (exposure(0, c.slot, type)?.multiplier ?: 1.0) <= 0.5
        val resisters = ownedCandidates(slots).filter(::resists).take(5) + notOwnedCandidates(slots).filter(::resists).take(5)
        return WeaknessDetail(type, teamWeak, members, listOfNotNull(use), WeaknessFixes(resisters.map(::suggest), emptyList(), emptyList(), emptyList(), emptyList()))
    }

    override fun bringFour(slots: List<TeamSlot>, opponents: List<TeamSlot>, checkCancel: () -> Unit): BringPlan {
        val bring = slots.indices.filter { slots[it].speciesId != null }.take(if (doubles) PICK_DOUBLES else PICK_SINGLES)
        val lead = if (doubles) LEAD_DOUBLES else LEAD_SINGLES
        val answers = opponents.mapIndexedNotNull { i, o -> o.speciesId?.let { OpponentAnswer(i, null, null, "Stub: answers arrive with the engine") } }
        return BringPlan(bring, bring.take(lead), bring.drop(lead), 0.0, listOf(info("plan")), answers, emptyList())
    }

    override fun metaCheck(slots: List<TeamSlot>, checkCancel: () -> Unit): List<MetaMatchup> = context.metaTeams.mapIndexed { i, t ->
        checkCancel()
        MetaMatchup(i, t, MatchVerdict.EVEN, 0.5, listOf(info("meta")), bringFour(slots, t.slots))
    }

    override fun anchorProfile(speciesId: String): AnchorProfile? = null

    override fun strongPicks(limit: Int, checkCancel: () -> Unit): List<Suggestion> =
        roster.filter { it.id !in ownedIds }.sortedWith(compareBy({ -it.baseStats.total }, { it.id })).take(limit).map {
            Suggestion(Candidate(slotWithSpecies(TeamSlot(), it), false, BuildSource.PROPOSED), 0.0, listOf(info("bst", "Base stats ${it.baseStats.total}")))
        }

    private companion object {
        val PROTECT_IDS = setOf("protect", "detect", "spikyshield", "kingsshield", "banefulbunker")
        val SPEED_IDS = listOf("tailwind", "trickroom", "icywind", "electroweb", "thunderwave")
        val STUB_ITEMS = listOf("sitrusberry" to 3.0, "lifeorb" to 2.0, "focussash" to 1.0)

        /** Spec 5.4 part maximums (Doubles / Singles); each column sums to 100. */
        fun partMax(p: Part, doubles: Boolean): Double = when (p) {
            Part.TYPE_BALANCE -> if (doubles) 18.0 else 22.0
            Part.COVERAGE -> if (doubles) 14.0 else 18.0
            Part.THREATS -> if (doubles) 16.0 else 20.0
            Part.SPEED_CONTROL -> if (doubles) 12.0 else 8.0
            Part.FAKE_OUT -> if (doubles) 5.0 else 0.0
            Part.INTIMIDATE -> if (doubles) 5.0 else 3.0
            Part.REDIRECTION -> if (doubles) 3.0 else 0.0
            Part.PROTECT -> if (doubles) 5.0 else 2.0
            Part.SPREAD -> if (doubles) 5.0 else 0.0
            Part.FIELD -> 7.0
            Part.POWER -> if (doubles) 10.0 else 20.0
            Part.MEGA, Part.META_TEAMS, Part.DISRUPTION, Part.WIN_CONDITION, Part.SWITCH_INS -> 0.0
        }
    }
}
