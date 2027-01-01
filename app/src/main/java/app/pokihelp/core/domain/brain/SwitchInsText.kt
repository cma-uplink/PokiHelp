package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import kotlin.math.roundToInt

/*
 * Switch-in lines in battle terms (pivot spec §4). Every claim names the attack, the % taken or the immunity, and the follow-up risk:
 *   "Switch Heatran (OHKO) out of Garchomp's Earthquake: Rotom-Wash immune (Levitate), then Dragon Claw 31% · Grimmsnarl takes 28%, ..."
 *   "Air Balloon Heatran: immune once · ..."
 *   "No safe switch-in: Sneasler's Close Combat into Heatran (OHKO) · closest: Farigiraf takes 52%"
 */

/** How many switch-ins one line names. */
const val SWITCH_LINE_PIVOTS = 3

/** "61%": a share of HP, rounded. */
private fun switchPct(p: Double): String = "${p.roundToInt()}%"

private fun koWords(uses: Int): String = if (uses == 1) "OHKO" else "${uses}HKO"

private fun accNote(acc: Double): String = if (acc < 1.0) " (${(acc * 100).roundToInt()}% to hit)" else ""

/** "Flash Fire", "Air Balloon", "Flying": an immunity as players say it. */
fun immunityName(data: GameData, id: String): String =
    data.abilitiesById[id]?.name ?: data.itemsById[id]?.name ?: if (id == "fails") "it fails" else id

/** The abilities that change a move's type, as players say them. */
private val TYPE_ABILITY_NAMES = mapOf(
    "liquidvoice" to "Liquid Voice", "pixilate" to "Pixilate", "aerilate" to "Aerilate", "refrigerate" to "Refrigerate",
    "galvanize" to "Galvanize", "dragonize" to "Dragonize", "normalize" to "Normalize",
)

/**
 * [move] named for a Pokémon with [ability]: when the ability changes its type, the new type and the ability follow
 * ("Hyper Voice (Water, Liquid Voice)", "Hyper Voice (Fairy, Pixilate)"); otherwise its name alone.
 */
fun typedMoveName(ability: String?, move: Move): String {
    val type = AbilityEffects.typeAfterAbility(ability, move)
    if (ability == null || type == move.type) return move.name
    return "${move.name} ($type, ${TYPE_ABILITY_NAMES[ability] ?: ability.replaceFirstChar(Char::uppercaseChar)})"
}

/** "Garchomp's Earthquake"; "Primarina's Hyper Voice (Water, Liquid Voice)" when its ability changes the type. */
fun switchAttackName(case: SwitchCase): String = "${case.threat.member.name}'s ${typedMoveName(case.threat.member.ability, case.attack)}"

/**
 * One switch-in in a line: "Rotom-Wash immune (Levitate), then Dragon Claw 38%, beats it: OHKO with Hydro Pump",
 * "Clawitzer immune once (Air Balloon), then Dragon Claw 30%", "Swampert takes 31%, safe once: Draco Meteor then KOs it".
 */
fun pivotPhrase(data: GameData, p: Pivot): String = buildString {
    val name = p.member.name
    when {
        p.immunity != null && p.once -> append("$name immune once (${immunityName(data, p.immunity)})")
        p.immunity != null -> append("$name immune (${immunityName(data, p.immunity)})")
        else -> append("$name takes ${switchPct(p.taken)}")
    }
    p.followUp?.let { f ->
        when {
            f.kos -> append(", safe once: ${f.move.name}${accNote(f.accuracy)} then KOs it")
            f.percent <= 0.0 -> append(", none of its attacks hurt it")
            else -> append(", then ${f.move.name} ${switchPct(f.percent)}")
        }
    }
    p.beats?.let { b -> b.uses?.let { append(", beats it: ${koWords(it)} with ${data.movesById[b.moveId]?.let { mv -> typedMoveName(p.member.ability, mv) } ?: b.moveId}${p.beatsNote}") } }
}

/** "Wide Guard from Pelipper blocks it", "Rage Powder from Sinistcha draws it (takes 30%)", "Storm Drain on Tatsugiri draws it". */
fun coverPhrase(data: GameData, c: SwitchCover): String = when (c.kind) {
    CoverKind.WIDE_GUARD -> "Wide Guard from ${c.member.name} blocks it"
    CoverKind.REDIRECT -> "${c.move?.name ?: "Follow Me"} from ${c.member.name} draws it (takes ${switchPct(c.taken)})"
    CoverKind.ABILITY_REDIRECT -> "${c.member.ability?.let { immunityName(data, it) } ?: "Its ability"} on ${c.member.name} draws it"
}

/**
 * The case as one line: "Switch Heatran (OHKO) out of Garchomp's Earthquake: Rotom-Wash immune (Levitate), then Dragon Claw 38% ·
 * Grimmsnarl takes 28%, then Dragon Claw 45%"; with no switch-in "No safe switch-in: Sneasler's Close Combat into Heatran (OHKO) ·
 * closest: Farigiraf takes 52%". Its own Air Balloon leads: "Air Balloon Heatran: immune once · ...". Covers follow.
 */
fun switchCaseLine(data: GameData, case: SwitchCase): String = groupLine(data, listOf(case))

/**
 * An open hole for Check gaps, Improve and the score's lines (coordinator 2026-12-27): "No safe switch-in into Sneasler's Close Combat:
 * closest Meganium takes 38%".
 */
fun switchHoleLine(case: SwitchCase): String =
    "Nobody switches safely into ${switchAttackName(case)}${accNote(case.accuracy)}" + (case.closest?.let { ": ${it.member.name} comes closest and takes ${switchPct(it.taken)}" } ?: "")

/**
 * A threat's lines, one per attack and outcome: members the same attack threatens with the same switch-ins share a line ("No safe
 * switch-in: Sneasler's Close Combat into Heatran (OHKO), Clawitzer, Grimmsnarl or Swampert (2HKO) · closest: Meganium takes 38%").
 */
fun switchThreatLines(data: GameData, t: ThreatSwitchIns): List<String> =
    t.cases.groupBy { it.attack.id }.values.flatMap { same -> same.groupBy { outcome(data, it) }.values.map { groupLine(data, it) } }

/** Everything after the member names: two cases with the same outcome share a line. */
private fun outcome(data: GameData, c: SwitchCase): String = buildString {
    append(c.selfBalloon)
    append(c.pivots.take(SWITCH_LINE_PIVOTS).joinToString { pivotPhrase(data, it) })
    append(c.closest?.let { "${it.member.name}${it.taken.roundToInt()}" })
    append(c.covers.joinToString { coverPhrase(data, it) })
}

/** "Heatran (OHKO)", "Heatran (OHKO), Clawitzer or Swampert (2HKO)": most hurt first; [and] joins the last with "and". */
private fun targets(cs: List<SwitchCase>, and: Boolean): String {
    val groups = cs.groupBy { it.hitsToKo }.toSortedMap().map { (uses, g) -> g.map { it.threatened.name } to koWords(uses) }
    val names = groups.flatMap { (ns, ko) -> ns.mapIndexed { i, n -> if (i == ns.lastIndex) "$n ($ko)" else n } }
    if (names.size == 1) return names[0]
    return names.dropLast(1).joinToString(", ") + (if (and) " and " else " or ") + names.last()
}

private fun groupLine(data: GameData, cs: List<SwitchCase>): String {
    val case = cs.first()
    val atk = switchAttackName(case) + accNote(case.accuracy)
    val self = if (case.selfBalloon) "Air Balloon ${case.threatened.name}: immune once · " else ""
    val covers = case.covers.map { coverPhrase(data, it) }
    if (case.pivots.isEmpty()) {
        val head = "${self}No safe switch-in${if (case.selfBalloon) " once it pops" else ""}: $atk into ${targets(cs, and = true)}"
        val closest = case.closest?.let { "closest: ${it.member.name} takes ${switchPct(it.taken)}" }
        return (listOf(head) + listOfNotNull(closest) + covers).joinToString(" · ")
    }
    val head = "${self}Switch ${targets(cs, and = false)} out of $atk: "
    return head + (case.pivots.take(SWITCH_LINE_PIVOTS).map { pivotPhrase(data, it) } + covers).joinToString(" · ")
}

/** "Your Swampert's Earthquake: Talonflame immune (Flying) · Heatran immune once (Air Balloon) · Meganium takes 20%". */
fun spreadSynergyLine(data: GameData, s: SpreadSynergy): String =
    "Your ${s.user.name}'s ${typedMoveName(s.user.ability, s.move)}: " + s.partners.sortedBy { if (it.immunity != null) 0 else 1 }.joinToString(" · ") { p ->
        when {
            p.immunity != null && p.once -> "${p.member.name} immune once (${immunityName(data, p.immunity)})"
            p.immunity != null -> "${p.member.name} immune (${immunityName(data, p.immunity)})"
            else -> "${p.member.name} takes ${switchPct(p.taken)}"
        }
    }

/** "17 of 19 threats covered"; "No top threat 2HKOs your team" with no case. */
fun switchInsSummary(r: SwitchInReport): String =
    if (r.threatsTotal == 0) "No top threat 2HKOs your team" else "${r.threatsCovered} of ${r.threatsTotal} threats covered"

/** A threat's header in the list, by attack: "Garchomp: 2 of 3 attacks covered", "Sneasler: covered". */
fun threatSwitchHeader(t: ThreatSwitchIns): String {
    val attacks = t.cases.groupBy { it.attack.id }.values
    val n = attacks.count { cs -> cs.all { it.covered } }
    val name = t.threat.member.name
    return if (n == attacks.size) "$name: covered" else "$name: $n of ${attacks.size} ${if (attacks.size == 1) "attack" else "attacks"} covered"
}

/**
 * [m]'s best switch-in job on its team, for a Best 6 pick's reasons (pivot spec 3): the heaviest threat's attack it switches into for a
 * teammate, a safe switch-in before a safe-once one, one that beats the threat first. "Switches into Garchomp's Earthquake for Heatran:
 * immune (Levitate), then Dragon Claw 38%, beats it: OHKO with Ice Beam". Null when it is no one's switch-in.
 */
fun pickSwitchLine(data: GameData, report: SwitchInReport, m: Member): String? {
    val best = report.cases.mapNotNull { c -> c.pivots.firstOrNull { it.member === m || it.member.slot == m.slot }?.let { c to it } }
        .maxWithOrNull(compareBy<Pair<SwitchCase, Pivot>>({ if (it.second.safety == SwitchSafety.SAFE) 1 else 0 }, { it.first.threat.weight }, { if (it.second.beats != null) 1 else 0 }))
        ?: return null
    val (case, pivot) = best
    val phrase = pivotPhrase(data, pivot).removePrefix(pivot.member.name).trimStart()
    return "Switches into ${switchAttackName(case)}${accNote(case.accuracy)} for ${case.threatened.name}: $phrase"
}
