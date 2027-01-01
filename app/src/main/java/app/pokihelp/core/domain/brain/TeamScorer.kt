package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.damage.WEATHER_NEGATE
import app.pokihelp.feature.teams.TypeCoverage
import app.pokihelp.feature.teams.coverageSentence
import app.pokihelp.feature.teams.inWords
import app.pokihelp.feature.teams.legalSp
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The team score (spec 5.4): the parts of [Part] plus the Mega penalty, each with its reasons. Reason points are what the line
 * costs (negative) or adds over a neutral base (Weather and terrain); GOOD summary lines carry 0, so [diffReasons] reports a
 * fix once, as "Adds Fake Out" or "Fixes: …". Keys carry the level ("threat:garchomp:1", "weak:Ground:2") so a change of level is a new fact.
 * [explain] false skips every reason string: the search scores thousands of teams. [deep] false also plays no battles: Pair play is
 * then taken as good as Top teams, and Plan B costs nothing. Such a score only ranks teams and is never shown; a gain the user sees is
 * deep minus deep.
 */
class TeamScorer(
    private val data: GameData, private val doubles: Boolean, private val threats: List<Member>,
    /** The top tournament teams, each as its members' places in [threats] (Top teams part); empty: no such part. */
    val metaTeams: List<MetaTeamRef> = emptyList(),
    /** The Switch-ins part's scorer, made on first use (it reads live attacks); null: no such part, its points stay in Type balance. */
    switchesOf: (() -> SwitchScore)? = null,
    /**
     * The top tournament teams' own members (meta-proof, 2026-12-27): when set, [metaTeams] index its foes and the Top teams part
     * plays every member with its tournament set; null: they index [threats] (members outside the Top N are left out).
     */
    private val metaProof: MetaProof? = null,
    /** How the team's pairs play against the top teams (Pair play part, Plan B's cost); null: Pair play stays at its estimate. */
    private val pairs: PairPlay? = null,
    /** Each threat's usage weight ([DefaultTeamBrain.weights]); null: [threatWeight] by rank, the same at every Top N. */
    threatWeights: DoubleArray? = null,
) {
    private val hasThreats = threats.isNotEmpty()
    private val hasTeams = hasThreats && metaTeams.isNotEmpty()
    private val hasSwitches = hasThreats && switchesOf != null
    private val switches: SwitchScore? by lazy { if (hasSwitches) switchesOf!!.invoke() else null }
    fun max(part: Part): Double = partMax(part, doubles, hasThreats, hasTeams, hasSwitches)
    private val weights = threatWeights ?: DoubleArray(threats.size) { threatWeight(it) }
    private val weightSum = weights.sum()

    /** Per type, the top threats whose damaging moves carry it (most used first): the meta's use of that type. */
    private val carrierIdx: List<List<Int>> = ALL_TYPES.map { type -> threats.indices.filter { k -> threats[k].damaging.any { it.type == type } } }
    private val carriers: List<List<Member>> = carrierIdx.map { ks -> ks.map { threats[it] } }

    /** The top threats that carry a damaging move of [type], most used first. */
    fun carriersOf(type: String): List<Member> = carriers.getOrElse(ALL_TYPES.indexOf(type)) { emptyList() }

    /**
     * How much a shared weak spot counts: 0.4 when no top threat attacks with the type, full once the carriers hold [CARRIERS_SHARE] of
     * the top N's usage weight (about two of the top 20); 1 with no threats. A share, so a weak spot means the same at every Top N.
     */
    private fun typeWeight(t: Int): Double = if (!hasThreats) 1.0 else 0.4 + 0.6 * minOf(1.0, carrierIdx[t].sumOf { weights[it] } / (CARRIERS_SHARE * weightSum))

    /** Top threats that set Trick Room or Tailwind or boost their stats: the meta's reason to carry disruption. */
    private val setters: List<Int> = threats.indices.filter { k ->
        val th = threats[k]
        Role.TRICK_ROOM in th.roles || Role.TAILWIND in th.roles || th.moveIds.any { it in SETUP_MOVES }
    }

    /** The usage-weighted median Speed of the top threats (150 with none): a member above it outspeeds most of the meta. */
    private val fastLine: Int = threats.indices.sortedBy { threats[it].speed }.let { order ->
        if (order.isEmpty()) return@let 150
        var acc = 0.0
        order.first { k -> acc += weights[k]; acc >= weightSum / 2 }.let { threats[it].speed }
    }

    /** The threats as the scorer reads them, for reason builders. */
    val scoredThreats: List<Member> get() = threats

    /** Weighted cells as the results they count as, for the teams part when it has no teams of its own to play. */
    private fun snapped(cells: DoubleArray): DoubleArray = DoubleArray(cells.size) { answerOf(cells[it]) }

    /** Answers per scored threat on [ms] ([answerOf] each cell, summed, Trick Room and drawbacks counted as in the score). */
    fun answers(ms: List<Member>): DoubleArray {
        val tr = ms.any { Role.TRICK_ROOM in it.roles }
        val cells = ms.map { it.cellsOn(ms, tr, doubles) }
        return DoubleArray(threats.size) { k -> cells.sumOf { answerOf(it.getOrElse(k) { 0.0 }) } }
    }

    /** The score only for ranking: no reasons, no battles. */
    fun rank(members: List<Member>): Double = score(members, explain = false, deep = false).total

    /** [checkCancel] runs between the battles of a [deep] score; its exception ends it. */
    fun score(members: List<Member>, explain: Boolean = true, deep: Boolean = true, checkCancel: () -> Unit = {}): TeamScore {
        val n = members.size
        if (n == 0) {
            val parts = Part.entries.filter { max(it) > 0 }.map { PartScore(it, 0.0, max(it), listOf(Reason("empty", "Add Pokémon to score this"))) }
            return TeamScore(0.0, parts, null, 0)
        }
        val parts = ArrayList<PartScore>(12)
        fun part(p: Part, block: (Double, MutableList<Reason>?) -> Double) {
            val m = max(p)
            if (m <= 0.0) return
            val r = if (explain) ArrayList<Reason>() else null
            val points = block(m, r).coerceIn(0.0, m)
            parts += PartScore(p, points, m, r?.sortedBy { it.points } ?: emptyList())
        }
        val tr = members.any { Role.TRICK_ROOM in it.roles }
        val cells = members.map { it.cellsOn(members, tr, doubles) }
        val answers = DoubleArray(threats.size) { k -> cells.sumOf { answerOf(it.getOrElse(k) { 0.0 }) } }
        part(Part.THREATS) { m, r -> threatPart(members, cells, answers, m, r) }
        part(Part.META_TEAMS) { m, r -> metaTeamsPart(members, metaProof?.let { p -> members.map { p.cellsOn(it, members, tr) } } ?: cells.map(::snapped), m, r) }
        part(Part.PAIR_PLAY) { m, r ->
            if (deep && pairs != null) pairPart(pairs.read(members, checkCancel), m, r)
            else m * parts.first { it.part == Part.META_TEAMS }.let { it.points / it.max }
        }
        part(Part.SPEED_CONTROL) { m, r -> speedControl(members, m, r) - if (deep && pairs != null) planBCost(pairs, members, r, checkCancel) else 0.0 }
        part(Part.TYPE_BALANCE) { m, r -> typeBalance(members, m, r) }
        part(Part.COVERAGE) { m, r -> coverage(members, m, r) }
        part(Part.POWER) { m, r -> power(members, m, r) }
        part(Part.DISRUPTION) { m, r -> disruption(members, m, r) }
        part(Part.FAKE_OUT) { m, r -> setterSupport(members, m, r) }
        part(Part.INTIMIDATE) { m, r -> intimidate(members, answers, m, r) }
        part(Part.REDIRECTION) { m, r -> redirection(members, m, r) }
        part(Part.PROTECT) { m, r -> protect(members, m, r) }
        part(Part.SPREAD) { m, r -> spread(members, m, r) }
        part(Part.FIELD) { m, r -> field(members, m, r) }
        part(Part.WIN_CONDITION) { m, r -> winCondition(members, cells, m, r) }
        part(Part.SWITCH_INS) { m, r -> switches?.part(members, cells, m, r) ?: m }
        val total = parts.sumOf { it.points }.coerceIn(0.0, 100.0)
        // S means it beats real top teams (coordinator 2026-12-27): [gradeOf] stops at A when the Top teams value is under [S_META_PROOF].
        return TeamScore(total, parts, gradeOf(total, n, parts), n)
    }

    private fun names(ms: List<Member>) = ms.joinToString(", ") { it.name }

    /** Spec 5.4 per attacking type: weak weight minus answer weight, and how many members are weak. */
    fun typeNet(ms: List<Member>, t: Int): Pair<Double, Int> {
        var weak = 0.0
        var answers = 0.0
        var weakCount = 0
        for (m in ms) {
            val x = m.takes[t]
            when {
                x >= 4.0 -> { weak += 2; weakCount++ }
                x > 1.0 -> { weak += 1; weakCount++ }
                x == 0.0 -> answers += 1.0
                x <= 0.25 -> answers += 0.75
                x < 1.0 -> answers += 0.5
            }
        }
        return (weak - answers) to weakCount
    }

    /** The type-balance penalty for type index [t]: max(0, net) plus 1 when 3 or more members are weak. */
    fun typePenalty(ms: List<Member>, t: Int): Double {
        val (net, weakCount) = typeNet(ms, t)
        return maxOf(0.0, net) + if (weakCount >= 3) 1.0 else 0.0
    }

    fun typePenalty(ms: List<Member>): Double = ALL_TYPES.indices.sumOf { typePenalty(ms, it) }

    /**
     * Shared weak spots, each weighted by how much the top threats attack with that type ([typeWeight]): three weak to a type no top
     * threat uses costs less than two weak to the type the top three all carry.
     */
    private fun typeBalance(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        var sum = 0.0
        for (t in ALL_TYPES.indices) {
            val penalty = typePenalty(ms, t)
            if (penalty > 0) {
                val weighted = penalty * typeWeight(t)
                sum += weighted
                r?.add(Reason("weak:${ALL_TYPES[t]}:$penalty", typeLine(ms, t), -max / TYPE_POINTS * weighted, Tone.BAD))
            }
        }
        if (sum == 0.0) r?.add(Reason("weak:none", "No shared weak spot", 0.0, Tone.GOOD))
        return maxOf(0.0, max - max / TYPE_POINTS * sum)
    }

    /** "Ground: 3 weak, 1 immune (Levitate)", in [countWords] style. */
    fun typeLine(ms: List<Member>, t: Int): String {
        val immuneBy = ms.filter { it.typeOnly[t] > 0.0 && it.takes[t] == 0.0 }.mapNotNull { m -> m.ability?.let { data.abilitiesById[it]?.name ?: it } }.distinct()
        val cov = TypeCoverage(
            ALL_TYPES[t], ms.count { it.takes[t] > 1.0 }, ms.count { it.takes[t] > 0.0 && it.takes[t] < 1.0 }, ms.count { it.takes[t] == 0.0 }, immuneBy,
        )
        return coverageSentence(cov)
    }

    private fun coverage(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val attackers = ms.filter { it.offense.isNotEmpty() }
        if (attackers.isEmpty()) {
            r?.add(Reason("gap:all", "No damaging moves yet", -max, Tone.BAD))
            return 0.0
        }
        var sum = 0.0
        for (t in ALL_TYPES.indices) {
            val best = attackers.maxOf { it.offense[t] }
            when {
                best > 1.0 -> sum += 1.0
                best >= 1.0 -> { sum += 0.5; r?.add(Reason("gap:${ALL_TYPES[t]}", "No super effective move vs ${ALL_TYPES[t]}", -max / 18 * 0.5, Tone.WARN)) }
                else -> r?.add(Reason("resisted:${ALL_TYPES[t]}", "${ALL_TYPES[t]} resists every move you have", -max / 18, Tone.BAD))
            }
        }
        if (sum == ALL_TYPES.size.toDouble()) r?.add(Reason("gap:none", "Super effective moves against every type", 0.0, Tone.GOOD))
        return max * sum / ALL_TYPES.size
    }

    /**
     * Each top threat, the most used weighing most ([threatWeight]): answers to it (2 or more is full, 1 is 0.6: [answerLevel]) times
     * how few of the team it beats ([pressureFactor]: a threat that beats 4 of your 6 is a problem even with two answers).
     */
    private fun threatPart(ms: List<Member>, cells: List<DoubleArray>, answers: DoubleArray, max: Double, r: MutableList<Reason>?): Double {
        var sum = 0.0
        for (k in threats.indices) {
            val beaten = beatenBy(k, cells)
            val level = answerLevel(answers[k])
            val s = handled(k, cells, answers)
            sum += s * weights[k]
            if (r == null) continue
            val threat = threats[k]
            val share = max * weights[k] / weightSum
            val who = ms.filterIndexed { i, _ -> answerOf(cells[i].getOrElse(k) { 0.0 }) > 0.0 }
            when {
                level == 0.0 -> r += Reason("threat:${threat.id}:0", "No answer to ${threat.name}", -share, Tone.BAD)
                s >= 1.0 -> r += Reason("threat:${threat.id}:ok", "Handled: ${threat.name} (${who.size} answers)", 0.0, Tone.GOOD)
                s < level -> r += Reason("threat:${threat.id}:${(s * 100).roundToInt()}", "$FEW_ANSWERS ${threat.name}: it beats $beaten of your ${ms.size}", -share * (1 - s), Tone.WARN)
                else -> r += Reason(
                    "threat:${threat.id}:${(s * 100).roundToInt()}",
                    if (who.size == 1) "One answer to ${threat.name}: ${who[0].name}" else "$FEW_ANSWERS ${threat.name}: ${names(who)} (${halfWords(cells, k)})",
                    -share * (1 - s), Tone.WARN,
                )
            }
        }
        return max * sum / weightSum
    }

    /** How many members threat [k] beats. */
    private fun beatenBy(k: Int, cells: List<DoubleArray>): Int = cells.count { it.size > k && loses(it[k]) }

    /** How far the team handles threat [k], 0..1: its answers times how few of the team it beats. */
    private fun handled(k: Int, cells: List<DoubleArray>, answers: DoubleArray): Double =
        handledShare(answers[k], beatenBy(k, cells), cells.size)

    /** Per scored threat, the share of the Meta threats part it costs [ms]: 0 when it is fully answered ([worstMatchups] orders by it). */
    fun threatTrouble(ms: List<Member>): DoubleArray {
        val tr = ms.any { Role.TRICK_ROOM in it.roles }
        val cells = ms.map { it.cellsOn(ms, tr, doubles) }
        val answers = answers(ms)
        return DoubleArray(threats.size) { k -> (1 - handled(k, cells, answers)) * weights[k] / weightSum }
    }

    /** Why some answers to threat [k] count half: a speed tie, or a win over only part of its sets. */
    private fun halfWords(cells: List<DoubleArray>, k: Int): String =
        if (cells.map { it.getOrElse(k) { 0.0 } }.filter { answerOf(it) == 0.5 }.all { it == 0.5 }) "a Speed tie, a trade or a raise first" else "not against all its sets"

    private fun metaFoeName(j: Int): String = metaProof?.foes?.get(j)?.name ?: threats[j].name

    /** The Top teams part's mean match value (0..1) for [members]: the meta-proof figure the grade bands are read against. */
    fun metaProofValue(members: List<Member>): Double {
        if (!hasTeams || members.isEmpty()) return 1.0
        val tr = members.any { Role.TRICK_ROOM in it.roles }
        val cells = metaProof?.let { p -> members.map { p.cellsOn(it, members, tr) } } ?: members.map { snapped(it.cellsOn(members, tr, doubles)) }
        return metaTeamsPart(members, cells, 1.0, null)
    }

    /**
     * Bring 4 (owner 2026-12-26): against each top tournament team, the best four of [ms] ([Fours]) by their answers to that team's
     * members; the part is the mean of those best values, less [RARE_COST] of it for each member hardly ever in them. Reasons name the
     * team the best four still handle worst: "Bring Grimmsnarl, Farigiraf, Heatran, Primarina vs 1st · Worlds: no answer to Sneasler",
     * and every such member ([rareReason]).
     */
    private fun metaTeamsPart(ms: List<Member>, cells: List<DoubleArray>, max: Double, r: MutableList<Reason>?): Double {
        if (metaTeams.isEmpty()) return max
        val fours = Fours(ms)
        val best = metaTeams.map { fours.best(cells, it) }
        val rare = broughtTo(ms, best).withIndex().mapNotNull { (i, n) -> rareReason(ms[i], n, best.size, -max * RARE_COST) }
        if (r != null) {
            val weak = best.indices.filter { best[it].value < 1.0 }.sortedBy { best[it].value }
            weak.take(3).forEach { t ->
                val team = metaTeams[t]
                val b = best[t]
                fun level(j: Int) = answerLevel(b.set.sumOf { cells[it][j] })
                val open = team.members.filter { level(it) == 0.0 }.map(::metaFoeName)
                val thin = team.members.filter { level(it).let { v -> v > 0 && v < 1 } }.map(::metaFoeName)
                val liabilities = b.set.filter { Fours.losesToHalf(cells[it], team) }.map { ms[it].name }
                val gap = when {
                    open.isNotEmpty() -> "no answer to ${inWords(open.take(3))}"
                    thin.isNotEmpty() -> "one answer to ${inWords(thin.take(3))}"
                    else -> "${inWords(liabilities.take(2))} ${if (liabilities.size == 1) "loses" else "lose"} to half of theirs"
                }
                r += Reason("teams:${team.name}:${(b.value * 100).roundToInt()}", "Bring ${names(b.set.map { ms[it] })} vs ${team.name}: $gap",
                    -max * (1 - b.value) / best.size, if (open.isNotEmpty()) Tone.BAD else Tone.WARN)
            }
            if (weak.isEmpty()) r += Reason("teams:ok", "Your best 4 answer every member of the ${best.size} top teams", 0.0, Tone.GOOD)
            r += rare
        }
        return maxOf(0.0, max * (best.sumOf { it.value } / best.size - RARE_COST * rare.size))
    }

    /**
     * Pair play (pair judge 2026-12-28): the mean [PairOutcome.value] of the best four's best lead against each top team's likely leads.
     * Reasons name up to two top teams whose likely leads come out ahead of it.
     */
    private fun pairPart(play: PairPlay.Reading, max: Double, r: MutableList<Reason>?): Double {
        if (r != null) {
            val behind = play.matches.filter { it.outcome.value < 0.5 }.sortedBy { it.outcome.value }
            r += Reason("pairs:${play.matches.size - behind.size}", "Your best lead holds its own against ${play.matches.size - behind.size} of ${play.matches.size} top teams", 0.0, if (behind.isEmpty()) Tone.GOOD else Tone.INFO)
            behind.take(2).forEach { m ->
                r += Reason("pair:${m.team.name}:${(m.outcome.value * 100).roundToInt()}", "Even your best lead, ${m.lead.joinToString(" and ") { it.name }}, is behind against ${teamWords(m.team.name)}", -max * (1 - m.outcome.value / PAIR_FULL) / play.matches.size, Tone.WARN)
            }
        }
        return max * minOf(1.0, play.value / PAIR_FULL)
    }

    /** What a Taunt on the setter takes off Speed control ([planB]), with its line. */
    private fun planBCost(pairs: PairPlay, ms: List<Member>, r: MutableList<Reason>?, checkCancel: () -> Unit): Double {
        val b = planB(pairs, ms, checkCancel) ?: return 0.0
        r?.add(Reason("planb:${b.setter.id}:${b.aheadTaunted}", b.line, -b.cost, if (b.aheadTaunted < b.ahead) Tone.WARN else Tone.INFO))
        return b.cost
    }

    /**
     * Disruption by each move's real effect (2026-12-26, [stopEffects]): Taunt, Encore, Fake Out, Quash and Imprison (with Trick Room of
     * its own) answer the meta's Trick Room and Tailwind setters; Taunt, Encore, Haze, Clear Smog, Roar and Whirlwind answer its stat
     * boosters. A member counts as a tool only against setters the meta has, and each tool is named with its own move and only the
     * setters that move answers: "Grimmsnarl's Fake Out vs Whimsicott's Tailwind, Primarina's Haze vs Floette-Eternal's Calm Mind".
     */
    private fun disruption(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val speedSetters = setters.filter { k -> Role.TRICK_ROOM in threats[k].roles || Role.TAILWIND in threats[k].roles }
        val boosters = setters.filter { k -> threats[k].moveIds.any { it in SETUP_MOVES } }
        // The team's own plan answers set-up too: its Trick Room ends theirs and turns a Tailwind round, a Final Gambit takes the setter along.
        val room = doubles && ms.count { it.slow } >= 2
        fun rooms(m: Member, k: Int) = room && Role.TRICK_ROOM in m.roles && k in speedSetters
        fun trades(m: Member, k: Int) = doubles && m.trades?.getOrNull(k) == true
        fun answers(m: Member, k: Int): Boolean {
            val e = stopEffects(m)
            return k in speedSetters && StopEffect.SPEED in e || k in boosters && StopEffect.BOOSTS in e || rooms(m, k) || trades(m, k)
        }
        val live = if (hasThreats) setters else emptyList()
        val tools = ms.filter { m -> if (hasThreats) live.any { answers(m, it) } else stopEffects(m).isNotEmpty() }
        // Feint, Unnerve and Knock Off open the way for a team with a plan: half a tool each.
        val planned = doubles && (room && ms.any { Role.TRICK_ROOM in it.roles } || ms.any { it.handUpFrom(ms) != null })
        val openers = if (planned) ms.filter { m -> m !in tools && opensTheWay(m) } else emptyList()
        // Its own Tailwind meets theirs: both sides are fast again. Half a tool, once, as it stops nothing else.
        val wind = if (!doubles || !hasThreats || speedPlan(ms) == SpeedPlan.TRICK_ROOM) null else ms.firstOrNull { Role.TAILWIND in it.roles }
            ?.takeIf { live.any { k -> Role.TAILWIND in threats[k].roles } }
        val s = toolShare(tools.size + (openers.size + if (wind != null) 1 else 0) / 2.0)
        val pressure = if (!hasThreats) 0.5 else minOf(1.0, setters.sumOf { weights[it] } / (DISRUPT_SHARE * weightSum))
        val points = max * (1 - pressure * (1 - s))
        if (r != null) {
            // Each tool with the move that does the job and the setters that move stops; a setter no tool stops is named as open.
            fun what(m: Member): String {
                val stopped = live.filter { answers(m, it) }
                if (stopped.isNotEmpty() && stopped.none { k -> val e = stopEffects(m); k in speedSetters && StopEffect.SPEED in e || k in boosters && StopEffect.BOOSTS in e }) {
                    val by = if (stopped.any { rooms(m, it) }) "trickroom" else FINAL_GAMBIT
                    return "${m.name}'s ${m.moves.first { it.id == by }.name} vs ${inWords(stopped.filter { if (by == FINAL_GAMBIT) trades(m, it) else rooms(m, it) }.take(2).map { threatJob(threats[it]) })}"
                }
                if (stopped.isEmpty()) return "${m.name}'s ${m.moves.first { mv -> stopEffectOf(m, mv.id) != null }.name}"
                val need = buildSet { if (stopped.any { it in speedSetters }) add(StopEffect.SPEED); if (stopped.any { it in boosters }) add(StopEffect.BOOSTS) }.intersect(stopEffects(m))
                val move = m.moves.firstOrNull { mv -> stopEffectOf(m, mv.id).orEmpty().containsAll(need) } ?: m.moves.first { mv -> stopEffectOf(m, mv.id).orEmpty().any { it in need } }
                return "${m.name}'s ${move.name} vs ${inWords(stopped.take(2).map { threatJob(threats[it]) })}"
            }
            val open = setters.filter { k -> tools.none { answers(it, k) } }.take(2).map { threatJob(threats[it]) }
            val openTail = if (open.isEmpty()) "" else "; nothing vs ${inWords(open)}"
            when {
                tools.isEmpty() && wind != null -> r += Reason("disrupt:wind", "Only ${wind.name}'s own Tailwind to meet ${inWords(live.filter { Role.TAILWIND in threats[it].roles }.take(2).map { "${threats[it].name}'s" })}${if (boosters.isEmpty()) "" else "; nothing vs ${inWords(boosters.take(2).map { threatJob(threats[it]) })}"}", points - max, Tone.WARN)
                tools.isEmpty() && openers.isNotEmpty() -> r += Reason("disrupt:open", "Only ${names(openers)} to open the way for your plan$openTail", points - max, Tone.WARN)
                pressure <= 0.0 -> r += Reason("disrupt:calm", "Few top threats set Trick Room, Tailwind or stat boosts", 0.0, Tone.INFO)
                tools.size >= 3 -> r += Reason("disrupt:ok", "Stops set-up: ${tools.take(3).joinToString(", ") { what(it) }}", 0.0, Tone.GOOD)
                tools.size == 2 -> r += Reason("disrupt:2", "Two ways to stop set-up: ${tools.joinToString(", ") { what(it) }}$openTail", points - max, Tone.INFO)
                tools.size == 1 -> r += Reason("disrupt:1", "One way to stop set-up: ${what(tools[0])}$openTail", points - max, Tone.WARN)
                else -> r += Reason("disrupt:0", "No Taunt, Encore, Haze or Fake Out vs ${inWords(setters.take(3).map { threatJob(threats[it]) })}", points - max, Tone.BAD)
            }
        }
        return points
    }

    /** The jobs of the first [n] top threats that set Trick Room or Tailwind or boost: "Whimsicott's Tailwind". */
    fun setterJobs(n: Int): List<String> = setters.take(n).map { threatJob(threats[it]) }

    /** "Farigiraf's Trick Room", "Volcarona's Quiver Dance", "Whimsicott's Tailwind". */
    private fun threatJob(th: Member): String {
        val move = th.moves.firstOrNull { it.id == "trickroom" } ?: th.moves.firstOrNull { it.id == "tailwind" } ?: th.moves.firstOrNull { it.id in SETUP_MOVES }
        return if (move == null) th.name else "${th.name}'s ${move.name}"
    }

    /**
     * Turn-1 support (owner 2026-12-26 videos: a setter that gets its move off has done its job): a Trick Room or Tailwind setter needs
     * a partner with Fake Out or redirection. Focus Sash, Prankster Tailwind or a priority-blocking ability (Armor Tail, Queenly Majesty,
     * Dazzling) on the setter is half. A team with no setter needs none.
     */
    private fun setterSupport(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val setters = ms.filter { Role.TRICK_ROOM in it.roles || Role.TAILWIND in it.roles }
        if (setters.isEmpty()) { r?.add(Reason("support:none-needed", "No speed setter to cover", 0.0, Tone.INFO)); return max }
        val setter = setters.first()
        val job = if (Role.TRICK_ROOM in setter.roles) "Trick Room" else "Tailwind"
        val helpers = ms.filter { it !== setter && (Role.FAKE_OUT in it.roles || Role.REDIRECTION in it.roles || it.ability in REDIRECT_ABILITIES) }
        if (helpers.isNotEmpty() || setters.size >= 2) {
            r?.add(Reason("support:ok", if (helpers.isNotEmpty()) "${names(helpers)} covers ${setter.name}'s $job" else "Two speed setters: ${names(setters)}", 0.0, Tone.GOOD))
            return max
        }
        val self = when {
            setter.slot.item == "focussash" -> data.itemsById["focussash"]?.name ?: "Focus Sash"
            setter.ability == "prankster" && job == "Tailwind" -> "Prankster"
            setter.ability in PRIORITY_BLOCKERS -> data.abilitiesById[setter.ability]?.name ?: setter.ability!!
            else -> null
        }
        if (self != null) {
            r?.add(Reason("support:half", "No Fake Out or redirection beside ${setter.name}'s $job, only its $self", -max / 2, Tone.WARN))
            return max / 2
        }
        r?.add(Reason("support:0", "No Fake Out or redirection beside ${setter.name}'s $job", -max, Tone.BAD))
        return 0.0
    }

    /**
     * Intimidate costs points only as far as the top physical attackers are not already answered twice: the most used weigh most, and
     * three thin answers cost it all. With no threats, a team without it loses half.
     */
    private fun intimidate(ms: List<Member>, answers: DoubleArray, max: Double, r: MutableList<Reason>?): Double {
        val who = ms.filter { Role.INTIMIDATE in it.roles }
        if (who.isNotEmpty()) { r?.add(Reason("intimidate:ok", "Intimidate: ${names(who)}", 0.0, Tone.GOOD)); return max }
        if (!hasThreats) { r?.add(Reason("intimidate:none", "No Intimidate", -max / 2, Tone.WARN)); return max / 2 }
        val thin = threats.indices.filter { threats[it].physical && threats[it].coverage.isNotEmpty() && answerLevel(answers[it]) < 1.0 }
        val lack = minOf(1.0, thin.sumOf { weights[it] } / (INTIMIDATE_SHARE * weightSum))
        if (lack <= 0.0) { r?.add(Reason("intimidate:fine", "No Intimidate, but every top physical attacker has 2 answers", 0.0, Tone.INFO)); return max }
        r?.add(Reason("intimidate:none", "No Intimidate: few good answers to ${inWords(thin.take(3).map { threats[it].name })}", -max * lack, if (lack >= 0.5) Tone.BAD else Tone.WARN))
        return max * (1 - lack)
    }

    /**
     * A clear way to win (owner 2026-12-26 videos): a speed-control window (a Trick Room setter with 2 slow attackers, a Tailwind setter
     * with 2 attackers, or both), three attackers faster than most top threats, an attacker that beats [ANCHOR_SHARE] of them after one
     * set-up move of its own, Perish Song with a Pokémon that keeps the foes in ([perishPlan]), or a late-game anchor (an attacker that beats [ANCHOR_SHARE] of the top threats).
     */
    private fun winCondition(ms: List<Member>, cells: List<DoubleArray>, max: Double, r: MutableList<Reason>?): Double {
        val attackers = ms.filter { !it.support }
        val tr = ms.firstOrNull { Role.TRICK_ROOM in it.roles }
        val tw = ms.firstOrNull { Role.TAILWIND in it.roles }
        val slow = attackers.filter { it.slow && it !== tr }
        val fast = attackers.filter { it !== tw }
        val perish = perishPlan(ms)
        val dual = dualModes(ms)
        // A raised Pokémon that then beats most of the top threats is a way to win of its own.
        val raised = if (!doubles || !hasThreats) null else ms.mapNotNull { m -> m.handUpFrom(ms)?.let { up -> m.cellsRaised(up.stages)?.let { up to it[if (tr != null && m.slow) 1 else 0] } } }
            .filter { (_, c) -> threats.indices.sumOf { k -> if (beats(c[k])) weights[k] else 0.0 } >= weightSum * ANCHOR_SHARE }.maxByOrNull { (_, c) -> c.count(::beats) }
        val window = when {
            perish != null -> "Perish Song: ${perish.singer.name} sings, ${if (perish.singer === perish.trapper) "and keeps the foes in" else "${perish.trapper.name} keeps ${if (perish.holdsBoth) "the foes" else "one foe"} in"}"
            dual != null -> "Two speed windows: Tailwind from ${dual.tailwind.setter.name}, Trick Room from ${dual.trickRoom.setter.name}"
            tr != null && slow.size >= 2 -> "Trick Room window: ${tr.name} sets it for ${inWords(slow.take(2).map { it.name })}"
            tw != null && fast.size >= 2 -> "Tailwind window: ${tw.name} sets it for ${inWords(fast.take(2).map { it.name })}"
            else -> null
        }
        // Weighted by usage, so the anchor bar means the same at Top 10 and Top 50.
        val anchor = if (!hasThreats) null else ms.indices.filter { !ms[it].support }
            .filter { i -> threats.indices.sumOf { k -> if (beats(cells[i].getOrElse(k) { 0.0 })) weights[k] else 0.0 } >= weightSum * ANCHOR_SHARE }
            .map { it to (cells[it].count(::beats)) }.maxByOrNull { it.second }
        if (window == null && anchor == null && raised != null) {
            r?.add(Reason("win:ok", "${handUpText(raised.first)}: it then beats ${raised.second.count(::beats)} of ${threats.size} top threats", 0.0, Tone.GOOD))
            return max
        }
        if (window == null && anchor == null && doubles && hasThreats) {
            val quick = attackers.filter { it.speed > fastLine }
            if (r == null && quick.size >= 3) return max // the same points without the raised duels below, which cost the search its time
            fun share(c: DoubleArray) = threats.indices.sumOf { k -> if (beats(c[k])) weights[k] else 0.0 }
            val grown = ms.flatMap { m -> m.afterSetUp.map { (mv, c) -> Triple(m, mv, c[if (tr != null && m.slow) 1 else 0]) } }
                .filter { share(it.third) >= weightSum * ANCHOR_SHARE }.maxByOrNull { share(it.third) }
            val text = when {
                grown != null -> "After one ${grown.second.name}, ${grown.first.name} beats ${grown.third.count(::beats)} of ${threats.size} top threats"
                quick.size >= 3 -> "Fast offense: ${names(quick.take(3))} move before most top threats"
                else -> null
            }
            if (text != null) { r?.add(Reason("win:ok", text, 0.0, Tone.GOOD)); return max }
        }
        if (window == null && anchor == null) {
            r?.add(Reason("win:none", "No clear win condition: no attacker beats most top threats, and no speed or set-up plan", -max, Tone.BAD))
            return 0.0
        }
        r?.add(Reason("win:ok", window ?: "Late-game anchor: ${ms[anchor!!.first].name} beats ${anchor.second} of ${threats.size} top threats", 0.0, Tone.GOOD))
        return max
    }

    /**
     * A member's best speed-control credit among the sources that help [plan] ([SpeedPlan.counts]); Trick Room counts 1.0 only
     * with [slow] 2 or more.
     */
    fun speedCredit(m: Member, slow: Int, plan: SpeedPlan = SpeedPlan.NONE): Pair<SpeedSource, Double>? =
        m.speedSources.filter(plan::counts).map { it to if (it.trickRoom) (if (slow >= 2) it.credit else it.credit / 2) else it.credit }.maxByOrNull { it.second }

    /**
     * 0..1: the best source counts [ONE_SOURCE] of its credit and a second adds half of its own. Only sources that help [plan] count
     * (spec 2026-12-24): on a Trick Room team Icy Wind or Tailwind earns nothing, a second Trick Room setter is the backup.
     * A team that plays both modes ([dualModes]) is read mode by mode ([modeScore]), and takes the mean.
     */
    fun speedScore(ms: List<Member>, plan: SpeedPlan = speedPlan(ms)): Double {
        if (plan == SpeedPlan.NONE) dualModes(ms)?.let { d -> return (modeScore(d.tailwind, SpeedPlan.TAILWIND) + modeScore(d.trickRoom, SpeedPlan.TRICK_ROOM)) / 2 }
        val plain = setterScore(ms, plan)
        if (plan == SpeedPlan.TRICK_ROOM) return plain
        // Next to a setter they are its backup: they still move first when it is stopped, and when its turns are over.
        return minOf(maxOf(plain, if (ms.any { m -> m.speedSources.any(plan::counts) }) 1.0 else FIRST_STRIKE_MAX), plain + FIRST_STRIKE * firstStrikers(ms).size)
    }

    /** Attackers whose own-type attack moves first whatever the Speed: Grassy Glide only beside Grassy Terrain, none beside Psychic Terrain. */
    internal fun firstStrikers(ms: List<Member>): List<Member> {
        if (!doubles || ms.any { FieldKind.PSYCHIC in it.sets }) return emptyList()
        val grass = ms.any { FieldKind.GRASSY in it.sets }
        return ms.filter { if (grass) it.strikesOnGrass else it.strikesFirst }.take(3)
    }

    private fun setterScore(ms: List<Member>, plan: SpeedPlan): Double {
        val slow = ms.count { it.slow }
        val credits = ms.mapNotNull { speedCredit(it, slow, plan)?.second }.sortedDescending()
        if (credits.isEmpty()) {
            // A naturally fast team (hyper offense) moves first without a setter: members faster than most top threats.
            val fast = ms.count { it.speed > fastLine }
            return when { fast >= 4 -> 0.75; fast >= 3 -> 0.6; ms.count { it.stats.spe >= 150 } >= 3 -> 0.5; else -> 0.0 }
        }
        // One source alone is three quarters: Taunt, Fake Out or a knockout stops it. A second way brings it to full.
        return minOf(1.0, ONE_SOURCE * credits[0] + 0.5 * credits.getOrElse(1) { 0.0 })
    }

    /**
     * One mode of a team that plays both: its own four judged by that mode's rules, the other mode as its second way to control speed, less
     * a quarter for each of the four that moves last in it.
     */
    private fun modeScore(mode: ModeFour, plan: SpeedPlan): Double =
        minOf(1.0, speedScore(mode.four, plan) + 1 - ONE_SOURCE) * (1 - mode.misfits.size.toDouble() / mode.four.size)

    /** The Speed control lines of a team that plays both modes: each mode's setter and four, and what a mode costs. */
    private fun dualLines(d: DualModes, max: Double, r: MutableList<Reason>) {
        for ((mode, plan) in listOf(d.tailwind to SpeedPlan.TAILWIND, d.trickRoom to SpeedPlan.TRICK_ROOM)) {
            val name = if (plan == SpeedPlan.TAILWIND) "Tailwind" else "Trick Room"
            val key = if (plan == SpeedPlan.TAILWIND) "tailwind" else "trickroom"
            r += Reason("speed:mode:$key", "$name from ${mode.setter.name}: bring ${inWords(mode.four.map { it.name })}", 0.0, Tone.GOOD)
            val cost = max * (1 - modeScore(mode, plan)) / 2
            if (cost <= 0.0) continue
            val slow = inWords(mode.misfits.map { it.name })
            val text = when {
                mode.misfits.isEmpty() -> "Too few slow Pokémon beside ${mode.setter.name}'s $name"
                plan == SpeedPlan.TAILWIND -> "Its Tailwind four needs $slow, slow even with Tailwind"
                else -> "Its Trick Room four needs $slow, too fast to move first under Trick Room"
            }
            r += Reason("speed:mode:$key:cost", text, -cost, Tone.WARN)
        }
    }

    /** Fast members of a Trick Room team that neither set it nor redirect: they move last while it is up. */
    private fun tooFast(ms: List<Member>, plan: SpeedPlan): List<Member> = if (plan != SpeedPlan.TRICK_ROOM) emptyList()
    else ms.filter { it.planSpeed >= TRICK_ROOM_TOO_FAST && Role.TRICK_ROOM !in it.roles && Role.REDIRECTION !in it.roles }

    private fun speedControl(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val plan = speedPlan(ms)
        val s = speedScore(ms, plan)
        if (r == null) return max * s
        dualModes(ms)?.let { dualLines(it, max, r); return max * s }
        val slow = ms.count { it.slow }
        val sources = ms.mapNotNull { m -> speedCredit(m, slow, plan)?.let { m to it } }
        sources.forEach { (m, c) -> r += Reason("speed:${c.first.label}:${m.id}", "${c.first.label}: ${m.name}", 0.0, Tone.GOOD) }
        if (plan == SpeedPlan.TRICK_ROOM) ms.forEach { m ->
            m.speedSources.firstOrNull { !it.trickRoom }?.let { r += Reason("speed:against:${m.id}", "${it.label}: ${m.name}, no help under Trick Room", 0.0, Tone.INFO) }
        }
        // Archetype fit (2026-12-26): a fast attacker on a Trick Room team is named; Best 6 and the pickers rank it down (PickFit).
        val fast = tooFast(ms, plan)
        if (fast.isNotEmpty()) r += Reason("speed:toofast:${fast.size}", "Too fast for your Trick Room: ${names(fast)}", 0.0, Tone.WARN)
        val first = if (plan == SpeedPlan.TRICK_ROOM) emptyList() else firstStrikers(ms)
        if (first.isNotEmpty() && s < 1.0) r += Reason("speed:priority:${first.size}", "Attacks that move first: ${names(first)}", 0.0, Tone.GOOD)
        when {
            sources.isEmpty() && first.isNotEmpty() && setterScore(ms, plan) == 0.0 -> r += Reason("speed:first", "No speed control, but ${first.size} ${if (first.size == 1) "attacker has" else "attackers have"} priority", -max * (1 - s), Tone.WARN)
            sources.isEmpty() && s > 0 -> r += Reason("speed:fast", "No speed control, but 3 fast members", -max * (1 - s), Tone.WARN)
            sources.isEmpty() -> r += Reason("speed:none", "No speed control", -max, Tone.BAD)
            s < 1.0 -> {
                val tr = sources.maxBy { it.second.second }.second.first.trickRoom && slow < 2
                val text = when {
                    tr -> if (slow == 0) "Trick Room with no slow members" else "Trick Room with only $slow slow member${if (slow == 1) "" else "s"}"
                    sources.size == 1 && first.isNotEmpty() -> "One speed setter, backed up by attacks that move first"
                    sources.size == 1 -> "Only one way to control speed"
                    else -> "Only light speed control"
                }
                r += Reason("speed:partial:${(s * 100).roundToInt()}", text, -max * (1 - s), Tone.WARN)
            }
        }
        return max * s
    }

    private fun redirection(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val moves = ms.filter { Role.REDIRECTION in it.roles }
        if (moves.isNotEmpty()) { r?.add(Reason("redirect:ok", "Redirection: ${names(moves)}", 0.0, Tone.GOOD)); return max }
        val abilities = ms.filter { it.ability in REDIRECT_ABILITIES }
        if (abilities.isNotEmpty()) {
            r?.add(Reason("redirect:partial", "Only ability redirection: ${abilities.joinToString(", ") { "${it.name} (${data.abilitiesById[it.ability]?.name})" }}", -max / 2, Tone.WARN))
            return max / 2
        }
        r?.add(Reason("redirect:none", "No redirection", -max, Tone.BAD))
        return 0.0
    }

    private fun protect(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val n = ms.size
        val need = ceil(n * 2 / 3.0).toInt()
        val count = ms.count { it.hasProtect }
        val points = max * minOf(1.0, count.toDouble() / need)
        if (count >= need) r?.add(Reason("protect:ok", "$count of $n can Protect", 0.0, Tone.GOOD))
        else r?.add(Reason("protect:$count/$n", "Only $count of $n can Protect", points - max, Tone.WARN))
        return points
    }

    private fun spread(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val who = ms.filter { it.spreadMoves.isNotEmpty() }
        val points = max * minOf(1.0, who.size / 2.0)
        if (r != null) {
            val list = who.joinToString(", ") { "${it.spreadMoves.first().name} (${it.name})" }
            when (who.size) {
                0 -> r += Reason("spread:0", "No spread moves", -max, Tone.WARN)
                1 -> r += Reason("spread:1", "Only one spread move: $list", points - max, Tone.WARN)
                else -> r += Reason("spread:ok", "Spread moves: $list", 0.0, Tone.GOOD)
            }
        }
        return points
    }

    /**
     * Weather and terrain as a "no conflict" check (owner 2026-12-26: a team that needs no weather must not lose points for having
     * none): full with no field and nothing that needs one, or a field its own members use. It costs for a field nothing uses, a
     * member that needs a field nobody sets (Chlorophyll, Swift Swim, Expanding Force), two weathers, or Cloud Nine on its own weather.
     */
    private fun field(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        var points = max
        val set = ms.flatMap { it.sets.keys }.distinct()
        val needy = ms.filter { m -> m.ability != "megasol" && fieldNeeds(m).any { it !in set } }
        if (needy.isNotEmpty()) {
            val m = needy.first()
            val f = fieldNeeds(m).first { it !in set }
            points -= max / 2
            r?.add(Reason("field:needs:${m.id}", "${m.name} needs ${f.label}, but nothing sets it", -max / 2, Tone.WARN))
        } else if (set.isEmpty()) r?.add(Reason("field:none", "No weather or terrain: none needed", 0.0, Tone.INFO))
        // Cloud Nine and Air Lock cancel every weather while their holder is in battle (owner 2026-12-25).
        val negator = ms.firstOrNull { it.ability in WEATHER_NEGATE }
        var negated = false
        for (group in listOf(set.filter { it.weather }, set.filter { !it.weather })) {
            when {
                group.size == 1 && group[0].weather && negator != null -> {
                    negated = true
                    points -= max / 2
                    val name = data.abilitiesById[negator.ability]?.name ?: "Cloud Nine"
                    r?.add(Reason("field:${group[0].name}:negated", "$name cancels your ${group[0].label}", -max / 2, Tone.BAD))
                }
                group.size == 1 -> {
                    val f = group[0]
                    val users = ms.sumOf { it.uses[f] ?: 0.0 }
                    val setters = ms.filter { f in it.sets }
                    if (users > 0) {
                        r?.add(Reason("field:${f.name}", "Sets ${f.label}: ${names(setters)}; used by ${names(ms.filter { (it.uses[f] ?: 0.0) > 0 })}", 0.0, Tone.GOOD))
                    } else {
                        points -= max / 3
                        r?.add(Reason("field:${f.name}:unused", "Sets ${f.label}, but nothing uses it", -max / 3, Tone.WARN))
                    }
                }
                group.size >= 2 -> {
                    points -= max / 2
                    r?.add(Reason("field:clash:${group.joinToString("+") { it.name }}", weatherFightText(*group.toTypedArray()), -max / 2, Tone.BAD))
                }
            }
        }
        val hasSun = FieldKind.SUN in set && set.count { it.weather } == 1 && !negated
        val hasRain = FieldKind.RAIN in set && set.count { it.weather } == 1 && !negated
        fun attackers(type: String) = ms.count { m -> m.coverage.any { it.type == type } }
        if (hasSun && attackers("Water") >= 2) { points -= max / 3; r?.add(Reason("field:sun:water", "Sun weakens your Water attackers", -max / 3, Tone.WARN)) }
        if (hasRain && attackers("Fire") >= 2) { points -= max / 3; r?.add(Reason("field:rain:fire", "Rain weakens your Fire attackers", -max / 3, Tone.WARN)) }
        return points
    }

    /** The fields [m] can't do its job without: a full-weight field ability (Chlorophyll, Swift Swim) or a terrain move. */
    private fun fieldNeeds(m: Member): List<FieldKind> = listOfNotNull(FIELD_USER_ABILITIES[m.ability]?.takeIf { it.second >= 1.0 }?.first) +
        m.moves.flatMap { mv -> FIELD_USER_MOVES[mv.id].orEmpty().filter { it.second >= 0.7 }.map { it.first } }.distinct()

    /** The one Mega Stone holder that counts as Mega: the biggest base-stat gain (then species id). */
    private fun keptMega(ms: List<Member>): Member? =
        ms.filter { it.isMega }.minWithOrNull(compareBy<Member>({ -(it.effectiveBst - it.baseEffectiveBst) }, { it.id }))

    private fun power(ms: List<Member>, max: Double, r: MutableList<Reason>?): Double {
        val kept = keptMega(ms)
        val bst = ms.map { if (it.isMega && it !== kept) it.baseEffectiveBst else it.effectiveBst }
        // An ability drawback nobody lifts (spec 2026-12-25 §12) costs its share of the member's credit.
        val keep = ms.map { m -> 1.0 - (activeDrawback(m, ms, doubles)?.powerCut ?: 0.0) }
        val p = bst.map { ((it - 400) / 200.0).coerceIn(0.0, 1.0) }
        // Unspent Stat Points are stats the member doesn't have yet (one point is one stat point at level 50), so an
        // unfinished build can't grade as a finished one.
        val left = ms.map { (data.rules.maxSpTotal - legalSp(data, it.slot.sp).total).coerceAtLeast(0) }
        val raw = bst.indices.map { ((bst[it] - left[it] - 400) / 200.0).coerceIn(0.0, 1.0) }
        val withSp = raw.indices.map { raw[it] * keep[it] }
        if (r != null) {
            ms.indices.filter { keep[it] < 1.0 }.forEach { i ->
                val d = ms[i].drawback!!
                val cost = (max / ms.size) * raw[i] * d.powerCut
                r += Reason("drawback:${ms[i].id}:${d.ability}", d.reason, -cost, Tone.WARN)
            }
            r += Reason("power:avg", "Average base stats ${bst.average().roundToInt()}", 0.0, Tone.INFO)
            ms.indices.filter { p[it] < 0.25 }.forEach { i ->
                r += Reason("power:low:${ms[i].id}", "${ms[i].name} has low base stats (BST ${bst[i]})", -(max / ms.size) * (1 - p[i]), Tone.WARN)
            }
            ms.indices.filter { left[it] > 0 }.forEach { i ->
                r += Reason("power:sp:${ms[i].id}:${left[i]}", "${ms[i].name} has ${left[i]} Stat Points left", -(max / ms.size) * (p[i] - raw[i]) * keep[i], Tone.WARN)
            }
        }
        return max * withSp.average()
    }
}

/** Type balance reaches 0 at this many penalty points; a team open to two or three types keeps about half. */
internal const val TYPE_POINTS = 24.0

/** A single speed-control source counts this much of its credit. */
internal const val ONE_SOURCE = 0.75


/** What each attacker with an own-type attack that moves first adds to Speed control, and how far that alone takes it: speed control does more. */
private const val FIRST_STRIKE = 0.15
private const val FIRST_STRIKE_MAX = 0.75

/** One top tournament team for the Top teams part: its [name] and its members' places in the scored threats. */
class MetaTeamRef(val name: String, val members: IntArray)

/** Moves that stop Trick Room, Tailwind or set-up (owner 2026-12-26 videos). */
val STOP_MOVES = setOf("taunt", "encore", "imprison", "quash", FAKE_OUT, "haze", "clearsmog", "roar", "whirlwind")

/** What a disruption move really does to a setter: stops or delays a Trick Room or Tailwind, or removes stat boosts. */
enum class StopEffect { SPEED, BOOSTS }

/**
 * The effect of [moveId] on [m] (2026-12-26 effect table): Taunt stops both before they are used; Encore locks the setter into the move
 * it just used; Fake Out stops one turn; Quash moves it last; Imprison blocks Trick Room only when [m] knows Trick Room; Haze, Clear Smog,
 * Roar and Whirlwind remove boosts. Null for any other move: none of them touches Tailwind or Trick Room unless listed here.
 */
fun stopEffectOf(m: Member, moveId: String): Set<StopEffect>? = when (moveId) {
    "taunt", "encore" -> setOf(StopEffect.SPEED, StopEffect.BOOSTS)
    FAKE_OUT, "quash" -> setOf(StopEffect.SPEED)
    "imprison" -> if ("trickroom" in m.moveIds) setOf(StopEffect.SPEED) else null
    "haze", "clearsmog", "roar", "whirlwind" -> setOf(StopEffect.BOOSTS)
    else -> null
}

/** What [n] disruption tools are worth, 0..1: 1 is half, 2 most of it, 3 all; half tools in between. */
internal fun toolShare(n: Double): Double = when {
    n >= 3 -> 1.0
    n >= 2 -> 0.85 + 0.15 * (n - 2)
    n >= 1 -> 0.5 + 0.35 * (n - 1)
    else -> 0.5 * n
}

/** Feint gets through Protect, Unnerve and Knock Off take the Berry or Sash a foe would live with: they clear the way for a plan. */
internal fun opensTheWay(m: Member): Boolean = "feint" in m.moveIds || KNOCK_OFF in m.moveIds || m.ability == UNNERVE

/** Every effect [m]'s moves have on setters ([stopEffectOf]). */
fun stopEffects(m: Member): Set<StopEffect> = m.moveIds.flatMapTo(HashSet()) { stopEffectOf(m, it).orEmpty() }

/**
 * Setters' share of the top N's usage weight at which a team without disruption loses the whole part (about two of the top 20). A
 * share of the weight, not a count, so the part means the same at Top 10 and Top 50.
 */
private const val DISRUPT_SHARE = 0.16

/** Thinly answered physical threats' share of the top N's usage weight at which a team without Intimidate loses the whole part. */
private const val INTIMIDATE_SHARE = 0.16

/** An attacker that beats at least this share of the top threats (usage-weighted) is a late-game anchor. */
internal const val ANCHOR_SHARE = 0.6

/** Carriers' share of the top N's usage weight at which a weak spot counts in full: about two threats of the top 20 ([threatWeight]). */
private const val CARRIERS_SHARE = 0.10

/** Top teams: a member brought to under [RARELY_BROUGHT] of them costs this share of the part. A team of six where one never plays is a team of five. */
internal const val RARE_COST = 0.05

/** Abilities that block priority moves (Fake Out included) aimed at the holder: a setter with one is half covered. */
private val PRIORITY_BLOCKERS = setOf("armortail", "queenlymajesty", "dazzling")
