package app.pokihelp.core.domain.builder

import app.pokihelp.core.domain.CORES
import app.pokihelp.core.domain.readTogether
import app.pokihelp.core.domain.brain.attackFor
import app.pokihelp.core.domain.brain.unboostedMove
import app.pokihelp.core.domain.brain.FAKE_OUT
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.AbilityEffects
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.COMMANDER
import app.pokihelp.core.domain.brain.DONDOZO
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.commanderBreak
import app.pokihelp.core.domain.brain.commanderPartner
import app.pokihelp.core.domain.brain.FIELD_SETTER_ABILITIES
import app.pokihelp.core.domain.brain.GapFiller
import app.pokihelp.core.domain.brain.Job
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.NEVER_SUGGESTED
import app.pokihelp.core.domain.brain.PROTECT_MOVES
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.SCREEN_MOVES
import app.pokihelp.core.domain.brain.SLOW_BASE_SPEED
import app.pokihelp.core.domain.brain.SetContext
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.SwitchSafety
import app.pokihelp.core.domain.brain.SwitchThreat
import app.pokihelp.core.domain.brain.TRICK_ROOM_TOO_FAST
import app.pokihelp.core.domain.brain.TeamSearch
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.anchorTarget
import app.pokihelp.core.domain.brain.anchorWeakTypes
import app.pokihelp.core.domain.brain.answerPlace
import app.pokihelp.core.domain.brain.attackType
import app.pokihelp.core.domain.brain.formKey
import app.pokihelp.core.domain.brain.guidedPlan
import app.pokihelp.core.domain.brain.jobBreak
import app.pokihelp.core.domain.brain.liveAttacks
import app.pokihelp.core.domain.brain.matchupFacts
import app.pokihelp.core.domain.brain.misplacedMove
import app.pokihelp.core.domain.brain.moveShares
import app.pokihelp.core.domain.brain.pickPlan
import app.pokihelp.core.domain.brain.repairSet
import app.pokihelp.core.domain.brain.sensible
import app.pokihelp.core.domain.brain.speedToBulk
import app.pokihelp.core.domain.brain.switchInModel
import app.pokihelp.core.domain.brain.switchTerrain
import app.pokihelp.core.domain.brain.threatWeight
import app.pokihelp.core.domain.brain.trickRoomNature
import app.pokihelp.core.domain.brain.usageBonus
import app.pokihelp.core.domain.brain.weatherClash
import app.pokihelp.core.domain.damage.WIDE_GUARD
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.abilityIds

/*
 * The three-part choice (spec "Choices, never one answer"): one best pick with the full reason, several alternatives that help in other
 * ways, and what sets each apart. Candidates come from what people use, the main Pokémon's usual partners, the team search and the wider
 * list; a quick value ranks them, the leaders get the full team score, and the list is then spread over the ways to help.
 */

/**
 * The clock of one choice: past it the leaders already scored are shown and the choice says it timed out. A slow phone still gets a real
 * choice: the scoring goes on until [ENOUGH] good picks are found, over at most [LATE_SCORES] leaders.
 */
internal const val CHOICE_BUDGET_MS = 8000L

/** Leaders that get the full team score. */
private const val FINALISTS = 14
/** The best pick and three others: the least a choice shows when that many make sense. */
private const val ENOUGH = 4
private const val LATE_SCORES = 10
/** These many of the strongest are scored before the best of each other kind. */
private const val FIRST_SCORES = 2
/** Of each kind of help, this many leaders are among them. */
private const val PER_KIND = 3
/** Team members from which on the points decide the order of a choice. */
private const val POINTS_FIRST_FROM = 3
/** And so many that add the most points. */
private const val MOST_POINTS = 4
/** Species read per place while the place itself is still open. */
private const val QUICK_LOOK = 8
/** The wider list beside the used ones: this many, by a cheap look at types and stats. */
private const val WIDER = 45
/** A pick this far under the best one is no real alternative. */
private const val USEFUL_GAP = 13.0
/** The best pick of another way to help comes before stronger ones of the same way, unless it is this far under the best one. */
private const val KIND_GAP = 11.0
/** A pick for a filled place may cost the team this many points; more is no help. */
private const val MOST_COST = 6.0
/** The least it must solve of the problem, or fill of the open foes. */
private const val MIN_HELP = 0.2
private const val MIN_FILL = 0.12
/** Foes a type problem reads when the player's own top list has fewer carriers than [MIN_CARRIERS]. */
private const val WIDE_TOP = 50
private const val MIN_CARRIERS = 3
/** A gain past this counts no further for an empty place: with few Pokémon on the team any strong one adds that much. */
private const val FULL_GAIN = 12.0
/** Base stats under this on a Pokémon outside the usage ranks: nobody plays it for a reason. */
internal const val PLAIN_STATS = 500

/** Any lock or kept move holds the Pokémon in its place. */
internal fun held(s: TeamSlot): Boolean = s.speciesId != null && (s.keep.isNotEmpty() || s.locks != SlotLocks.NONE)

/** Why the Pokémon in [place] may not be replaced, in one line; null when it may. */
internal fun whyStays(b: DefaultTeamBrain, slots: List<TeamSlot>, place: Int, r: BuilderRequest): String? {
    val m = b.member(slots[place]) ?: return null
    if (held(slots[place])) return "${m.name} is locked"
    if (r.limit == ChangeLimit.SETS) return "Only sets may change, so ${m.name} stays"
    if (place in r.release) return null // the player let it go
    if (place == mainSlotOf(b.data, slots, r.main)) return "${m.name} is your main Pokémon"
    for ((role, name) in listOf(Role.TRICK_ROOM to "Trick Room", Role.TAILWIND to "Tailwind")) {
        if (role in m.roles && b.membersOf(slots).count { role in it.roles } == 1) return "${m.name} is your only $name setter"
    }
    return null
}

/** The Speed plan the picks are read for: the style asked for, else the team's own; [hint]: the main Pokémon's natural one while the team has none. */
internal class PlanFor(val plan: SpeedPlan, val hint: SpeedPlan)

internal fun planFor(others: List<Member>, main: Member?, style: BuilderStyle): PlanFor {
    val own = pickPlan(others)
    val plan = when (style) {
        BuilderStyle.TRICK_ROOM -> SpeedPlan.TRICK_ROOM
        BuilderStyle.TAILWIND -> SpeedPlan.TAILWIND
        BuilderStyle.HYPER_OFFENSE -> if (own == SpeedPlan.TAILWIND) own else SpeedPlan.FAST
        BuilderStyle.BOTH -> SpeedPlan.DUAL
        else -> own
    }
    return PlanFor(plan, if (plan == SpeedPlan.NONE && main != null) guidedPlan(main) else plan)
}

private fun danger(b: DefaultTeamBrain, th: SwitchThreat, atk: Move, victim: Member?): Danger? {
    if (victim == null) return Danger(th, atk, AbilityEffects.typeAfterAbility(th.member.ability, atk), null, null)
    val h = switchInModel(b).hit(th.member, victim, atk)
    if (h.immunity != null || h.mean <= 0.0) return null
    return Danger(th, atk, attackType(th.member, victim, atk), victim, h)
}

/** The attacks of [threats] that knock a Pokémon of [team] out in two hits or fewer and that nobody on it takes yet. */
private fun openDangers(b: DefaultTeamBrain, team: List<Member>, threats: List<SwitchThreat>): List<Danger> {
    if (team.isEmpty()) return emptyList()
    return switchInModel(b).report(team, threats, duels = false).cases.filter { !it.covered }
        .groupBy { it.threat to it.attack.id }.values.mapNotNull { cs -> cs.minByOrNull { it.hitsToKo }?.let { danger(b, it.threat, it.attack, it.threatened) } }
}

/** The main Pokémon's dangers: attacks it is weak to that knock it out in two hits or fewer, most used foes first. */
private fun mainDangers(b: DefaultTeamBrain, main: Member, threats: List<SwitchThreat>): List<Danger> {
    val weak = anchorWeakTypes(main).toSet()
    return threats.flatMap { th -> switchInModel(b).usableAttacks(th.attacks).mapNotNull { danger(b, th, it, main) } }
        .filter { it.type in weak && (it.hit?.uses ?: Int.MAX_VALUE) <= 2 }
}

/** The usual sets of the used Pokémon past the player's top list, down to [WIDE_TOP]: read only to find who carries a rare type or style. */
private fun widerThreats(b: DefaultTeamBrain): List<SwitchThreat> {
    val have = b.threats.mapTo(HashSet()) { it.id }
    val plain = b.unblocked
    val search = TeamSearch(plain)
    return plain.swapPool.orEmpty().filter { it !in have }.mapNotNull { id -> b.usageRank(id)?.takeIf { it <= WIDE_TOP }?.let { id to it } }.sortedBy { it.second }
        .mapNotNull { (id, rank) ->
            val sets = search.setsFor(id, emptyList(), usual = true)
            val m = (if (plain.context.usageFor(id) == null) sets.lastOrNull() else sets.firstOrNull())?.let(b::foe) ?: return@mapNotNull null
            SwitchThreat(m, threatWeight(rank - 1), liveAttacks(b, m))
        }
}

/** The foe of a problem as the brain reads a threat: its known set, else the one the top list holds, else its usual one. */
private fun foeOf(b: DefaultTeamBrain, f: BuilderProblem.Foe): SwitchThreat? {
    val t = anchorTarget(b.data, f.speciesId) ?: return null
    if (f.set?.speciesId != null && f.set.moves.any { it != null }) return b.foe(f.set)?.let { m -> SwitchThreat(m, 1.0, m.damaging) }
    b.switches.threats.firstOrNull { it.member.id == t.speciesId && (t.megaStone == null || it.member.slot.item == t.megaStone) }?.let { return SwitchThreat(it.member, 1.0, it.attacks) }
    val m = TeamSearch(b.unblocked).setsFor(f.speciesId, emptyList(), usual = true).firstOrNull()?.let(b::foe) ?: return null
    return SwitchThreat(m, 1.0, liveAttacks(b, m).ifEmpty { m.damaging })
}

/** The foes that play [style], heaviest first: who sets it, and who profits from it (weighing half). */
private fun styleFoes(b: DefaultTeamBrain, style: BuilderStyle): List<SwitchThreat> {
    fun setter(m: Member) = when (style) {
        BuilderStyle.TRICK_ROOM -> Role.TRICK_ROOM in m.roles
        BuilderStyle.TAILWIND -> Role.TAILWIND in m.roles
        BuilderStyle.BOTH -> Role.TRICK_ROOM in m.roles || Role.TAILWIND in m.roles
        BuilderStyle.WEATHER -> FIELD_SETTER_ABILITIES[m.ability]?.weather == true
        BuilderStyle.PERISH_SONG -> "perishsong" in m.moveIds || m.ability == "shadowtag"
        BuilderStyle.HYPER_OFFENSE -> !m.support && m.form.baseStats.spe >= 95
        else -> false
    }
    fun user(m: Member) = when (style) {
        BuilderStyle.TRICK_ROOM -> !m.support && m.slow
        BuilderStyle.TAILWIND -> !m.support && m.form.baseStats.spe in 80..110
        BuilderStyle.WEATHER -> m.speedWeather != null
        else -> false
    }
    fun pick(list: List<SwitchThreat>) = list.filter { setter(it.member) } + list.filter { !setter(it.member) && user(it.member) }.map { it.copy(weight = it.weight * 0.5) }
    val top = pick(b.switches.threats)
    return if (top.any { setter(it.member) }) top else top + pick(widerThreats(b)).filter { setter(it.member) }
}

/** What the place is for: the problem named, else the main Pokémon's open dangers, else the team's. */
internal fun focusOf(b: DefaultTeamBrain, others: List<Member>, main: Member?, r: BuilderRequest, place: TeamSlot): Focus {
    val threats = b.switches.threats.let { all -> if (r.foes.isEmpty()) all else r.foes.mapNotNull { id -> foeOf(b, BuilderProblem.Foe(id)) }.ifEmpty { all } }
    val also = main?.let { mainDangers(b, it, threats) }.orEmpty()
    val who = main?.name
    val out = b.member(place)
    val replace = out?.let { "Who could take ${it.name}'s place?" }
    /** The attacks of [foes] into the Pokémon they hurt most: the main one first when it is hurt. */
    fun into(foes: List<SwitchThreat>): List<Danger> = foes.flatMap { th ->
        val each = switchInModel(b).usableAttacks(th.attacks).mapNotNull { atk ->
            val hurt = (listOfNotNull(main) + others.filter { it.slot != main?.slot }).mapNotNull { danger(b, th, atk, it) }.filter { (it.hit?.uses ?: 9) <= 2 }
            hurt.firstOrNull { it.victim?.slot == main?.slot } ?: hurt.maxByOrNull { it.hit!!.mean }
        }
        each
    }
    return when (val p = r.problem) {
        is BuilderProblem.Type -> {
            fun of(list: List<SwitchThreat>) = list.flatMap { th ->
                switchInModel(b).usableAttacks(th.attacks).mapNotNull { atk ->
                    val hurt = listOfNotNull(main) + others.filter { it.slot != main?.slot }
                    val on = hurt.mapNotNull { danger(b, th, atk, it) }.filter { it.type == p.type }
                    // The main Pokémon when it is weak to it, else whoever takes most.
                    if (hurt.isEmpty()) danger(b, th, atk, null)?.takeIf { it.type == p.type }
                    else on.firstOrNull { it.victim?.slot == main?.slot && it.hit!!.effectiveness > 1.0 } ?: on.maxByOrNull { it.hit!!.mean }
                }
            }
            val near = of(threats)
            val all = if (near.map { it.foe.id }.distinct().size >= MIN_CARRIERS) near else near + of(widerThreats(b))
            val weak = main != null && main.takesFrom(p.type) > 1.0
            Focus(
                if (weak) "Who helps $who against ${p.type}?" else "Who helps against ${p.type}?", p.type, all, also.filter { it.type != p.type },
                alreadyFine = if (all.isEmpty()) "None of the used Pokémon carries a ${p.type} attack now" else null,
            )
        }
        is BuilderProblem.Foe -> {
            val foe = foeOf(b, p)
            Focus("Who helps against ${foe?.member?.name ?: displayName(b.data, p.speciesId)}?", foe?.member?.name, into(listOfNotNull(foe)), also, listOfNotNull(foe))
        }
        is BuilderProblem.LostMatch -> {
            val foes = p.foes.mapNotNull { foeOf(b, it) }
            Focus("Who helps against the team you lost to?", "that team", into(foes), also, foes)
        }
        is BuilderProblem.Style -> {
            val foes = styleFoes(b, p.style)
            Focus("Who helps against ${p.style.label}?", p.style.label, into(foes), also, foes, p.style, if (foes.isEmpty()) "None of the used Pokémon plays ${p.style.label} now" else null)
        }
        null -> {
            // The main Pokémon's dangers that nobody beside it takes yet, else what is still open on the whole team.
            val beside = others.filter { it.slot != main?.slot }
            val t = switchTerrain(others)
            val open = also.filter { d -> beside.none { switchInModel(b).safety(d.threat, d.attack, it, t) != SwitchSafety.UNSAFE } && !(b.doubles && d.spread && beside.any { WIDE_GUARD in it.moveIds }) }
            val dangers = open.ifEmpty { openDangers(b, others, threats) }
            val types = dangers.groupBy { it.type }.entries.sortedByDescending { (_, ds) -> ds.sumOf { it.weight } }.map { it.key }
            val fine = if (dangers.isEmpty() && others.isNotEmpty()) "Your team already takes every attack the top ${b.threats.size} threaten it with" else null
            val title = replace ?: when {
                who != null && open.isNotEmpty() -> "Who helps $who against ${names(types)}?"
                others.isEmpty() -> "Who do you start with?"
                else -> "Who fits your team next?"
            }
            Focus(title, types.firstOrNull(), dangers, if (open.isEmpty()) also else emptyList(), alreadyFine = fine)
        }
    }
}

/** One candidate with its quick value and, for the leaders, its full score. */
internal class Cand(val slot: TeamSlot, val m: Member, val read: HelpRead, val owned: Boolean, val estimate: Double, val value: Double) {
    var gain = 0.0
    var final = value
}

/** The choice for one place. */
internal class Chooser(
    val b: DefaultTeamBrain, val slots: List<TeamSlot>, val place: Int, val r: BuilderRequest, val cancel: () -> Unit,
) {
    private val data = b.data
    private val rest = slots.mapIndexed { i, s -> if (i == place) TeamSlot() else s }
    val others = b.membersOf(rest)
    val mainAt = mainSlotOf(b.data, slots, r.main)?.takeIf { it != place }
    val main = mainAt?.let { b.member(slots[it]) }
    val focus by lazy { focusOf(b, others, main, r, slots[place]) }
    private val plans = planFor(others, main, r.style)
    val reader by lazy { HelpReader(b, others, main, focus, plans.plan) }
    private val search = TeamSearch(b)
    private val taken = (others.map { it.species.num } + listOfNotNull(b.member(slots[place])?.species?.num)).toSet()
    private val heldItems = rest.mapNotNullTo(HashSet()) { it.item }
    private val filler = GapFiller(b)
    private val needs by lazy { b.builds.needs(others) }
    private val replaces = slots[place].speciesId != null
    private val before by lazy { b.estimate(slots).total }

    fun on(s: TeamSlot) = slots.mapIndexed { i, o -> if (i == place) s else o }

    private fun allowed(s: Species): Boolean =
        (b.played(s.id) || s.id in b.ownedIds || s.id in partners) && s.num !in taken && s.id !in r.exclude && s.id !in b.bans.pokemon && (!r.ownedOnly || s.id in b.ownedIds)

    /** The species worth a look: the used ones, the main Pokémon's partners, and the best of the rest by a look at types and stats. */
    private fun species(wide: Boolean): List<Species> {
        val roster = b.roster.filter(::allowed)
        if (r.ownedOnly) return roster
        val byId = roster.associateBy { it.id }
        val used = b.swapPool.orEmpty().sortedBy { b.usageRank(it) ?: Int.MAX_VALUE }.mapNotNull(byId::get)
        val first = (listOfNotNull(byId[otherHalf]) + partners.mapNotNull(byId::get) + used + roster.filter { it.id in b.ownedIds }).distinctBy { it.id }
        val dangers = (focus.dangers + focus.also).groupBy { it.type }.mapValues { (_, ds) -> ds.sumOf { it.weight } }
        val sum = dangers.values.sum().coerceAtLeast(1e-6)
        val foes = (focus.dangers.map { it.foe } + focus.foes.map { it.member }).distinctBy { it.slot }
        fun look(s: Species): Double {
            val takes = dangers.entries.sumOf { (t, w) -> w * when (val x = multiplier(data.typeChart, t, s.types)) { 0.0 -> 1.0; else -> if (x < 1.0) 0.8 else if (x > 1.0) -0.6 else 0.1 } } / sum
            val hits = if (foes.isEmpty()) 0.0 else foes.count { f -> s.types.any { f.takesFrom(it) > 1.0 } }.toDouble() / foes.size
            return takes * 1.5 + hits + (s.baseStats.total - 400) / 100.0
        }
        // The quick look asks which place gains most, not who is best there: a few that look right for the problem answer that.
        if (!wide && first.isNotEmpty()) return first.sortedWith(compareBy({ -look(it) }, { it.id })).take(if (r.problem == null) 3 * QUICK_LOOK else QUICK_LOOK)
        val have = first.mapTo(HashSet()) { it.id }
        return first + roster.filter { it.id !in have }.sortedWith(compareBy({ -look(it) }, { it.id })).take(WIDER)
    }

    /** The sets [s] could come with here: the player's own builds, the ones people run, else the proposed one. */
    private fun sets(s: Species): List<Pair<TeamSlot, Boolean>> {
        val own = b.ownedPool.filter { it.candidate.speciesId == s.id && it.candidate.source == BuildSource.OWNED_BUILD }.map { it.candidate.slot }
        if (own.isNotEmpty()) return own.map { it to true }
        return search.setsFor(s.id, rest).ifEmpty { listOf(b.proposed(s)) }.map { it to false }
    }

    /** [set] ready for this team: a free item, a Speed that fits the plan, and what it needs to stop the attacks in question. */
    private fun fitted(set: TeamSlot, own: Boolean): List<TeamSlot> {
        val mega = others.any { it.isMega }
        var s = if (set.item in heldItems || mega && set.item in b.megaStones) set.copy(item = null) else set
        if (!own) {
            val m = b.member(s) ?: return emptyList()
            val plan = if (plans.plan == SpeedPlan.NONE) plans.hint else plans.plan
            if (plan == SpeedPlan.TRICK_ROOM && !m.scarf && m.planSpeed < TRICK_ROOM_TOO_FAST && s.nature.minus != Stat.SPE)
                s = s.copy(nature = trickRoomNature(m), sp = speedToBulk(s.sp, 0, data.rules.maxSpPerStat))
        }
        if (!own) s = withoutRecharge(s)
        if (s.item == null) s = filler.withBestItem(s, others, needs, heldItems, mega)
        fun sense(x: TeamSlot) = if (own) x else b.sensible(on(x), place, readPlan = true)
        val out = arrayListOf(sense(s))
        if (own) return out
        val species = data.speciesById.getValue(s.speciesId!!)
        // Wide Guard where the attacks to stop hit both sides of the field.
        if (b.doubles && WIDE_GUARD !in s.moves && WIDE_GUARD in species.learnset && WIDE_GUARD !in b.bans.moves && focus.dangers.any { it.spread }) {
            val m = b.member(out[0])
            val at = m?.let { answerPlace(b, others + it, out[0], it) }
            if (at != null) out += out[0].copy(moves = out[0].moves.toMutableList().also { it[at] = WIDE_GUARD })
        }
        // The same Pokémon without a weather that works against the main one.
        val m = b.member(out[0])
        if (main != null && m != null && weatherClash(b, listOf(main.slot, m.slot), main)) {
            abilityIds(species).firstOrNull { it != out[0].ability && it !in FIELD_SETTER_ABILITIES && it !in data.notInChampionsAbilities }
                ?.let { ab -> out += repairSet(data, out[0].copy(ability = ab), SetContext(plans.plan, heldItems + b.bans.items, moves = b.usageFor(species.id)?.moves.orEmpty().associate { it.first.id to it.second }, rain = false, bannedMoves = b.bans.moves)) }
        }
        return out
    }

    /** [s] with four moves: a place its team rules emptied (a second Fake Out) goes to the next move people run on it. */
    private fun complete(s: TeamSlot): TeamSlot {
        if (s.moves.none { it == null }) return s
        val shares = b.builds.usageOf(s).moveShares
        val species = data.speciesById.getValue(s.speciesId!!)
        val choice = s.item in CHOICE_ITEMS
        var out = s
        for (p in s.moves.indices) if (out.moves[p] == null) {
            fun ok(id: String): Boolean {
                val mv = data.movesById[id] ?: return false
                return id in species.learnset && id !in out.moves && id != FAKE_OUT && id !in NEVER_SUGGESTED && id !in b.bans.moves && !misplacedMove(id, shares[id] ?: 0.0, null, s.item) &&
                    !(id in PROTECT_MOVES && out.moves.any { it in PROTECT_MOVES }) && (mv.category != "Status" || !choice && s.item != "assaultvest") && !unboostedMove(mv, s.item)
            }
            val next = shares.entries.sortedByDescending { it.value }.map { it.key }.firstOrNull(::ok) ?: attackFor(b, on(out), place, p)?.takeIf(::ok) ?: continue
            out = out.copy(moves = out.moves.toMutableList().also { it[p] = next })
        }
        return out
    }

    /** [s] without a move the app never suggests (Hyper Beam costs a turn): the next most used move takes its place, an attack if it can. */
    private fun withoutRecharge(s: TeamSlot): TeamSlot {
        var out = s
        for (p in s.moves.indices) {
            val old = s.moves[p]?.takeIf { it in NEVER_SUGGESTED } ?: continue
            val shares = b.builds.usageOf(s).moveShares
            val learnset = data.speciesById.getValue(s.speciesId!!).learnset
            val free = shares.entries.sortedByDescending { it.value }.mapNotNull { data.movesById[it.key] }.filter {
                it.id in learnset && it.id !in out.moves && it.id !in NEVER_SUGGESTED && it.id !in b.bans.moves && !misplacedMove(it.id, shares[it.id] ?: 0.0, null, s.item) &&
                    !(it.id in PROTECT_MOVES && out.moves.any { m -> m in PROTECT_MOVES })
            }
            val kind = data.movesById[old]?.category
            val next = free.firstOrNull { it.category == kind && it.type !in out.moves.mapNotNull { m -> data.movesById[m]?.takeIf { x -> x.category != "Status" }?.type } } ?: free.firstOrNull()
            out = out.copy(moves = out.moves.toMutableList().also { it[p] = next?.id })
        }
        return out
    }

    /** Whether anybody's usage is known: offline without it, nobody is held back for being rare. */
    private val ranked by lazy { b.swapPool.orEmpty().any { b.usageRank(it) != null } }

    /** What people bring comes first; a Pokémon hardly anyone plays needs a clearly better case. */
    private fun rank(id: String): Double = when (b.usageRank(id) ?: if (ranked) Int.MAX_VALUE else 100) {
        in 1..20 -> 2.5
        in 21..50 -> 1.2
        in 51..100 -> 0.0
        // Unranked: Heatran may still be right here, Simipour is a joke.
        else -> if (data.speciesById.getValue(id).baseStats.total < PLAIN_STATS) -5.0 else -2.0
    }

    /** Support the team has none of, as players value it beside a partner that wants a free turn. */
    private fun support(jobs: Set<Job>): Double = (if (!b.doubles) 0.0 else (if (Job.FAKE_OUT in jobs) 1.2 else 0.0) + (if (Job.REDIRECTION in jobs) 1.0 else 0.0)) + if (Job.INTIMIDATE in jobs) 0.8 else 0.0

    /** What the asked style gains from [m]: the setter it lacks counts most. */
    private fun style(m: Member): Double {
        fun lacks(role: Role) = others.none { role in it.roles }
        return when (r.style) {
            BuilderStyle.TRICK_ROOM -> if (Role.TRICK_ROOM in m.roles) (if (lacks(Role.TRICK_ROOM)) 3.0 else 0.0) else if (m.planSpeed <= SLOW_BASE_SPEED) 1.0 else -1.0
            BuilderStyle.TAILWIND -> if (Role.TAILWIND in m.roles && lacks(Role.TAILWIND)) 3.0 else 0.0
            BuilderStyle.BOTH -> (if (Role.TRICK_ROOM in m.roles && lacks(Role.TRICK_ROOM)) 3.0 else 0.0) + if (Role.TAILWIND in m.roles && lacks(Role.TAILWIND)) 3.0 else 0.0
            BuilderStyle.HYPER_OFFENSE -> if (m.support) -1.5 else if (m.planSpeed >= 90) 1.5 else 0.0
            BuilderStyle.WEATHER -> {
                val on = others.mapNotNull { FIELD_SETTER_ABILITIES[it.ability] }.firstOrNull { it.weather }
                if (on == null) (if (FIELD_SETTER_ABILITIES[m.ability]?.weather == true) 3.0 else 0.0) else 3.0 * (m.uses[on] ?: 0.0)
            }
            BuilderStyle.PERISH_SONG -> if ("perishsong" in m.moveIds || m.ability == "shadowtag") 4.0 else 0.0
            BuilderStyle.ANY, BuilderStyle.BALANCE -> 0.0
        }
    }

    /** The Pokémon players bring beside the main one: 1.5 for the most common partner, less further down. */
    private val partners by lazy { main?.let { m -> (b.context.usageFor(m.form.id) ?: b.context.usageFor(m.id))?.teammates }.orEmpty() }
    private fun partner(m: Member): Double = partners.indexOf(m.slot.speciesId).let { if (it < 0) 0.0 else 1.5 * (1 - minOf(it, 10) / 10.0) }

    /**
     * With no problem to solve and a team to judge, the points the player reads decide the order (0.79.0). Beside one or two Pokémon any strong
     * one adds many points, so there what helps the main one comes first.
     */
    private val pointsFirst = r.problem == null && others.size >= POINTS_FIRST_FROM

    /** Dondozo for a Commander Tatsugiri that has none beside it, and the other way round: what such a team needs before anything else. */
    private val lone by lazy { if (!b.doubles) null else others.firstOrNull { (it.slot.speciesId == DONDOZO || it.slot.ability == COMMANDER) && commanderPartner(it, others) == null } }
    private val otherHalf by lazy { lone?.let { if (it.slot.speciesId == DONDOZO) "tatsugiri" else DONDOZO } }
    private fun completes(c: Cand): Boolean = lone?.let { commanderPartner(it, listOf(c.m)) != null } == true

    /** What [gain] points weigh. With no problem to solve the team score decides a swap: one that costs points is no help. */
    private fun worth(gain: Double): Double = if (!replaces) 0.35 * minOf(gain, FULL_GAIN) else if (r.problem == null) gain else 0.35 * gain

    private fun candidate(s: TeamSlot, owned: Boolean): Cand? {
        val m = b.member(s) ?: return null
        // Beside another Mega, a Pokémon people play only as its Mega: Scrafty or Salamence without its stone (0.79.0: the strong ones too, as
        // the most points come first now). The player's own one may come, and says so among its catches.
        if (!owned && !m.isMega && (m.species.baseStats.total < PLAIN_STATS && b.megaOnly(m.id) || pointsFirst && b.usualMega(m.id) != null)) return null
        // Half of a Commander pair on the last place: nothing could complete it.
        if (b.doubles && rest.count { it.speciesId != null } == TEAM_SIZE - 1 && commanderBreak(null, m, others) != null) return null
        val read = reader.read(m)
        val gain = b.estimate(on(s)).total - before
        val hint = when (plans.hint) {
            SpeedPlan.TRICK_ROOM -> if (m.slow || Role.TRICK_ROOM in m.roles) 1.0 else if (m.planSpeed >= TRICK_ROOM_TOO_FAST) -1.0 else 0.0
            SpeedPlan.TAILWIND, SpeedPlan.FAST -> if (m.planSpeed >= 80 || Role.TAILWIND in m.roles) 0.5 else 0.0
            else -> 0.0
        }
        val value = 14 * read.help + 3 * read.also + (if (focus.dangers.isEmpty() && focus.foes.isEmpty()) 10 else 5) * read.fill + 3 * read.coverBack + 2.5 * read.modeHelp +
            worth(gain) + partner(m) + support(reader.jobs(m)) + rank(s.speciesId!!) + usageBonus(b.usageRank(s.speciesId)) + style(m) + hint - read.catches.sumOf { it.cost }
        return Cand(s, m, read, owned, gain, value)
    }

    /** Every candidate worth a look with its quick value, best first, one per species. */
    fun rough(wide: Boolean = true): List<Cand> = species(wide).readTogether(cancel) { sp ->
        sets(sp).flatMap { (s, own) -> fitted(s, own).map { if (own) it else complete(it) } }.distinct().filter { legal(it) }.mapNotNull { candidate(it, sp.id in b.ownedIds) }
    }.flatten().sortedWith(compareBy({ -it.value }, { it.slot.speciesId })).distinctBy { formKey(it.m.species) }

    /** A swap keeps the team's jobs: the only Fake Out user, redirector or screens setter goes only for one that does the same. */
    private fun legal(s: TeamSlot): Boolean {
        if (!replaces) return true
        if (b.bans.adds(slots[place], s)) return false
        val job = jobBreak(slots, place, s, b::member) ?: return true
        if (outName != null && job.startsWith("$outName is ")) onlyJob = job
        return false
    }

    /** What the member in this place does that nobody else on the team does, once it kept a Pokémon out. */
    @Volatile private var onlyJob: String? = null
    private val outName = if (replaces) b.member(slots[place])?.name else null

    private fun useful(c: Cand, best: Cand): Boolean =
        completes(c) || (c.read.help >= MIN_HELP || c.read.fill >= MIN_FILL || c.read.modeHelp > 0.3 || others.isEmpty()) && c.read.good.isNotEmpty() &&
            c.read.catches.none { it.weight == Weight.HEAVY } && c.final >= best.final - USEFUL_GAP && (!replaces || c.gain >= -MOST_COST) &&
            // Hardly anyone plays it: it has to make the team better, not only fill a job.
            (c.owned || !ranked || c.gain > 0.0 || c.slot.speciesId.let { b.usageRank(it!!) != null || it in partners })

    /** Whether [scored] already make a real choice, or as many were scored as a late choice may take. */
    private fun enough(scored: List<Cand>): Boolean {
        if (scored.size >= LATE_SCORES) return true
        val top = scored.filter { useful(it, it) }.maxByOrNull { it.final } ?: return false
        return scored.count { useful(it, top) } >= ENOUGH
    }

    fun choose(deadline: Long): BuilderChoice {
        if (r.ownedOnly && b.ownedIds.isEmpty()) return BuilderChoice(focus.title, null, emptyList(), "You asked for your own Pokémon only, and none is marked as yours yet")
        val all = rough()
        val leaders = (all.take(FINALISTS) + HelpKind.entries.flatMap { k -> all.filter { it.read.kind == k }.take(PER_KIND) } + all.sortedByDescending { it.estimate }.take(MOST_POINTS) + all.filter(::completes)).distinct()
            .sortedByDescending { it.value }.let { byValue ->
                // The strongest, then the best of every other kind: when the time runs out, the choice is still between different ways to help.
                val first = byValue.take(FIRST_SCORES)
                (first + byValue.filter { c -> first.none { it.read.kind == c.read.kind } }.distinctBy { it.read.kind } + byValue).distinct()
            }
        val base = b.score(slots, cancel).total
        val scored = leaders.readTogether(cancel, CORES, stop = { System.nanoTime() > deadline && enough(it) }) { c ->
            c.gain = b.score(on(c.slot)).total - base
            c.final = c.value - worth(c.estimate) + worth(c.gain)
            c
        }
        val timedOut = scored.size < leaders.size
        val ranked = scored.sortedWith(compareBy({ -it.final }, { it.slot.speciesId }))
        val strongest = ranked.firstOrNull { useful(it, it) }
        val good = (if (strongest == null) emptyList() else ranked.filter { it === strongest || useful(it, strongest) })
            .let { l -> if (pointsFirst) l.sortedWith(compareBy({ !completes(it) }, { -oneDecimal(it.gain).toDouble() }, { -it.final })) else l.sortedBy { !completes(it) } }
        val top = good.firstOrNull()
        // Else who helps best, then the best of every other kind, then the rest by value.
        val others = good.filter { it !== top }
        val kinds = if (pointsFirst) emptyList() else others.filter { it.read.kind != top?.read?.kind }.distinctBy { it.read.kind }.filter { it.final >= top!!.final - KIND_GAP }
        val order = kinds + others.filter { it !in kinds }
        val said = HashSet<String>()
        val picks = listOfNotNull(top?.let { pick(it, null, said) }) + order.map { pick(it, top, said) }
        val short = when {
            picks.size >= BuilderChoice.SHOWN || timedOut -> null
            picks.isEmpty() && onlyJob != null -> "$onlyJob, so it stays unless you pick another one yourself"
            picks.isEmpty() && r.ownedOnly -> "None of your own Pokémon helps here without costing the team more than it gives"
            picks.isEmpty() -> "No Pokémon helps here without costing the team more than it gives"
            r.ownedOnly -> "Only ${count(picks.size)} of your own Pokémon ${if (picks.size == 1) "makes" else "make"} sense here"
            else -> "Only ${count(picks.size)} Pokémon ${if (picks.size == 1) "makes" else "make"} sense here: the others cost the team more than they give"
        }
        return BuilderChoice(focus.title, picks.firstOrNull(), picks.drop(1), short, focus.alreadyFine, timedOut)
    }

    private fun count(n: Int) = listOf("no", "one", "two", "three").getOrElse(n) { "$n" }

    private fun pick(c: Cand, best: Cand?, said: MutableSet<String>): BuilderPick {
        val team = on(c.slot)
        val catches = c.read.catches.map { it.reason }.toMutableList()
        if (c.gain < -0.05 && replaces) {
            val lost = matchupFacts(b, slots, team, place).costLines.firstOrNull()?.let(::plainCost)
            catches.add(0, Reason("catch:cost", "Costs the team ${oneDecimal(-c.gain)} ${if (oneDecimal(-c.gain) == "1.0") "point" else "points"}" + (lost?.let { ": $it" } ?: ""), 0.0, Tone.WARN))
        } else if (c.gain < -0.05) catches.add(0, Reason("catch:cost", "Costs the team ${oneDecimal(-c.gain)} points for now", 0.0, Tone.WARN))
        val diff = best?.let { compare(c, it) }
        return BuilderPick(
            c.slot.speciesId!!, place, c.slot, c.read.kind, (if (completes(c)) listOf(Reason("good:pair", "Commander: with ${lone!!.name} beside it, all of Dondozo's stats go up by 2", 0.0, Tone.GOOD)) else emptyList()) + c.read.good, catches.take(CATCH_LINES), c.gain, team, c.owned,
            diff?.let { betterWhen(c, best, said) }, diff?.first.orEmpty(), diff?.second.orEmpty(),
        )
    }

    private fun foes(idx: Collection<Int>): List<String> = idx.sorted().map { b.threats[it].name }

    /** What [c] does better and worse than [best], in moves, foes, damage and Speed; never both empty. */
    private fun compare(c: Cand, best: Cand): Pair<List<String>, List<String>> {
        val better = ArrayList<String>()
        val worse = ArrayList<String>()
        val model = switchInModel(b)
        val d = focus.dangers.maxByOrNull { it.weight }
        if (d != null) {
            val mine = model.hit(d.foe, c.m, d.attack, terrain = switchTerrain(others + c.m)).top
            val its = model.hit(d.foe, best.m, d.attack, terrain = switchTerrain(others + best.m)).top
            val name = "${d.foe.name}'s ${d.attack.name}"
            if (its - mine >= 8) better += "Takes less from $name: ${pct(mine)} against ${pct(its)}"
            if (mine - its >= 8) worse += "Takes more from $name: ${pct(mine)} against ${pct(its)}"
        }
        // A mirror match sets nobody apart ("beats Incineroar, which Incineroar does not").
        val mirror = b.threats.indices.filter { b.threats[it].name == c.m.name || b.threats[it].name == best.m.name }.toSet()
        val gains = c.read.beaten - best.read.beaten - mirror
        val loses = best.read.beaten - c.read.beaten - mirror
        if (gains.isNotEmpty()) better += "Beats ${names(foes(gains))}, which ${best.m.name} does not"
        if (loses.isNotEmpty()) worse += "Does not beat ${names(foes(loses))}, which ${best.m.name} does"
        val mineJobs = support(c.m)
        val itsJobs = support(best.m)
        (mineJobs - itsJobs).takeIf { it.isNotEmpty() }?.let { better += "Brings ${names(it.toList())}" }
        (itsJobs - mineJobs).takeIf { it.isNotEmpty() }?.let { worse += "Has no ${names(it.toList())}".replace(" and ", " or ") }
        val room = plans.plan == SpeedPlan.TRICK_ROOM
        if (kotlin.math.abs(c.m.speed - best.m.speed) >= 15) {
            val faster = c.m.speed > best.m.speed
            val how = if (room) (if (faster) "Moves later under Trick Room" else "Moves sooner under Trick Room") else if (faster) "Faster" else "Slower"
            val line = "$how: Speed ${c.m.speed} against ${best.m.speed}"
            if (faster != room) better += line else worse += line
        }
        val points = c.gain - best.gain
        if (points >= 0.5) better += "Team score ${oneDecimal(points)} higher"
        if (points <= -0.5) worse += "Team score ${oneDecimal(-points)} lower"
        if (better.isEmpty() && worse.isEmpty()) better += "Does the same job: the choice is a matter of taste"
        return better.take(3) to worse.take(3)
    }

    private fun pct(x: Double) = Math.round(x).let { if (it == 0L) "nothing" else "up to $it%" }

    /** The support a Pokémon brings, by the names players see. */
    private fun support(m: Member): Set<String> = buildSet {
        if (Role.TRICK_ROOM in m.roles) add("Trick Room")
        if (Role.TAILWIND in m.roles) add("Tailwind")
        if (Role.FAKE_OUT in m.roles && b.doubles) add("Fake Out")
        if (Role.INTIMIDATE in m.roles) add("Intimidate")
        if (b.doubles && WIDE_GUARD in m.moveIds) add("Wide Guard")
        if (b.doubles) m.moves.firstOrNull { it.id == "followme" || it.id == "ragepowder" }?.let { add(it.name) }
        m.moves.filter { it.id in SCREEN_MOVES }.forEach { add(it.name) }
    }

    /** One sentence: the way it helps first, then the foes only it beats. [said] holds the ones used, so two picks never read the same. */
    private fun betterWhen(c: Cand, best: Cand, said: MutableSet<String>): String {
        val d = c.read.ways.filter { it.kind == c.read.kind }.maxByOrNull { it.strength * (it.danger?.weight ?: 1.0) }
        val foe = d?.foe?.name
        val attack = d?.danger?.let { "${it.foe.name}'s ${it.attack.name}" }
        // The most used foes only, by name: "and 3 more" tells nobody what to expect.
        val only = foes(c.read.beaten - best.read.beaten).filter { it != c.m.name && it != best.m.name }.take(3)
        val who = main?.name ?: "its partner"
        val extra = support(c.m) - support(best.m)
        val same = c.read.kind == best.read.kind
        val lines = buildList {
            if (same && only.isNotEmpty()) add("you expect ${names(only)}")
            if (same && extra.isNotEmpty()) add("you want ${names(extra.toList())} as well")
            when (c.read.kind) {
                HelpKind.SAFE -> if (attack != null) add("you want to bring it in on $attack and keep it healthy")
                HelpKind.HITS_BACK -> if (foe != null) add("you would rather take the hit and knock $foe out than switch around it")
                HelpKind.THREATENS -> if (foe != null) add("you want to put pressure on $foe instead of switching around it")
                HelpKind.BLOCKS -> if (attack != null || d != null) add("you want $who to stay in and keep attacking")
                HelpKind.FILLS -> if (only.isNotEmpty()) add("${names(only)} ${if (only.size == 1) "worries" else "worry"} you more${focus.about?.let { " than $it" } ?: ""}")
            }
            if (only.isNotEmpty()) add("you expect ${names(only)}")
            if (extra.isNotEmpty()) add("you want ${names(extra.toList())} on the team")
            if (c.m.speed != best.m.speed) add("you want a ${if (c.m.speed > best.m.speed) "faster" else "slower"} partner (Speed ${c.m.speed} against ${best.m.speed})")
            add("you like to play ${c.m.name} more: it does much the same job")
        }
        return "The better choice when " + (lines.firstOrNull { said.add(it) } ?: lines.last())
    }
}

internal fun oneDecimal(x: Double): String = String.format(java.util.Locale.ROOT, "%.1f", x)

/** A cost line of [matchupFacts] in plain words: "OHKOs" and "2HKO" written out. */
internal fun plainCost(line: String): String = plainKo(line.removePrefix("Loses: their ").removePrefix("Loses: ")).let { "it no longer beats $it" }

private val KO_VERB = Regex("""\b(O|\d+)HKOs ([^;,()]+)""")
private val KO_NOUN = Regex("""\b(an|a) (O|\d+)HKO with ([^;,()]+)""")

internal fun plainKo(text: String): String {
    fun n(s: String) = if (s == "O") 1 else s.toInt()
    return text.replace("can't KO it", "can't knock it out").replace("no KO", "no knock-out").replace(KO_VERB) { "knocks out ${it.groupValues[2].trim()} in ${hits(n(it.groupValues[1]))}" }
        .replace(KO_NOUN) { "a knock-out in ${hits(n(it.groupValues[2]))} with ${it.groupValues[3].trim()}" }
}

/**
 * The three-part choice for [place] (null: the first empty one, else the place that gains most within the limit). Locks, the main Pokémon,
 * the only speed setter and the change limit hold: a place that may not change says why and offers nothing.
 */
fun builderChoose(brain: DefaultTeamBrain, r: BuilderRequest, place: Int? = null, cancel: () -> Unit = {}): BuilderChoice =
    builderChoose(brain, r, place, CHOICE_BUDGET_MS, cancel)

internal fun builderChoose(b: DefaultTeamBrain, r: BuilderRequest, place: Int?, budgetMs: Long, cancel: () -> Unit): BuilderChoice {
    val end = System.nanoTime() + budgetMs * 1_000_000
    val slots = sixPlaces(r.slots)
    cancel()
    val at = place ?: slots.indexOfFirst { it.speciesId == null }.takeIf { it >= 0 }
    if (at != null) {
        if (at !in slots.indices) return BuilderChoice("Who fits your team next?", null, emptyList(), "There is no such place on the team")
        val why = if (slots[at].speciesId == null) null else whyStays(b, slots, at, r)
        if (why != null) return BuilderChoice("Who could take ${b.member(slots[at])?.name}'s place?", null, emptyList(), "$why. Unlock it or allow more changes to see other Pokémon here".takeIf { held(slots[at]) || r.limit == ChangeLimit.SETS } ?: "$why, so nothing replaces it")
        return Chooser(b, slots, at, r, cancel).choose(end)
    }
    val open = slots.indices.filter { whyStays(b, slots, it, r) == null }
    if (open.isEmpty()) {
        val text = if (r.limit == ChangeLimit.SETS) "Only sets may change, so no Pokémon can come in" else "Every Pokémon is locked or protected, so none can come in"
        return BuilderChoice("Who could join your team?", null, emptyList(), text)
    }
    // The place that gains most: a quick look with the used Pokémon only, then the full choice there.
    val order = open.map { i -> i to Chooser(b, slots, i, r, cancel).let { c -> c.rough(wide = false).maxOfOrNull { it.estimate + 4 * it.read.help - it.read.catches.sumOf { k -> k.cost } } ?: Double.NEGATIVE_INFINITY } }
        .sortedWith(compareBy({ -it.second }, { it.first })).map { it.first }
    // The quick look can point at a place where nobody pays off in the end: then the next one is tried, while there is time.
    var first: BuilderChoice? = null
    for (i in order) {
        val c = Chooser(b, slots, i, r, cancel).choose(end)
        // With no problem to solve a swap has to pay for itself: a place where the best one costs points is only the last resort.
        if (c.best != null && (r.problem != null || c.best.gain >= 0.0)) return c
        if (first == null || first.best == null && c.best != null) first = c
        if (System.nanoTime() > end) break
    }
    return first!!
}
