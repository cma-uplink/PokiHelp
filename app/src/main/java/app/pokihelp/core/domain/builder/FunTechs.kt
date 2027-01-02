package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.StatusRules
import app.pokihelp.core.domain.brain.AFTER_YOU
import app.pokihelp.core.domain.brain.BEAT_UP
import app.pokihelp.core.domain.brain.DECORATE
import app.pokihelp.core.domain.brain.DONDOZO
import app.pokihelp.core.domain.brain.DRAGON_CHEER
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FAKE_OUT
import app.pokihelp.core.domain.brain.HAND_UP_FAIR
import app.pokihelp.core.domain.brain.HandUp
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.PROTECT_MOVES
import app.pokihelp.core.domain.brain.RAGE_FIST
import app.pokihelp.core.domain.brain.SIMPLE_BEAM
import app.pokihelp.core.domain.brain.SKILL_SWAP
import app.pokihelp.core.domain.brain.SPEED_SWAP
import app.pokihelp.core.domain.brain.STAGED
import app.pokihelp.core.domain.brain.STEELY_SPIRIT
import app.pokihelp.core.domain.brain.Stages
import app.pokihelp.core.domain.brain.TeamSearch
import app.pokihelp.core.domain.brain.WEAKNESS_POLICY
import app.pokihelp.core.domain.brain.beats
import app.pokihelp.core.domain.brain.cellsIn
import app.pokihelp.core.domain.brain.duelWeather
import app.pokihelp.core.domain.brain.handUpFrom
import app.pokihelp.core.domain.brain.ownSetUp
import app.pokihelp.core.domain.brain.stapleMove
import app.pokihelp.core.domain.brain.usualFirst
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.domain.damage.powderBlock
import app.pokihelp.core.domain.damage.priorityLands
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies

/*
 * Fun techs (0.80.0): plans few people expect, each with the Pokémon that pull it off, what to do on each turn, what it wins and what stops
 * it. Every number is worked out here against the Top N. One that wins little stays on the list and says so ([FunTech.works]).
 */

/**
 * One tech. [slots]: the sets it needs, those of the plan locked, so the builder fills in the rest around them. [star]: the place in [slots] of the one it is for.
 * [does]: what it achieves; [turns]: what to do, in order; [gain]: what it wins, in real numbers; [stops]: what stops it; [also]: others that
 * can do the same job (species ids). [works]: false when it wins too little to count on.
 */
data class FunTech(
    val id: String, val name: String, val does: String, val slots: List<TeamSlot>, val star: Int, val turns: List<String>, val gain: String, val stops: String,
    val also: List<String> = emptyList(), val works: Boolean = true,
)

/** What a tech wins: [after] of the Top N with it, [before] without. [say]: the line the player reads. */
private class Worth(val after: Int, val before: Int, val say: String, val enough: Boolean)

/** A share of the Top N a tech has to add, and how much it has to win in all, to count as a plan. */
private const val TECH_ADDS = 0.15
private const val TECH_BEATS = 0.4
private const val TECH_KOS = 0.25
private const val ALSO_SHOWN = 4

/** Every tech this regulation allows, the ones that work first, then by what they win. CPU work: off the main thread; [cancel] throws to stop. */
fun funTechs(b: DefaultTeamBrain, cancel: () -> Unit = {}): List<FunTech> =
    if (!b.doubles || b.threats.isEmpty()) emptyList() else TechBook(b, cancel).all().sortedBy { !it.works }

/** Kept for the brain they were worked out with: the page opens with them at once, and a saved team knows its tech. */
@Volatile private var techsKept: Pair<java.lang.ref.WeakReference<DefaultTeamBrain>, List<FunTech>>? = null
internal fun techsOf(b: DefaultTeamBrain, cancel: () -> Unit = {}): List<FunTech> =
    techsKept?.takeIf { it.first.get() === b }?.second ?: funTechs(b, cancel).also { techsKept = java.lang.ref.WeakReference(b) to it }

/** The techs that count, done with Pokémon of [team] and at most one more: theirs are their own sets, changed only as far as the tech needs. */
internal fun ownTechs(b: DefaultTeamBrain, team: List<TeamSlot>, cancel: () -> Unit = {}): List<FunTech> =
    TechBook(b, cancel, team.filter { it.speciesId != null }).all().filter { it.works && it.slots.size > 1 }

/** Up to three teams of six with [t] in them: its own sets come back as the plan has them, an empty move place too (Last Resort with two moves). */
fun finishTech(builder: TeamBuilder, r: BuilderRequest, t: FunTech, cancel: () -> Unit = {}, onProgress: (BuilderProgress) -> Unit = {}): FinishedTeams {
    val found = builder.finish(r, cancel, onProgress)
    val short = t.slots.filter { s -> s.moves.any { it == null } }
    // How to play it is the tech itself, not the pair most other games start with.
    val turns = t.turns.withIndex().joinToString(" ") { (i, x) -> "Turn ${i + 1}: $x." }
    val told = found.copy(teams = found.teams.map { if (it.surprise != null) it else it.copy(plays = "${it.plays.substringBefore(": ")}. $turns") })
    if (short.isEmpty()) return told
    return told.copy(teams = told.teams.map { team ->
        val slots = team.slots.map { s -> short.firstOrNull { it.speciesId == s.speciesId }?.let { s.copy(moves = it.moves) } ?: s }
        team.copy(slots = slots, score = builder.scoreOf(slots, emptyList(), cancel))
    })
}

private class TechBook(val b: DefaultTeamBrain, val cancel: () -> Unit, private val team: List<TeamSlot> = emptyList()) {
    /** The team's Pokémon by the form they fight in. */
    private val mine: Map<String, TeamSlot> = team.associateBy { battleSpecies(b.data, it)?.id ?: it.speciesId.orEmpty() }
    private val data = b.data
    private val search = TeamSearch(b)
    private val n = b.threats.size
    private val rosterIds = b.roster.mapTo(HashSet()) { it.id }

    /** How a set is changed for its part: the [moves] and the rest of it that the plan needs; [fast], [slow]: its Speed; [hard]: full points in the attack it uses. */
    private class Part(
        val moves: List<String> = emptyList(), val item: String? = null, val ability: String? = null, val fast: Boolean = false, val slow: Boolean = false, val hard: Boolean = false,
        val only: Boolean = false,
    )

    /** One way to do a tech. */
    private class Way(val slots: List<TeamSlot>, val ms: List<Member>, val worth: Worth)

    private fun name(id: String) = data.movesById[id]?.name ?: id
    private fun learners(move: String): List<Species> = b.roster.filter { move in it.learnset }
    private fun known(id: String) = data.speciesById[id]?.let { s -> (if (s.isMega) s.baseSpecies else s.id) in rosterIds && s.id !in b.bans.pokemon } == true

    /** [id] (a species or Mega form) as players run it, changed for [p]; null when it can't play that part here. */
    private fun part(id: String, p: Part): TeamSlot? {
        if (!known(id)) return null
        cancel()
        val me = mine[id]?.let(b::member)
        val own = mine[id]?.takeIf { it.moves.any { m -> m != null } }
        val usual = own ?: search.setsFor(id, emptyList(), usual = true).firstOrNull() ?: return null
        val species = data.speciesById[usual.speciesId] ?: return null
        if (p.moves.any { it !in species.learnset || it in b.bans.moves } || p.ability != null && p.ability !in abilityIds(species) || p.item != null && (p.item !in data.itemsById || p.item in b.bans.items)) return null
        val moves: MutableList<String?> = if (p.only) MutableList(4) { p.moves.getOrNull(it) } else usual.moves.toMutableList().also { while (it.size < 4) it += null }
        if (!p.only) for (mv in p.moves) if (mv !in moves) {
            // An empty place, else the last one in use that is no part of the plan, no Protect and not its last attack.
            val at = moves.indexOf(null).takeIf { it >= 0 } ?: moves.indexOf("trickroom").takeIf { it >= 0 && p.fast }
                ?: moves.indices.reversed().firstOrNull { i -> (own == null || me == null || i !in own.keep && !stapleMove(b, b.membersOf(team), own, me, i)) && moves[i] !in p.moves && moves[i] !in PROTECT_MOVES && (attack(moves[i]) == null || moves.count { attack(it) != null } > 1) }
                ?: moves.indices.reversed().firstOrNull { moves[it] !in p.moves } ?: return null
            moves[at] = mv
        }
        val mega = data.speciesById[id]?.isMega == true
        // Stuck in one move is no plan, and the stone is for the one who was asked for as its Mega.
        val item = p.item ?: usual.item?.takeUnless { it.startsWith("choice") || it in b.megaStones && !mega }
        var s = usual.copy(moves = moves, item = item, ability = p.ability ?: usual.ability, keep = p.moves.map { moves.indexOf(it) }.toSet())
        if (p.fast || p.slow || p.hard) s = spread(s, p)
        return s.copy(locks = SlotLocks(pokemon = true, item = p.item != null || mega, ability = p.ability != null, nature = p.slow || p.fast, points = p.slow || p.fast))
    }
    private fun attack(id: String?): Move? = id?.let(data.movesById::get)?.takeIf { it.category != "Status" }

    private fun spread(s: TeamSlot, p: Part): TeamSlot {
        val max = data.rules.maxSpPerStat
        val left = data.rules.maxSpTotal - 2 * max
        val physical = b.member(s)?.physical ?: return s
        fun sp(hp: Int, atk: Int, spe: Int) = Stats(hp, if (physical) atk else 0, 0, if (physical) 0 else atk, 0, spe)
        return when {
            p.fast -> s.copy(nature = if (physical) Nature.JOLLY else Nature.TIMID, sp = sp(left, max, max))
            p.slow -> s.copy(nature = if (physical) Nature.BRAVE else Nature.QUIET, sp = sp(max, max, 0).let { it.copy(def = left) })
            else -> s.copy(nature = if (physical) Nature.ADAMANT else Nature.MODEST, sp = sp(max, max, 0).let { it.copy(def = left) })
        }
    }

    // --- What a tech wins

    private fun enough(after: Int, before: Int, total: Double) = after - before >= TECH_ADDS * n && after >= total * n
    private fun duels(after: Int, before: Int, with: String = "") = Worth(after, before, "Beats $after of the top $n$with, $before without it", enough(after, before, TECH_BEATS))

    /** The raise [star] gets from the others, in its duels. */
    private fun raised(ms: List<Member>, star: Int, want: (HandUp) -> Boolean, room: Boolean = false): Worth? {
        val up = ms[star].handUpFrom(ms)?.takeIf { !it.own && want(it) } ?: return null
        val cost = if (up.cost > 0.005) ". It costs ${ms[star].name} about ${Math.round(up.cost * 100)}% of its HP" else ""
        val after = ms[star].cellsRaised(up.stages)?.get(if (room) 1 else 0)?.count(::beats) ?: return null
        return duels(after, ms[star].cells.count(::beats)).let { Worth(it.after, it.before, it.say + cost, it.enough && up.cost <= HAND_UP_FAIR) }
    }
    private fun staged(m: Member, by: Map<Stat, Int>): Int = m.cellsRaised(Stages(IntArray(STAGED.size) { by[STAGED[it]] ?: 0 }))?.get(0)?.count(::beats) ?: 0

    private fun hit(a: Member, foe: Member, move: Move, boost: Map<Stat, Int> = emptyMap(), field: (Field) -> Field = { it }): MoveDamage =
        calcMoveDamage((if (foe.ability == "intimidate") a.attackerIntimidated else a.attacker).let { x -> x.copy(boosts = x.boosts + boost.mapValues { (s, v) -> ((x.boosts[s] ?: 0) + v).coerceIn(-6, 6) }) },
            foe.defender, move, field(Field(doubles = true, weather = duelWeather(a, foe))), data.typeChart)
    private fun sure(d: MoveDamage) = d.effectiveness > 0 && !d.holdsOn && d.min >= d.defenderHp
    private fun kos(a: Member, move: Move, boost: Map<Stat, Int> = emptyMap(), field: (Field) -> Field = { it }, foes: List<Member> = b.threats) = foes.count { sure(hit(a, it, move, boost, field)) }

    /** The foes [m]'s sleep move can put to sleep before they move, at [speed]. */
    private fun sleeps(m: Member, move: Move, speed: Int): Int = b.threats.count { f ->
        speed > f.speed && StatusRules.allowed(Status.SLEEP, f.types, f.ability) && powderBlock(move, f.types, f.ability, f.slot.item, m.ability) == null && f.ability != "goodasgold"
    }

    // --- The ways to do one

    /**
     * The first way among [choices] (one list of sets per Pokémon of the plan, the best known first) that wins enough, else the one that wins most:
     * at most one Mega, every item once. [worth] says what it wins, null when it doesn't work.
     */
    private fun best(choices: List<List<TeamSlot>>, worth: (List<Member>) -> Worth?): Way? {
        var ways: List<List<TeamSlot>> = listOf(emptyList())
        for (c in choices) ways = ways.flatMap { w -> c.mapNotNull { s -> together(w, s) } }
        // On a team: at least one of its own, at most one more, and those with the most of its own first.
        if (team.isNotEmpty()) {
            val ids = team.mapTo(HashSet()) { it.speciesId }
            val stone = team.any { it.item in b.megaStones }
            ways = ways.filter { w ->
                val new = w.filter { it.speciesId !in ids }
                new.size <= 1 && new.size < w.size && (!stone || new.none { it.item in b.megaStones })
            }.sortedByDescending { w -> w.count { it.speciesId in ids } }
        }
        val all = ways.asSequence().mapNotNull { w ->
            cancel()
            val ms = w.map { b.member(it) ?: return@mapNotNull null }
            worth(ms)?.let { Way(w, ms, it) }
        }
        val weak = ArrayList<Way>()
        for (w in all) if (w.worth.enough) return w else weak += w
        return weak.maxWithOrNull(compareBy({ it.worth.after - it.worth.before }, { it.worth.after }))
    }

    private fun together(w: List<TeamSlot>, s: TeamSlot): List<TeamSlot>? {
        val num = data.speciesById[s.speciesId]?.num
        if (w.any { data.speciesById[it.speciesId]?.num == num } || s.item in b.megaStones && w.any { it.item in b.megaStones }) return null
        val held = w.mapNotNullTo(HashSet()) { it.item }
        if (s.item != null && s.item !in held) return w + s
        if (s.locks.item) return null
        return w + s.copy(item = freeItem(b, s, held, choice = false))
    }

    /** The sets of [ids] for [p]. On a team, its own come first, also one the list doesn't name that knows the move that helps a partner, or learns it and is no attacker. */
    private fun parts(ids: List<String>, p: Part): List<TeamSlot> {
        if (team.isEmpty()) return ids.mapNotNull { part(it, p) }
        val own = mine.keys.filter { id -> id in ids || p.moves.any { it in HELPS } && p.ability == null && p.item == null && mine.getValue(id).let { s ->
            s.moves.containsAll(p.moves) || b.member(s)?.support == true && data.speciesById[s.speciesId]?.learnset?.containsAll(p.moves) == true
        } }
        return (own + ids.filter { it !in own }).mapNotNull { part(it, p) }
    }

    private fun tech(
        id: String, name: String, does: String, star: Int, choices: List<List<TeamSlot>>, turns: (List<String>) -> List<String>, stops: (List<String>) -> String,
        also: (List<Member>) -> List<Species> = { emptyList() }, worth: (List<Member>) -> Worth?,
    ): FunTech? {
        if (choices.any { it.isEmpty() }) return null
        val w = best(choices, worth) ?: return null
        val names = w.ms.map { it.name }
        fun fill(t: String) = names.foldIndexed(t) { i, s, nm -> s.replace("{$i}", nm) }
        val used = w.ms.mapTo(HashSet()) { it.species.num }
        val others = also(w.ms).filter { it.num !in used && it.id !in b.bans.pokemon }.distinctBy { it.num }.sortedWith(compareBy({ b.usageRank(it.id) ?: Int.MAX_VALUE }, { it.id })).take(ALSO_SHOWN)
        return FunTech(id, name, fill(does), w.slots, star, turns(names).map { it.replace(EVOLVES, "$1 Mega Evolves") }, w.worth.say, stops(names), others.map { it.id }, w.worth.enough)
    }

    private val swappers = listOf("alakazam", "alakazammega", "raichualola", "emolga")
    private val guides = listOf("clefable", "indeedeef", "sinistcha", "volcarona", "maushold")

    fun all(): List<FunTech> = listOfNotNull(
        tech("speedswap", "Fast Eruption", "{1} moves first and hits both foes at full power.", 1,
            listOf(parts(swappers, Part(listOf(SPEED_SWAP), fast = true)), parts(listOf("torkoal", "cameruptmega"), Part(listOf("eruption"), slow = true))),
            { (g, t) -> listOf("$g uses Speed Swap on $t", "$t uses Eruption while its HP is full") }, { (g, t) -> "Taunt on $g, rain, Wide Guard, or a hit on $t first: Eruption is weaker with less HP" },
            { learners(SPEED_SWAP) }) { ms -> raised(ms, 1, { it.move.id == SPEED_SWAP }) },
        tech("afteryou", "After You", "{1} moves right after its fast partner, before both foes.", 1,
            listOf(parts(listOf("lopunny", "lopunnymega", "indeedee", "maushold"), Part(listOf(AFTER_YOU), fast = true)), parts(listOf("torkoal", "cameruptmega", "rhyperior"), Part(hard = true))),
            { (g, t) -> listOf("$g uses After You on $t, and $t attacks at once", "Do it again next turn: it lasts one turn each time") }, { (g, t) -> "Taunt or Fake Out on $g, and Wide Guard against $t" },
            { learners(AFTER_YOU) }) { ms -> raised(ms, 1, { it.move.id == AFTER_YOU }) },
        tech("instruct", "Twice in one turn", "{1} attacks two times in the same turn.", 1,
            listOf(parts(listOf("oranguru"), Part(listOf("instruct", "trickroom"), slow = true)), parts(listOf("torkoal"), Part(listOf("eruption"), slow = true)) + parts(listOf("conkeldurr", "rhyperior", "crabominable"), Part(slow = true))),
            { (g, t) -> listOf("$g uses Trick Room", "$t attacks first, then $g uses Instruct, and $t attacks again") }, { (g, t) -> "Taunt on $g before Trick Room is up, and a knockout on $t" }) { ms -> twice(ms[1]) },
        tech("simplebeam", "Super Dondozo", "All of Dondozo's stats go up by 4 instead of 2.", 1,
            listOf(parts(listOf("latios", "audino", "grumpig"), Part(listOf(SIMPLE_BEAM), fast = true)), parts(listOf(DONDOZO), Part()), parts(listOf("tatsugiri"), Part(ability = "commander"))),
            { (g, d, t) -> listOf("$g uses Simple Beam on $d", "Swap $g for $t: it goes into $d's mouth") }, { (_, d) -> "Haze, Clear Smog, Roar, and a strong hit on $d before $TATSU comes in" },
            { learners(SIMPLE_BEAM) }) { ms -> raised(ms, 1, { it.third != null }) },
        tech("ragefist", "Angry Rage Fist", "{1}'s Rage Fist goes from 50 to 250 power in one turn.", 1,
            listOf(parts(listOf("whimsicott", "weavile", "maushold"), Part(listOf(BEAT_UP), fast = true)), parts(listOf("annihilape"), Part(listOf(RAGE_FIST)))),
            { (g, t) -> listOf("$g uses Beat Up on $t: four light hits, and each one adds 50 power to Rage Fist", "$t uses Rage Fist, and it stays this strong") }, { (_, t) -> "Normal types, Protect, and swapping $t out, which takes the power away" },
            { learners(BEAT_UP) }) { ms -> raised(ms, 1, { it.stages.hits > 0 }) },
        tech("beatup", "Four times angry", "{1}'s Attack goes up by 4 in one turn.", 1,
            listOf(parts(listOf("whimsicott", "weavile", "maushold"), Part(listOf(BEAT_UP), fast = true)), parts(listOf("terrakion", "gallade", "lucario", "cobalion"), Part(ability = "justified"))),
            { (g, t) -> listOf("$g uses Beat Up on $t: every hit raises its Attack", "$t attacks, best with a move that hits both foes") }, { (_, t) -> "Intimidate, Haze, Will-O-Wisp, and a faster knockout on $t" },
            { b.roster.filter { "justified" in abilityIds(it) } }) { ms -> raised(ms, 1, { it.move.id == BEAT_UP }) },
        tech("skillswap", "Lend Pure Power", "{1} hits twice as hard with an ability it borrows.", 1,
            listOf(parts(listOf("medicham"), Part(listOf(SKILL_SWAP), ability = "purepower", fast = true)), parts(listOf("regigigas", "rampardos", "garchomp", "terrakion", "dragonite", "excadrill", "baxcalibur"), Part())),
            { (g, t) -> listOf("$g uses Skill Swap on $t", "$t attacks with double Attack until it leaves the field") }, { (_, t) -> "Intimidate, Will-O-Wisp, and swapping $t out, which gives the ability back" }) { ms -> raised(ms, 1, { it.stages.ability != null }) },
        tech("freegigas", "Wake up Regigigas", "Regigigas loses Slow Start and fights at full strength at once.", 1,
            listOf(parts(listOf("whimsicott"), Part(listOf("worryseed"))), parts(listOf("regigigas"), Part())),
            { (g, t) -> listOf("$g uses Worry Seed on $t, and Prankster makes it go first", "$t attacks the same turn") }, { (g, t) -> "Taunt on $g, and Ghost types against the Normal moves of $t" },
            { (learners("worryseed") + learners(SKILL_SWAP) + learners(SIMPLE_BEAM)).filter { it.id != "regigigas" } }) { ms -> ms[1].liftedCells?.let { duels(it.count(::beats), ms[1].cells.count(::beats)) } },
        tech("contrary", "Charm your own bird", "Charm raises {1}'s Attack by 2 instead of lowering it.", 1,
            listOf(parts(listOf("whimsicott"), Part(listOf("charm"))), parts(listOf("staraptormega", "malamarmega"), Part())),
            { (g, t) -> listOf("$t Mega Evolves, and $g uses Charm on it", "$t attacks: Close Combat now raises its Defense and Sp. Def too") }, { (g, t) -> "Haze, Unaware, and a knockout on $t before it moves" }) { ms -> raised(ms, 1, { it.stages.of(Stat.ATK) > 0 }) },
        tech("angerpoint", "Make Tauros angry", "{1}'s Attack goes to the maximum in one turn.", 1,
            listOf(parts(listOf("froslass", "glalie"), Part(listOf("frostbreath"))) + parts(listOf("machamp", "pinsir", "grapploct"), Part(listOf("stormthrow"))), parts(listOf("tauros", "taurospaldeacombat", "krookodile", "camerupt"), Part(ability = "angerpoint"))),
            { (g, t) -> listOf("$g hits $t with a move that is always a critical hit", "$t attacks with +6 Attack") }, { (_, t) -> "Intimidate takes only one step off; Haze, Protect and a fast knockout on $t stop it" },
            { b.roster.filter { "angerpoint" in abilityIds(it) } }) { ms -> raised(ms, 1, { it.stages.of(Stat.ATK) >= 6 }) },
        tech("policy", "Set off the Policy", "A light hit from its partner raises {1}'s Attack and Sp. Atk by 2.", 1,
            listOf(parts(listOf("farigiraf", "garchomp", "incineroar"), Part(listOf("bulldoze"))), parts(listOf("tyranitar", "gholdengo", "heatran", "metagross", "archaludon"), Part(item = WEAKNESS_POLICY))),
            { (g, t) -> listOf("$g uses Bulldoze: it hits $t and both foes", "$t attacks with +2 in both attacks") }, { (_, t) -> "Knock Off, which takes the Weakness Policy, Haze, and Ground attacks on $t" }) { ms -> raised(ms, 1, { it.taker.slot.item == WEAKNESS_POLICY }) },
        tech("lightningrod", "Feed the Lightning Rod", "{0} hits both foes, and {1} takes no damage and gets stronger each time.", 1,
            listOf(parts(listOf("rotomwash", "jolteon", "eelektross", "ampharos", "bellibolt"), Part(listOf("discharge"))), parts(listOf("sceptilemega"), Part()) + parts(listOf("manectric", "raichu"), Part(ability = "lightningrod"))),
            { (g, t) -> listOf("$g uses Discharge: $t gets +1 Sp. Atk", "Go on: every Discharge adds one more") }, { "Ground types, Wide Guard, and foes that hit before the second turn" }) { ms -> raised(ms, 1, { it.cost == 0.0 && it.move.type == "Electric" }) },
        tech("decorate", "Sugar rush", "{1} gets +2 Attack and +2 Sp. Atk from its partner.", 1,
            listOf(parts(listOf("alcremie"), Part(listOf(DECORATE), fast = true)), parts(listOf("dragonite", "garchomp", "sneasler", "dragapult", "hydreigon", "basculegion"), Part(listOf("protect")))),
            { (g, t) -> listOf("$g uses Decorate on $t, and $t protects itself", "$t attacks with +2") }, { (g, t) -> "Taunt or Fake Out on $g, Haze, and two attacks on $t" }) { ms -> raised(ms, 1, { it.move.id == DECORATE }) },
        tech("dragoncheer", "Always a critical hit", "Every attack of {1} is a critical hit.", 1,
            listOf(parts(listOf("latias", "altaria", "milotic", "goodra"), Part(listOf(DRAGON_CHEER))), parts(listOf("hydreigon", "regidrago", "garchomp", "dragapult", "dragonite", "latios"), Part(listOf("protect"), item = "scopelens"))),
            { (g, t) -> listOf("$g uses Dragon Cheer, and $t protects itself", "$t attacks: critical hits ignore Intimidate and raised defenses") }, { (_, t) -> "Shell Armor, Fairy types, and a knockout on $t" },
            { learners(DRAGON_CHEER) }) { ms -> raised(ms, 1, { it.move.id == DRAGON_CHEER }) },
        tech("bellydrum", "Belly Drum behind a friend", "{1} gets maximum Attack while its partner takes the hits.", 1,
            listOf(parts(guides, Part(listOf("followme"))) + parts(guides, Part(listOf("ragepowder"))), parts(listOf("azumarill"), Part(listOf("bellydrum", "aquajet"), item = "sitrusberry", ability = "hugepower", hard = true))),
            { (g, t) -> listOf("$g pulls every attack to itself, and $t uses Belly Drum", "$t uses Aqua Jet, which goes first") },
            { (g, _) -> "Attacks that hit both, Taunt, Armor Tail and Psychic Terrain. It pays half its HP" + if (g == "Indeedee-F") ", and Indeedee's own Psychic Terrain blocks Aqua Jet" else "" },
            { learners("followme") + learners("ragepowder") }) { ms -> drum(ms) },
        tech("costar", "Copycat Flamigo", "Flamigo comes in with the +6 Attack of its partner.", 2,
            listOf(parts(listOf("clefable", "sinistcha", "volcarona"), Part(listOf("followme"))) + parts(listOf("sinistcha", "volcarona"), Part(listOf("ragepowder"))), parts(listOf("azumarill"), Part(listOf("bellydrum", "aquajet"), item = "sitrusberry", ability = "hugepower", hard = true)), parts(listOf("flamigo"), Part(ability = "costar"))),
            { (g, t, c) -> listOf("$g pulls the attacks, and $t uses Belly Drum", "Swap $g for $c: Costar copies $t's +6", "Both attack with +6") }, { (_, t) -> "A knockout on $t before the swap, Haze, and Intimidate" }) { ms -> duels(staged(ms[2], mapOf(Stat.ATK to 6)), ms[2].cells.count(::beats)) },
        tech("shedtail", "Safe set-up", "{1} comes in behind a Substitute and gets a free turn to set up.", 1,
            listOf(parts(listOf("sceptile", "heliolisk", "orthworm"), Part(listOf("shedtail"))), parts(listOf("dragonite", "gyarados", "salamence", "altaria", "baxcalibur"), Part(listOf("dragondance"))) + parts(listOf("volcarona"), Part(listOf("quiverdance")))),
            { (g, t) -> listOf("$g uses Shed Tail, and $t comes in behind a Substitute", "$t sets up", "$t attacks with the Substitute still there") }, { "Taunt, sound moves and Dragapult's Infiltrator, which go through a Substitute" },
            { learners("shedtail") }) { ms -> ms[1].moves.firstNotNullOfOrNull { m -> ms[1].ownSetUp(m)?.let { ms[1].cellsRaised(it) } }?.let { duels(it[0].count(::beats), ms[1].cells.count(::beats)) } },
        tech("lastresort", "Two moves are enough", "Last Resort works from the second turn on, and it hits Ghost types too.", 0,
            listOf(parts(listOf("kangaskhan"), Part(listOf(FAKE_OUT, "lastresort"), item = "silkscarf", ability = "scrappy", hard = true, only = true))),
            { (k) -> listOf("$k uses Fake Out", "$k uses Last Resort every turn: it has no other move to use first") }, { "Rock and Steel types, Protect, and Armor Tail against Fake Out" }) { ms -> big(ms[0], "lastresort", "Ghost types too") },
        tech("sunsleep", "Sleep in the sun", "In the sun {1} is twice as fast and puts foes to sleep first.", 1,
            listOf(parts(listOf("charizardmegay", "torkoal", "ninetales"), Part()), parts(listOf("venusaur", "vileplume", "victreebel"), Part(listOf("sleeppowder"), ability = "chlorophyll"))),
            { (g, t) -> listOf("$g brings the sun", "$t uses Sleep Powder on the bigger threat while $g attacks the other") }, { "Grass types, Safety Goggles, other weather, and a miss: it hits 75% of the time" }) { ms -> sun(ms) },
        tech("gravity", "Hypnosis that never misses", "Under Gravity, Hypnosis hits every time instead of 60%.", 1,
            listOf(parts(listOf("metagross", "clefable", "farigiraf", "porygonz"), Part(listOf("gravity"))), parts(listOf("gengar", "gardevoir", "delphox", "espathra", "ninetales"), Part(listOf("hypnosis"), fast = true))),
            { (g, t) -> listOf("$g uses Gravity", "$t uses Hypnosis on one foe each turn, for five turns") }, { (g, _) -> "Taunt, Lum Berry, Misty or Electric Terrain, and a knockout on $g first" },
            { learners("gravity").filter { "hypnosis" in it.learnset } }) { ms -> gravity(ms[1]) },
        tech("boom", "Boom beside a Ghost", "{0} hits both foes with Explosion, and {1} takes nothing.", 0,
            listOf(parts(listOf("metagross", "regirock", "glimmora", "golem", "forretress", "regieleki"), Part(listOf("explosion"), hard = true)), parts(listOf("gholdengo", "basculegion", "dragapult", "gengar", "froslass"), Part())),
            { (g, t) -> listOf("$g uses Explosion: $t is a Ghost type, so it is safe", "$t plays on with a fresh partner") }, { "Ghost types, Protect, Wide Guard, and Rock and Steel types that take less" }) { ms -> boom(ms) },
        tech("perish", "Nobody leaves", "Both foes are held in until Perish Song takes them.", 0,
            listOf(parts(listOf("gengarmega"), Part(listOf("perishsong", "protect"))), parts(listOf("incineroar", "politoed", "sinistcha"), Part())),
            { (g, t) -> listOf("$g Mega Evolves and uses Perish Song", "Both stay and protect themselves as much as they can", "The same again: the count goes on", "Swap both out: the foes chose while $g still held them, so they faint") }, { "Ghost types, who can always leave, Taunt, and a knockout on Mega Gengar" }) { _ -> perish() },
        tech("steely", "Steel choir", "{1}'s Steel attacks hit half as hard again.", 1,
            listOf(parts(listOf("perrserker"), Part(listOf(FAKE_OUT), ability = STEELY_SPIRIT)), parts(listOf("metagrossmega", "metagross", "kingambit", "gholdengo", "archaludon", "excadrill"), Part())),
            { (g, t) -> listOf("$g uses Fake Out while $t attacks", "$t goes on attacking with its Steel moves") }, { (g, _) -> "Fire, Water and Steel types, and a knockout on $g" }) { ms -> steel(ms) },
        tech("noguard", "Zap Cannon can't miss", "A 120 power attack that always hits and always paralyzes.", 0,
            listOf(parts(listOf("raichumegay"), Part(listOf("zapcannon")))),
            { (r) -> listOf("$r Mega Evolves and uses Zap Cannon", "What is left of the foe is paralyzed and slow") }, { "Ground types, Lightning Rod, and every attack on it always hits too" }) { ms -> big(ms[0], "zapcannon", "and paralyzes what is left") },
        tech("specs", "Fastest hit in the game", "{0} moves before everything and hits hard at once.", 0,
            listOf(parts(listOf("regieleki"), Part(listOf("thunderbolt", "voltswitch", "electroweb", "ancientpower"), item = "choicespecs", fast = true, only = true))),
            { (r) -> listOf("$r uses Thunderbolt, before any foe", "Swap it out when a Ground type comes in") }, { "Ground types, Lightning Rod, priority moves, and being stuck in one move" }) { ms -> data.movesById["thunderbolt"]?.let { m -> ko(kos(ms[0], m), b.threats.count { sure(calcMoveDamage(ms[0].attacker.copy(item = null), it.defender, m, Field(doubles = true), data.typeChart)) }, "before they move") } },
        tech("destinybond", "If I go, you go", "Whoever knocks {0} out faints too.", 0,
            listOf(parts(listOf("banettemega"), Part(listOf("destinybond")))),
            { (r) -> listOf("$r Mega Evolves", "From the next turn on Destiny Bond goes first, thanks to Prankster", "The foe that knocks it out goes with it") }, { "Attacking its partner instead, Taunt, and Destiny Bond fails twice in a row" }) { _ -> Worth(0, 0, "Takes one foe along, whoever it is", false) },
    )

    private fun ko(after: Int, before: Int?, how: String) =
        Worth(after, before ?: 0, "Knocks out $after of the top $n $how" + if (before == null) "" else ", $before without it", after - (before ?: 0) >= TECH_ADDS * n && after >= TECH_KOS * n)

    private fun twice(m: Member): Worth? {
        val move = m.damaging.maxByOrNull { mv -> b.threats.sumOf { minOf(100.0, hit(m, it, mv).minPercent) } } ?: return null
        val two = b.threats.count { f -> hit(m, f, move).let { d -> d.effectiveness > 0 && d.hits.sumOf { it.min } + d.later.sumOf { it.min } >= d.defenderHp } }
        return ko(two, kos(m, move), "in one turn with ${move.name}")
    }

    private fun drum(ms: List<Member>): Worth? {
        val jet = data.movesById["aquajet"] ?: return null
        val open = b.threats.filter { priorityLands(jet, ms[1].ability, it.ability) }
        if (ms[0].ability == "psychicsurge") return null
        return ko(kos(ms[1], jet, mapOf(Stat.ATK to 6), foes = open), kos(ms[1], jet, foes = open), "before they move, with Aqua Jet")
    }

    private fun big(m: Member, move: String, extra: String): Worth? {
        val mv = data.movesById[move] ?: return null
        val half = b.threats.count { hit(m, it, mv).let { d -> d.effectiveness > 0 && d.min * 2 >= d.defenderHp } }
        return Worth(half, 0, "Takes at least half off $half of the top $n, $extra", half >= TECH_BEATS * n)
    }

    private fun sun(ms: List<Member>): Worth? {
        if (ms[0].sets.keys.none { it.name == "SUN" }) return null
        val mv = data.movesById["sleeppowder"] ?: return null
        val after = sleeps(ms[1], mv, ms[1].speed * 2)
        val before = sleeps(ms[1], mv, ms[1].speed)
        return Worth(after, before, "Moves before $after of the top $n that can fall asleep, $before without the sun", enough(after, before, TECH_BEATS))
    }

    private fun gravity(m: Member): Worth? {
        val mv = data.movesById["hypnosis"] ?: return null
        val k = sleeps(m, mv, m.speed)
        return Worth(k, (k * 0.6).toInt(), "Puts any of $k of the top $n to sleep before they move, every time", k >= TECH_BEATS * n)
    }

    private fun boom(ms: List<Member>): Worth? {
        val mv = data.movesById["explosion"] ?: return null
        if (calcMoveDamage(ms[0].attacker, ms[1].defender, mv, Field(doubles = true), data.typeChart).effectiveness > 0) return null
        return ko(kos(ms[0], mv), null, "in one hit, both at once")
    }

    private fun perish(): Worth = b.threats.count { "Ghost" !in it.types && it.slot.item != "shedshell" }.let { Worth(it, 0, "Works on $it of the top $n: only Ghost types get away", it >= TECH_BEATS * n) }

    private fun steel(ms: List<Member>): Worth? {
        val moves = ms[1].damaging.filter { it.type == "Steel" }.ifEmpty { return null }
        fun count(on: Boolean) = b.threats.count { f -> moves.any { m -> sure(hit(ms[1], f, m) { if (on) it.copy(fieldAbilities = it.fieldAbilities + STEELY_SPIRIT) else it }) } }
        return ko(count(true), count(false), "in one hit")
    }

    private companion object {
        /** Moves that are the helper's whole part, whoever brings them. */
        val HELPS = setOf(SPEED_SWAP, AFTER_YOU, SIMPLE_BEAM, BEAT_UP, DRAGON_CHEER, "followme", "ragepowder", "shedtail", "gravity", "worryseed")
        const val TATSU = "Tatsugiri"
        /** "Mega Raichu Y Mega Evolves" is not how anybody says it. */
        val EVOLVES = Regex("Mega ([A-Z][a-z]+)( [XYZ])? Mega Evolves")
    }
}
