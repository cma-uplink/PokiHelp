package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.feature.teams.battleSpecies

/** What a set check flags (coach item 3). */
enum class SetFlagKind { ITEM_CLASH, SPEED_NATURE, SPEED_SP, RARE_MOVE }

/**
 * One thing wrong with a member's set, its one-tap [fix] (the whole slot after the fix; null when no fix is safe), what the fix does
 * ([fixText]; [gain]: the first duel it wins, or null) and what it costs ([cost], "Loses: …" lines, never empty when there is a fix).
 */
data class SetFlag(
    val slot: Int, val kind: SetFlagKind, val text: String, val fix: TeamSlot?, val fixText: String?, val gain: String?, val cost: List<String>,
)

/** A move counts as rare on a species below this share of its sets (and outside its 8 most used moves). */
const val RARE_MOVE_SHARE = 0.05

/** Moves a species' rank list must hold before a move outside it reads as rare: a short list says too little. */
private const val RARE_LIST_MIN = 8

/** Speed SP above the least that passes the same top threats counts as waste from this many points (a smaller gap is rounding). */
const val SPEED_WASTE_MIN = 8

/** This many tournament teams with the same Pokémon, item and move make it a played set, whatever the species' average says. */
const val PLAYED_MIN = 2

/** A fix must raise the team's score by at least this much (less rounds to +0.0). */
const val FLAG_GAIN_MIN = 0.05

/** Moves a Choice item is held for: they hand it to the foe. */
private val ITEM_SWAPS = setOf("trick", "switcheroo")

/** Flags that are only worth reading when the app can do better: a rare move or fast spread that no fix improves is a good one. */
private val OPINIONS = setOf(SetFlagKind.SPEED_SP, SetFlagKind.RARE_MOVE)

/** Every member of every team in [file], for [BrainContext.played]; none from the sample file. */
fun playedSlots(file: TournamentFile?): List<TeamSlot> =
    file?.takeIf { it.label != SAMPLE_LABEL }?.tournaments.orEmpty().flatMap { t -> t.teams.flatMap { it.slots } }.filter { it.speciesId != null }

/** How many tournament teams run [moveId] on [slot]'s species with its item. */
private fun playedOn(b: DefaultTeamBrain, slot: TeamSlot, moveId: String): Int =
    b.context.played.count { it.speciesId == slot.speciesId && it.item == slot.item && moveId in it.moves }

/** [slot]'s own row in the Smogon file: its battle form's (a Mega's), else its species'. */
private fun fileUsage(b: DefaultTeamBrain, slot: TeamSlot): SlotUsage? =
    (b.context.usageFor as? SlotUsageLookup)?.let { l -> battleSpecies(b.data, slot)?.let { l.fromFile(it.id) } ?: slot.speciesId?.let(l::fromFile) }

/**
 * The flags worth showing on [team] with what each fix is worth to its score (null without a fix). A rare move or Speed that the app can't
 * improve on is left out: complaining about it with no better answer is wrong (owner 2026-12-31, Choice Scarf Final Gambit Staraptor).
 */
fun soundFlags(b: DefaultTeamBrain, team: List<TeamSlot>, flags: List<SetFlag>, checkCancel: () -> Unit = {}): List<Pair<SetFlag, Double?>> {
    if (flags.none { it.fix != null }) return flags.filter { it.kind !in OPINIONS }.map { it to null }
    val now = b.score(team, checkCancel).total
    return flags.mapNotNull { f ->
        checkCancel()
        val gain = f.fix?.let { fix -> b.score(team.toMutableList().also { it[f.slot] = fix }, checkCancel).total - now }
        if (f.kind in OPINIONS && (gain == null || gain < FLAG_GAIN_MIN)) null else f to gain
    }
}

/** Every member's flags, in slot order. */
fun teamSetCheck(b: DefaultTeamBrain, team: List<TeamSlot>): List<SetFlag> = team.indices.flatMap { setCheck(b, team, it) }

/**
 * Set check for slot [i] (coach 2026-12-27; floor: no noise). It flags, each with a fix and its cost:
 * - an item that clashes with the set: a Choice item or Assault Vest with a status move, Light Clay with no screen, Choice Scarf on a
 *   slow member of a Trick Room team;
 * - a nature that raises Speed on a slow member of a Trick Room team;
 * - Speed SP that pass or tie no top threat the member would not pass or tie anyway (on a Trick Room team, a slow member's Speed SP that
 *   pass none), never a Speed players run on it, a fast attacker's full Speed or a Final Gambit user's;
 * - a move almost nobody runs on that species (outside its 8 most used and under [RARE_MOVE_SHARE] of sets), never a key move (Protect, Fake
 *   Out, Trick Room…), never a move in its live top moves and never one tournament teams run with the same item ([PLAYED_MIN]).
 * Show them through [soundFlags].
 */
fun setCheck(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int): List<SetFlag> {
    val slot = team.getOrNull(i)?.takeIf { it.speciesId != null } ?: return emptyList()
    val m = b.member(slot) ?: return emptyList()
    val ms = b.membersOf(team)
    val tr = speedPlan(ms) == SpeedPlan.TRICK_ROOM
    // A slow member of a Trick Room team (not its setter) wants to move last outside Trick Room and first under it.
    val trMember = tr && m.slow && Role.TRICK_ROOM !in m.roles
    return listOfNotNull(itemClash(b, team, i, m, trMember)) + listOfNotNull(speedNature(b, team, i, m, trMember)) +
        listOfNotNull(speedPoints(b, team, i, m, tr, trMember)) + rareMoves(b, team, i, m, ms)
}

private fun itemName(b: DefaultTeamBrain, id: String) = b.data.itemsById[id]?.name ?: id
private fun moveName(b: DefaultTeamBrain, id: String) = b.data.movesById[id]?.name ?: id

/** The flag with its fix's duel facts: the first gain line and up to two cost lines ([extraCost] first), or "Loses: no top-N matchup". */
private fun flag(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, kind: SetFlagKind, text: String, fix: TeamSlot?, fixText: String?, extraCost: List<String> = emptyList()): SetFlag {
    // What the player locked is theirs: the problem is still named, but no tap changes it.
    if (fix == null || changesLocked(team[i], fix)) return SetFlag(i, kind, text, null, null, null, emptyList())
    val after = team.toMutableList().also { it[i] = fix }
    val facts = matchupFacts(b, team, after, i)
    val cost = (extraCost + facts.costLines).take(2).ifEmpty { listOf(facts.noCost) }
    return SetFlag(i, kind, text, fix, fixText, facts.gainLines.firstOrNull(), cost)
}

/** Whether [fix] changes a detail the player locked on [was]. */
private fun changesLocked(was: TeamSlot, fix: TeamSlot): Boolean = was.locks.item && fix.item != was.item || was.locks.ability && fix.ability != was.ability ||
    was.locks.nature && fix.nature != was.nature || was.locks.points && fix.sp != was.sp || was.keep.any { was.moves.getOrNull(it) != null && fix.moves.getOrNull(it) != was.moves[it] }

/** The most used item for [slot]'s species that no teammate holds and that passes [ok]; null without usage. */
private fun usageItem(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, ok: (String) -> Boolean): String? {
    val usage = b.builds.usageOf(team[i]) ?: return null
    val held = team.filterIndexed { j, s -> j != i && s.speciesId != null }.mapNotNullTo(HashSet()) { it.item }
    return usage.items.map { it.first.id }.firstOrNull { it !in held && it !in b.megaStones && itemMakesSense(b.data, team[i], it) && ok(it) }
}

/**
 * The attack that best takes move place [place] for [slot]: its species' most used attack not on the set, else the brain's own top
 * option for that place (Mega Launcher, STAB and coverage counted); null when there is none.
 */
internal fun attackFor(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, place: Int): String? {
    val slot = team[i]
    val species = b.data.speciesById[slot.speciesId] ?: return null
    fun attack(id: String) = b.data.movesById[id]?.let { it.category != "Status" && it.power > 0 && it.id != FAKE_OUT && !unboostedMove(it, slot.item) } == true
    b.builds.usageOf(slot)?.moves?.map { it.first.id }?.firstOrNull { it in species.learnset && it !in slot.moves && attack(it) }?.let { return it }
    return b.buildFor(team, i).options.firstOrNull { it.place == place }?.options?.map { it.moveId }?.firstOrNull { it !in slot.moves && attack(it) }
}

private fun itemClash(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, m: Member, trMember: Boolean): SetFlag? {
    val slot = team[i]
    val item = slot.item ?: return null
    val name = itemName(b, item)
    // Trick with a Choice item is the plan, and so is what tournament teams run with this item.
    val statusMoves = m.status.filter { !(it.id in ITEM_SWAPS && item in CHOICE_ITEMS) && playedOn(b, slot, it.id) < PLAYED_MIN }
    // A Choice item or Assault Vest with a status move: the status move locks the set (Choice) or can't be chosen (Assault Vest).
    if ((item in CHOICE_ITEMS || item == "assaultvest") && statusMoves.isNotEmpty()) {
        val mv = statusMoves.first()
        val text = if (item == "assaultvest") "$name blocks status moves: ${mv.name} can't be chosen"
        else "$name and ${mv.name} clash: once it uses ${mv.name} it is locked into it"
        // Players' own choice decides the fix: keep the item when it is the species' most used one (or there is no usage), else keep the move.
        val usageTop = b.rawBuilds.usageOf(slot)?.items?.firstOrNull()?.first?.id
        val keepItem = usageTop == null || usageTop == item
        if (!keepItem) {
            val other = usageItem(b, team, i) { it !in CHOICE_ITEMS && it != "assaultvest" }
            if (other != null) return flag(b, team, i, SetFlagKind.ITEM_CLASH, text, slot.copy(item = other), "Hold ${itemName(b, other)} (its most used item)", listOf("Loses: $name"))
        }
        val place = slot.moves.indexOf(mv.id)
        val attack = attackFor(b, team, i, place) ?: return flag(b, team, i, SetFlagKind.ITEM_CLASH, text, null, null)
        val fix = slot.copy(moves = slot.moves.toMutableList().also { it[place] = attack })
        return flag(b, team, i, SetFlagKind.ITEM_CLASH, text, fix, "${mv.name} → ${moveName(b, attack)}",
            listOf(if (mv.id in PROTECT_MOVES) "Loses: ${mv.name}: it can no longer block a turn of attacks" else "Loses: ${mv.name}"))
    }
    if (item == "lightclay" && m.moveIds.none { it in SCREEN_MOVES }) {
        val other = usageItem(b, team, i) { it != "lightclay" }
        return flag(b, team, i, SetFlagKind.ITEM_CLASH, "$name does nothing without Reflect, Light Screen or Aurora Veil", other?.let { slot.copy(item = it) }, other?.let { "Hold ${itemName(b, it)} (its most used item)" })
    }
    if (item == "choicescarf" && trMember) {
        val other = usageItem(b, team, i) { it != "choicescarf" }
        return flag(b, team, i, SetFlagKind.ITEM_CLASH, "$name makes ${m.name} faster: under your Trick Room it moves later", other?.let { slot.copy(item = it) }, other?.let { "Hold ${itemName(b, it)} (its most used item)" })
    }
    return null
}

/** The −Speed nature that keeps [m]'s job: Quiet for a special attacker, Brave for a physical one, else Relaxed or Sassy by its bulk. */
internal fun trickRoomNature(m: Member): Nature = when {
    !m.support && m.physical -> Nature.BRAVE
    !m.support -> Nature.QUIET
    m.slot.sp.def >= m.slot.sp.spd -> Nature.RELAXED
    else -> Nature.SASSY
}

/** [sp] with its Speed points moved to HP, then to the defence the spread already favours (capped per stat). */
internal fun speedToBulk(sp: Stats, keep: Int, maxPer: Int): Stats {
    var left = sp.spe - keep
    var hp = sp.hp
    var def = sp.def
    var spd = sp.spd
    val toHp = minOf(left, maxPer - hp); hp += toHp; left -= toHp
    if (def >= spd) { val d = minOf(left, maxPer - def); def += d; left -= d; val s = minOf(left, maxPer - spd); spd += s; left -= s }
    else { val s = minOf(left, maxPer - spd); spd += s; left -= s; val d = minOf(left, maxPer - def); def += d; left -= d }
    return Stats(hp, sp.atk, def, sp.spa, spd, keep + left)
}

/** Top threats [slot] ties on Speed with [spe] Speed SP: a tie wins half the time, so it counts as something gained. */
private fun ties(b: DefaultTeamBrain, slot: TeamSlot, spe: Int, tailwind: Boolean): Set<Int> {
    val speed = memberFacts(b.data, slot.copy(sp = slot.sp.copy(spe = spe)))?.speed ?: return emptySet()
    return b.threats.indices.filterTo(HashSet()) { k -> val s = b.threats[k].speed; speed == s || tailwind && speed * 2 == s }
}

/** Top threats [m] outspeeds with [spe] Speed SP (and, with [tailwind], under its own Tailwind): indices into the threats. */
private fun passes(b: DefaultTeamBrain, slot: TeamSlot, spe: Int, tailwind: Boolean): Set<Int> {
    val speed = memberFacts(b.data, slot.copy(sp = slot.sp.copy(spe = spe)))?.speed ?: return emptySet()
    return b.threats.indices.filterTo(HashSet()) { k -> val s = b.threats[k].speed; speed > s || tailwind && speed * 2 > s }
}

private fun speedNature(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, m: Member, trMember: Boolean): SetFlag? {
    val slot = team[i]
    if (!trMember || slot.nature.plus != Stat.SPE) return null
    val nature = trickRoomNature(m)
    val fix = slot.copy(nature = nature, sp = speedToBulk(slot.sp, 0, b.data.rules.maxSpPerStat))
    val lost = passes(b, slot, slot.sp.spe, false) - passes(b, fix, 0, false)
    val outside = lost.minOrNull()?.let { "Loses: outspeeds ${b.threats[it].name} outside Trick Room" }
    return flag(
        b, team, i, SetFlagKind.SPEED_NATURE, "${slot.nature.displayName} raises Speed: under your Trick Room ${m.name} moves later",
        fix, "${nature.displayName}, Speed SP to bulk", listOfNotNull(outside),
    )
}

private fun speedPoints(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, m: Member, tr: Boolean, trMember: Boolean): SetFlag? {
    val slot = team[i]
    val spe = slot.sp.spe
    if (spe < SPEED_WASTE_MIN || (trMember && slot.nature.plus == Stat.SPE)) return null
    // One of the species' 3 most used spreads is a proven benchmark even when it sits outside the top threats: never flagged.
    if (b.builds.usageOf(slot)?.spreads?.take(3)?.any { (n, sp) -> n == slot.nature && sp == slot.sp } == true) return null
    // The live ladder never says which nature and points go together; the Smogon file does.
    if (fileUsage(b, slot)?.spreads?.any { (n, sp) -> n == slot.nature && sp.spe == spe } == true) return null
    if (!trMember) {
        // Final Gambit only trades when it moves first, and a fast attacker's full Speed wins ties and foes outside the top list.
        if (FINAL_GAMBIT in m.moveIds || spe == b.data.rules.maxSpPerStat && !m.support && !m.slow) return null
    }
    val tailwind = !tr && b.membersOf(team).any { Role.TAILWIND in it.roles }
    val now = passes(b, slot, spe, tailwind)
    val even = ties(b, slot, spe, tailwind)
    // The least Speed SP that pass the same top threats; a slow Trick Room member that passes none wants none.
    val least = (0..spe).first { passes(b, slot, it, tailwind) == now && ties(b, slot, it, tailwind) == even }
    // Nor is a fast attacker ever told to give up all of its Speed.
    if (spe - least < SPEED_WASTE_MIN || least == 0 && !trMember && !m.support && !m.slow) return null
    val waste = spe - least
    val fix = slot.copy(sp = speedToBulk(slot.sp, least, b.data.rules.maxSpPerStat))
    val text = when {
        trMember && least == 0 -> "$spe Speed SP pass no top-${b.threats.size} threat; under your Trick Room they make ${m.name} move later"
        least == 0 -> "$spe Speed SP pass no top-${b.threats.size} threat it doesn't pass anyway"
        else -> "$spe Speed SP pass the same top-${b.threats.size} threats as $least; $waste serve no benchmark"
    }
    return flag(b, team, i, SetFlagKind.SPEED_SP, text, fix, "Move $waste Speed SP to bulk")
}

private fun rareMoves(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, m: Member, ms: List<Member>): List<SetFlag> {
    val slot = team[i]
    val usage = b.rawBuilds.usageOf(slot) ?: return emptyList()
    val ranked = usage.moves.sortedByDescending { it.second }
    if (ranked.size < RARE_LIST_MIN) return emptyList()
    val species = b.data.speciesById[slot.speciesId] ?: return emptyList()
    val others = ms.filter { it !== m }
    val file = fileUsage(b, slot)?.moves.orEmpty().sortedByDescending { it.second }
    val src = if (usage.live) "live" else "Smogon"
    return slot.moves.withIndex().mapNotNull { (place, id) ->
        id ?: return@mapNotNull null
        if (keyMoveGroup(id) != null) return@mapNotNull null
        if ((id == PERISH_SONG || id in TRAP_MOVES) && perishPlan(ms) != null) return@mapNotNull null
        val rank = ranked.indexOfFirst { it.first.id == id }
        if (rank in 0 until 8 || (rank >= 0 && ranked[rank].second >= RARE_MOVE_SHARE)) return@mapNotNull null
        // A list that stops above the threshold says nothing about what is below it.
        if (rank < 0 && ranked.last().second >= RARE_MOVE_SHARE) return@mapNotNull null
        // The form's own Smogon row (a live row can mix a Mega and its base form), and what tournament teams run with this very item.
        val own = file.indexOfFirst { it.first.id == id }
        if (own in 0 until 8 || own >= 0 && file[own].second >= RARE_MOVE_SHARE || playedOn(b, slot, id) >= PLAYED_MIN) return@mapNotNull null
        // The team's only source of a job (speed control, Fake Out…) is never rare enough to drop.
        val job = jobsOf(m).filter { it != Job.ATTACKER }
        val withoutMove = memberFacts(b.data, slot.copy(moves = slot.moves.toMutableList().also { it[place] = null }))?.let { jobsOf(it) } ?: emptySet()
        if (job.any { it !in withoutMove && others.none { o -> it in jobsOf(o) } }) return@mapNotNull null
        val name = moveName(b, id)
        val where = if (rank < 0) "not in ${m.name}'s ${ranked.size} most used moves ($src)" else "#${rank + 1} of ${m.name}'s moves ($src)"
        val was = b.data.movesById[id]
        val pick = ranked.map { it.first }.firstOrNull { mv -> mv.id in species.learnset && mv.id !in slot.moves && mv.id !in b.bans.moves && was != null && standsInFor(m, was, mv) }
        val fix = pick?.let { slot.copy(moves = slot.moves.toMutableList().also { it[place] = pick.id }) }
        flag(b, team, i, SetFlagKind.RARE_MOVE, "$name is rare on ${m.name}: $where", fix, pick?.let { "$name → ${it.name} (most used)" }, listOf("Loses: $name"))
    }
}

/**
 * Whether [new] does [was]'s work on [m]'s set: the same category (so the stat its points and nature are for), never the stat its nature
 * lowers, no first-turn move on a Choice item, and the same type when [was] is its only attack of one of its own types.
 */
internal fun standsInFor(m: Member, was: Move, new: Move): Boolean {
    if (new.category != was.category) return false
    if (was.category == "Status") return true
    val stat = if (new.category == "Physical") Stat.ATK else Stat.SPA
    if (new.power <= 0 || m.slot.nature.minus == stat || new.id == FAKE_OUT && m.slot.item in CHOICE_ITEMS) return false
    val onlyStab = was.type in m.types && m.damaging.none { it.id != was.id && it.type == was.type }
    return !onlyStab || new.type == was.type
}

/**
 * [f] as an Improve team row (coach item 3): "Clawitzer: Protect → Dragon Pulse", its flag, gain and cost lines as the reason, and the
 * score change. Its [Change.apply] puts in only the fields the fix changed, and only while the slot still holds the same species (a
 * swap ticked on the same slot wins). Null without a fix.
 */
fun setFixChange(b: DefaultTeamBrain, team: List<TeamSlot>, f: SetFlag): Change? {
    val fix = f.fix ?: return null
    val was = team[f.slot]
    val name = b.member(was)?.name ?: return null
    val gain = b.score(team.toMutableList().also { it[f.slot] = fix }).total - b.score(team).total
    val reason = (listOf(f.text) + listOfNotNull(f.gain) + f.cost).joinToString("\n")
    val kind = if (fix.item != was.item && fix.moves == was.moves) ChangeKind.ITEM else ChangeKind.SET
    return Change(f.slot, kind, name, "Set check", f.fixText ?: "Fix", reason, gain) { s ->
        if (s.speciesId != was.speciesId) s
        else s.copy(
            item = if (fix.item != was.item) fix.item else s.item,
            nature = if (fix.nature != was.nature) fix.nature else s.nature,
            sp = if (fix.sp != was.sp) fix.sp else s.sp,
            moves = if (fix.moves != was.moves) s.moves.mapIndexed { i, m -> if (fix.moves[i] != was.moves[i]) fix.moves[i] else m } else s.moves,
        )
    }
}
