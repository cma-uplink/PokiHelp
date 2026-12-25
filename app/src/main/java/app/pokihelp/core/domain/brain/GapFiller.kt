package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.teams.slotWithSpecies

/**
 * Fill the gaps (spec 5.9). Pass 1 scores every pool candidate's own build in [target]; pass 2 re-proposes the top ones'
 * builds for this team, gives each the best free item and re-scores. Also scores swaps: [target] may hold a member.
 */
class GapFiller(private val brain: DefaultTeamBrain) {
    private val data = brain.data

    /**
     * The top [limit] owned and not-owned suggestions for [target], one per species ([oneFormEach] keeps one of a male and female form).
     * [keep] filters by the candidate's facts (role, resistance). [pass2] candidates per group get team-context builds. Order: the
     * gain moved by the pick's fit with the team ([pickFit]: speed plan, Iron Ball, weather), whose notes join the reasons.
     */
    fun rank(
        slots: List<TeamSlot>, target: Int, keep: (Member) -> Boolean, limit: Int, pass2: Int = 20, checkCancel: () -> Unit = {},
    ): Pair<List<Suggestion>, List<Suggestion>> {
        val othersSlots = slots.filterIndexed { i, s -> i != target && s.speciesId != null }
        val others = brain.membersOf(othersSlots)
        // Species Clause; a swap never brings back the member it replaces.
        val nums = (others + listOfNotNull(slots.getOrNull(target)?.let(brain::member))).mapTo(HashSet()) { it.species.num }
        val before = brain.scorer.score(brain.membersOf(slots))
        val beforeFast = before.total
        val plan = pickPlan(others)
        fun fit(m: Member) = pickFit(data, others, m, plan)

        fun firstPass(pool: List<PoolEntry>): List<Pair<PoolEntry, Double>> = pool.mapNotNull { e ->
            checkCancel()
            val species = data.speciesById[e.candidate.speciesId] ?: return@mapNotNull null
            if (species.num in nums) return@mapNotNull null
            val m = brain.member(e.candidate.slot) ?: return@mapNotNull null
            if (!keep(m)) return@mapNotNull null
            e to brain.scorer.score(others + m, explain = false).total - beforeFast + fit(m).rank
        }.sortedWith(compareBy({ -it.second }, { it.first.candidate.speciesId }, { it.first.candidate.buildLabel ?: "" }))
            .distinctBy { it.first.candidate.speciesId }

        val needs = brain.builds.needs(others)
        val heldBy = othersSlots.mapNotNull { it.item }.toSet()
        val otherMega = others.any { it.isMega }

        fun secondPass(first: List<Pair<PoolEntry, Double>>): List<Suggestion> = first.take(maxOf(pass2, limit)).map { (e, _) ->
            checkCancel()
            val c = e.candidate
            var slot = c.slot
            if (c.source == BuildSource.PROPOSED) {
                val built = brain.builds.propose(slotWithSpecies(TeamSlot(), data.speciesById.getValue(c.speciesId)), others, needs).slot
                if (brain.member(built)?.let(keep) == true) slot = built
            }
            if (slot.item == null || slot.item in heldBy) slot = withBestItem(slot, others, needs, heldBy, otherMega, keep)
            val m = brain.member(slot)!!
            val after = brain.scorer.score(others + m)
            val f = fit(m)
            Suggestion(c.copy(slot = slot), after.total - before.total, withFit(reasonsFor(before, after, e.notes, m), f)) to f.rank
        }.sortedWith(compareBy({ -(it.first.gain + it.second) }, { it.first.candidate.speciesId })).take(limit).map { it.first }

        return secondPass(firstPass(brain.ownedPool)) to secondPass(firstPass(brain.notOwnedPool))
    }

    /** [slot] with the best item no other slot holds (none when nothing fits). */
    /** [slot] with the best item no other slot holds (none when nothing fits); a Mega Stone only when the Mega still passes [keep]. */
    fun withBestItem(slot: TeamSlot, others: List<Member>, needs: TeamNeeds, held: Set<String>, otherMega: Boolean, keep: (Member) -> Boolean = { true }): TeamSlot {
        val bare = brain.member(slot.copy(item = null)) ?: return slot
        val stones = brain.megaStones
        val best = brain.items.values(bare, others, needs, otherMega)
            .filter { it.itemId !in held && (it.itemId !in stones || !otherMega && brain.member(slot.copy(item = it.itemId))?.let(keep) == true) }
            .minWithOrNull(compareBy({ -it.value }, { it.itemId }))
        return slot.copy(item = best?.itemId)
    }

    /** Up to 3: the score diff (spec 5.5) with one cleaning note kept; a candidate's own highlights when the diff is empty. */
    fun reasonsFor(before: TeamScore, after: TeamScore, notes: List<Reason>, m: Member): List<Reason> {
        val diff = diffReasons(before, after, 3).ifEmpty { brain.highlights(m) }
        return if (notes.isEmpty()) diff else diff.take(2) + notes.first()
    }
}
