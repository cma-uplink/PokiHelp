package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.teams.megaTeamForm

/** A usage item is worth 20 plus 10 per share of sets: above every rule item (0-10, a Mega Stone up to about 12), most used first. */
const val USAGE_ITEM_BASE = 20.0
const val USAGE_ITEM_SHARE_WEIGHT = 10.0

/**
 * Item values (spec 5.7): each evaluator gives 0-10 and a reason for a member in its team. Items missing from the data, in
 * `notInChampionsItems` or not listed here are never suggested. [memberOf] builds (cached) member facts for a slot.
 */
class ItemAdvisor(
    private val data: GameData,
    private val doubles: Boolean,
    private val threats: List<Member>,
    private val scorer: TeamScorer,
    private val memberOf: (TeamSlot) -> Member?,
    private val threatTag: String = "Sample",
    /** Items never proposed. */
    private val bans: Bans = Bans.NONE,
    /** The Choice items that are normal on a species ([ChoiceUse]); no other is suggested. */
    private val choiceItems: (String) -> Set<String> = { CHOICE_ITEMS },
) {
    private fun name(id: String) = data.itemsById[id]?.name ?: id

    /** The member's Mega forms, one per Mega Stone of its species that Champions has. */
    fun megaForms(bare: Member): List<Member> = data.species
        .filter { it.isMega && it.megaItem != null && it.megaItem !in data.notInChampionsItems && it.megaItem in data.itemsById && megaTeamForm(data, it) == bare.species.id }
        .sortedBy { it.id }.mapNotNull { memberOf(bare.slot.copy(item = it.megaItem)) }

    /**
     * Every suggestible item for [bare] (its build without an item) among [others], unsorted. [otherMega]: another slot
     * holds a Mega Stone. [usage]: what players run on it; each of its items in the data and in Champions ranks above every
     * rule item, with its share, and keeps the rule's reasons after its own. An item that fights the set's moves ([itemMakesSense]: Choice
     * Specs on physical attacks, Assault Vest over Protect) is never one, however many players run it on another set.
     */
    fun values(bare: Member, others: List<Member>, needs: TeamNeeds, otherMega: Boolean, usage: SlotUsage? = null): List<ItemSuggestion> =
        ranked(bare, others, needs, otherMega, usage).filter {
            it.itemId !in bans.items && itemMakesSense(data, bare.slot, it.itemId) && (it.itemId !in CHOICE_ITEMS || it.itemId in choiceItems(bare.species.id))
        }

    private fun ranked(bare: Member, others: List<Member>, needs: TeamNeeds, otherMega: Boolean, usage: SlotUsage?): List<ItemSuggestion> {
        val rules = ruleValues(bare, others, needs, otherMega)
        if (usage == null) return rules
        val ruleReasons = rules.groupBy({ it.itemId }, { it.reasons })
        val used = usage.items.filter { (item, _) -> item.id in data.itemsById && item.id !in data.notInChampionsItems }.distinctBy { it.first.id }.map { (item, share) ->
            val own = Reason("usage:item", "On ${Math.round(share * 100)}% of sets", 0.0, Tone.GOOD)
            ItemSuggestion(item.id, USAGE_ITEM_BASE + USAGE_ITEM_SHARE_WEIGHT * share, listOf(own) + ruleReasons[item.id].orEmpty().flatten(), usage = share)
        }
        val usedIds = used.mapTo(HashSet()) { it.itemId }
        return used + rules.filter { it.itemId !in usedIds }
    }

    /** The rule-based items (spec 5.7), each 0-10 with its reasons. */
    private fun ruleValues(bare: Member, others: List<Member>, needs: TeamNeeds, otherMega: Boolean): List<ItemSuggestion> {
        val out = ArrayList<ItemSuggestion>()
        fun add(id: String, value: Double, vararg texts: String) {
            if (value <= 0 || id !in data.itemsById || id in data.notInChampionsItems) return
            out += ItemSuggestion(id, value, texts.map { Reason("item:$id", it, 0.0, Tone.GOOD) })
        }
        val m = bare
        val team = others + m
        val attacks = m.coverage.count { it.id != FAKE_OUT }
        val attacker = attacks >= 2
        // A Trick Room member needs a setter: itself or a teammate. Slow teammates alone set nothing.
        val trMember = m.slow && (needs.trSetter || Role.TRICK_ROOM in m.roles)

        val before = scorer.typePenalty(team)
        for (mega in megaForms(m)) {
            val stone = mega.slot.item!!
            val gain = mega.form.baseStats.total - m.species.baseStats.total
            val balance = before - scorer.typePenalty(others + mega)
            val v = 4 + (gain / 20.0).coerceIn(0.0, 4.0) + balance - if (otherMega) 6 else 0
            val ability = data.abilitiesById[mega.ability]?.name ?: mega.ability
            val text = "Mega Evolves: +$gain base stats, gains $ability." + if (otherMega) " Another Pokémon already holds a Mega Stone." else ""
            add(stone, v, text)
        }
        if (attacks >= 3 && !trMember) {
            val own = m.stats.spe
            val outsped = threats.filter { it.speed >= own && it.speed < own * 3 / 2 }.sortedByDescending { it.speed }
            val scarfed = effectiveSpeed(own, SpeedMods(scarf = true))
            var v = minOf(7.0, 2.0 + outsped.size)
            val texts = mutableListOf("Scarf: $scarfed Speed" + if (outsped.isEmpty()) "." else ", outspeeds ${outsped.take(2).joinToString(" and ") { it.name }} ($threatTag).")
            if (m.status.isNotEmpty()) { v /= 2; texts += "Locks it into one move: ${m.status.first().name} would be wasted" }
            add("choicescarf", v, *texts.toTypedArray())
        }
        if (attacker) {
            val band = if (m.physical) "choiceband" else "choicespecs"
            val four = m.moves.size == 4 && m.status.isEmpty()
            add(band, if (four) 6.0 else 2.0, "+50% ${if (m.physical) "Attack" else "Sp. Atk"}" + if (four) " with four attacks" else "",
                *(if (four) emptyArray() else arrayOf("Locks it into one move: its other moves would be wasted")))
            add("lifeorb", 5.0, "+30% damage, keeps Protect; costs 10% HP per hit")
            val se = threats.count { t -> m.coverage.any { mv -> app.pokihelp.core.domain.multiplier(data.typeChart, mv.type, t.types) > 1.0 } }
            add("expertbelt", minOf(5.0, 3.0 + 0.5 * se), "+20% on super-effective hits: $se threats ($threatTag)")
        }
        if (m.frail) {
            val enabler = when {
                Role.TRICK_ROOM in m.roles -> "Trick Room"
                Role.TAILWIND in m.roles -> "Tailwind"
                Role.FAKE_OUT in m.roles -> "Fake Out"
                else -> null
            }
            if (enabler != null) add("focussash", 5.0, "Survives one hit from full HP, so $enabler goes up.")
            else if (attacker) add("focussash", 3.0, "Survives one hit from full HP")
        }
        if (!m.frail) {
            if (m.status.isEmpty()) add("assaultvest", 5.0, "+50% Sp. Def; it has no status moves to lose.")
            add("sitrusberry", if (m.support) 4.0 else 3.0, "Heals a quarter of its HP once")
        }
        add("leftovers", if (doubles) 2.0 else 4.0, "Heals a little every turn")
        if (m.bulky && m.stats.def >= m.stats.spd) add("rockyhelmet", 2.0, "Hurts attackers that make contact")
        if (m.moves.any { it.id in SCREEN_MOVES }) add("lightclay", 5.0, "Screens last 8 turns, not 5")
        m.sets.keys.forEach { f ->
            if (f.weather) {
                val rock = WEATHER_ROCKS.entries.first { it.value == f }.key
                val users = team.sumOf { it.uses[f] ?: 0.0 } > 0
                add(rock, if (users) 5.0 else 2.0, "${f.label.replaceFirstChar { it.uppercase() }} lasts 8 turns, not 5")
            } else {
                add("terrainextender", 4.0, "${f.label} lasts 8 turns, not 5")
            }
        }
        if (m.grounded) team.flatMap { it.sets.keys }.filter { !it.weather }.distinct().forEach { f ->
            TERRAIN_SEEDS.entries.firstOrNull { it.value == f }?.let { add(it.key, 3.0, "Your team sets ${f.label}: a free defense boost") }
        }
        ALL_TYPES.forEachIndexed { t, type ->
            val x = m.takes[t]
            if (x <= 1.0) return@forEachIndexed
            val berry = RESIST_BERRY[type] ?: return@forEachIndexed
            val net = scorer.typeNet(team, t).first
            val carriers = threats.count { th -> th.damaging.any { it.type == type } }
            val v = minOf(6.0, 2.0 + (if (net > 0) 2.0 else 0.0) + (if (x >= 4) 1.0 else 0.0) + (if (carriers >= 2) 1.0 else 0.0))
            val weakCount = team.count { it.takes[t] > 1.0 }
            add(berry, v, "${name(berry)}: halves one $type hit" + if (net > 0) "; your team has ${typeWeaknesses(weakCount, type)}." else ".")
        }
        if (m.takesFrom("Normal") > 0) add(RESIST_BERRY.getValue("Normal"), 1.0, "Halves one Normal hit")
        if (m.bulky && attacker && m.takes.count { it > 1.0 } >= 2) add("weaknesspolicy", 3.0, "Bulky enough to take a super-effective hit and hit back harder")
        add("lumberry", 2.0 + if (threats.count { th -> th.moveIds.any { it in STATUS_SPREADERS } } >= 2) 1.0 else 0.0, "Cures one status condition")
        if ((Role.TAILWIND in m.roles || Role.TRICK_ROOM in m.roles) && m.ability != "prankster" && threats.any { th -> th.moveIds.any { it in TAUNT_MOVES } }) {
            add("mentalherb", 3.0, "Shrugs off Taunt or Encore once, so its setup goes up")
        }
        if (attacker) {
            TYPE_BOOSTERS.forEach { (item, type) -> if (type in m.types && m.damaging.any { it.type == type }) add(item, 2.0, "+20% to its $type moves") }
            add(if (m.physical) "muscleband" else "wiseglasses", 2.5, "+10% to its ${if (m.physical) "physical" else "special"} moves, no lock-in")
        }
        if (m.species.id == "pikachu") add("lightball", 6.0, "Doubles Pikachu's attacks")
        return out
    }

    /**
     * Ranks [all], marks items other slots hold ([heldBy]: item to slot), keeps [limit] free ones; [ownItem] (an owned build's
     * item) stays on top.
     */
    fun advice(all: List<ItemSuggestion>, heldBy: Map<String, Int>, limit: Int, ownItem: String? = null): ItemAdvice {
        val ranked = all.sortedWith(compareBy({ -it.value }, { it.itemId })).map { it.copy(takenBySlot = heldBy[it.itemId]) }
        var free = ranked.filter { it.takenBySlot == null }
        if (ownItem != null && ownItem in data.itemsById && heldBy[ownItem] == null) {
            val own = free.firstOrNull { it.itemId == ownItem }
            val saved = Reason("item:saved", "On your saved build", 0.0, Tone.INFO)
            free = listOf(ItemSuggestion(ownItem, own?.value ?: 0.0, listOf(saved) + own?.reasons.orEmpty())) + free.filter { it.itemId != ownItem }
        }
        val top = free.firstOrNull()?.value ?: 0.0
        return ItemAdvice(free.take(limit), ranked.firstOrNull { it.takenBySlot != null && it.value > top })
    }

    /**
     * Items for a whole team (spec 5.7 assignItems): [fixed] (owned-build items, by slot) first, a clash keeping the earlier
     * slot; then greedy over every (slot, item, value), highest first, at most one Mega Stone, and none for a slot in [noStone]
     * (Best 6 passes the members it scored as non-Mega: a stone there changes the ability, Intimidate included, and the grade).
     * Returns the slots and a reason per reassigned slot.
     */
    fun assign(slots: List<TeamSlot>, fixed: Map<Int, String>, noStone: Set<Int> = emptySet()): Pair<List<TeamSlot>, Map<Int, List<Reason>>> {
        val out = slots.toMutableList()
        val notes = HashMap<Int, MutableList<Reason>>()
        val taken = HashMap<String, Int>()
        val done = HashSet<Int>()
        val stones = data.species.mapNotNullTo(HashSet()) { it.megaItem }
        for (i in slots.indices.sorted()) {
            val item = fixed[i] ?: continue
            val holder = taken[item]
            if (holder == null) { taken[item] = i; done += i; out[i] = slots[i].copy(item = item) }
            else notes.getOrPut(i) { mutableListOf() } += Reason("item:clash", "${name(item)} is taken by ${data.speciesById[slots[holder].speciesId]?.name} (Item Clause)", 0.0, Tone.INFO)
        }
        val bare = slots.map { s -> s.speciesId?.let { memberOf(s.copy(item = null)) } }
        var mega = taken.keys.any { it in stones }
        val options = slots.indices.filter { it !in done && bare[it] != null }.flatMap { i ->
            val others = bare.filterIndexed { j, m -> j != i && m != null }.filterNotNull()
            values(bare[i]!!, others, TeamNeeds(others, threats) { a, d -> app.pokihelp.core.domain.multiplier(data.typeChart, a, d) }, mega)
                .map { Triple(i, it, it.value) }
        }.sortedWith(compareBy({ -it.third }, { it.first }, { it.second.itemId }))
        for ((i, s, _) in options) {
            if (i in done || s.itemId in taken) continue
            val isStone = s.itemId in stones
            if (isStone && (mega || i in noStone)) continue
            taken[s.itemId] = i
            done += i
            if (isStone) mega = true
            out[i] = slots[i].copy(item = s.itemId)
        }
        slots.indices.filter { it !in done && bare[it] != null }.forEach { out[it] = slots[it].copy(item = null) }
        return out to notes
    }
}

/** "1 Rock weakness", "3 Rock weaknesses". */
internal fun typeWeaknesses(count: Int, type: String): String = "$count $type " + if (count == 1) "weakness" else "weaknesses"
