package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.teams.slotWithSpecies

/**
 * Fill the gaps (spec 5.9). Pass 1 estimates every pool candidate's own build in [target]; pass 2 re-proposes the top ones'
 * builds for this team, gives each the best free item and re-scores. Also scores swaps: [target] may hold a member.
 */
class GapFiller(private val brain: DefaultTeamBrain) {
    private val data = brain.data

    /**
     * The top [limit] owned and not-owned suggestions for [target], one per species ([oneFormEach] keeps one of a male and female form).
     * [keep] filters by the candidate's facts (role, resistance). [pass2] candidates per group get team-context builds. Order: the
     * gain moved by the pick's fit with the team ([pickFit]: speed plan, Iron Ball, weather), whose notes join the reasons.
     *
     * On a Trick Room team a fast pick is also tried holding an Iron Ball ([ironBallPick], owner 2026-12-25): the version that ranks
     * higher on its gain and fit stays. Up to [IRON_BALL_TRIES] fast picks past the shortlist whose estimate with the ball could reach
     * the list get that try too, and join only with it. [ballsOnMerit] then keeps slow picks that gain as much ahead of the ball.
     *
     * With [swapPoolOnly] only the brain's swap pool is ranked ([DefaultTeamBrain.swapPool]: the species people use), and no other
     * species is built or duelled: on a cold brain that was about 60% of the first run's duels, for Pokémon a swap may never bring in.
     */
    fun rank(
        slots: List<TeamSlot>, target: Int, keep: (Member) -> Boolean, limit: Int, pass2: Int = 20, checkCancel: () -> Unit = {},
        swapPoolOnly: Boolean = false,
        /** More candidates with their own sets ([BuildSource.TEAM_SLOT]: kept as they are), ranked with the pool under the same rules. */
        extra: List<PoolEntry> = emptyList(),
        /**
         * Whether the picks come with their full gain: the best [DEEP_PICKS] of the shortlist are scored in full and go by that. A longer
         * list, or a caller that scores the picks itself, gets estimates for every pick.
         */
        deep: Boolean = limit <= DEEP_PICKS,
    ): Pair<List<Suggestion>, List<Suggestion>> {
        val only = if (swapPoolOnly) brain.swapPool else null
        val othersSlots = slots.filterIndexed { i, s -> i != target && s.speciesId != null }
        val others = brain.membersOf(othersSlots)
        // Species Clause; a swap never brings back the member it replaces.
        val nums = (others + listOfNotNull(slots.getOrNull(target)?.let(brain::member))).mapTo(HashSet()) { it.species.num }
        val before = brain.scorer.score(brain.membersOf(slots), deep = deep, checkCancel = checkCancel)
        val beforeFast = if (deep) brain.scorer.rank(brain.membersOf(slots)) else before.total
        val plan = pickPlan(others)
        fun fit(m: Member) = pickFit(data, others, m, plan)
        // A pick that clashes with the plan (too fast for Trick Room) goes below every one that fits, whatever it gains.
        fun PickFit.order() = if (clashes) rank - CLASH_COST else rank
        val heldBy = othersSlots.mapNotNull { it.item }.toSet()
        // Item Clause: no Iron Ball pick when a teammate holds one.
        val ballOpen = (plan == SpeedPlan.TRICK_ROOM || plan == SpeedPlan.DUAL) && IRON_BALL in data.itemsById && IRON_BALL !in heldBy && IRON_BALL !in brain.bans.items
        val ballLine by lazy { ironBallSpeedLine(others, brain.threats) }
        // Its Speed with the ball comes from its stats alone: one still too fast is left out before its duels are worked out.
        fun ballFits(m: Member) = ballOpen && ironBallPickFits(m, plan, brain.megaStones) &&
            effectiveSpeed(m.stats.spe, SpeedMods(ironBall = true)) <= ballLine

        /** A first-pass pick: its gain plus fit, and for a fast pick that may hold an Iron Ball the same with its Speed halved. */
        class First(val e: PoolEntry, val value: Double, val ball: Double?)

        fun firstPass(pool: List<PoolEntry>): List<First> = pool.mapNotNull { e ->
            checkCancel()
            val species = data.speciesById[e.candidate.speciesId] ?: return@mapNotNull null
            if (species.num in nums || species.id in brain.bans.pokemon || only != null && species.id !in only) return@mapNotNull null
            val m = brain.member(e.candidate.slot) ?: return@mapNotNull null
            if (!keep(m) || !e.candidate.owned && !m.isMega && brain.megaOnly(species.id)) return@mapNotNull null
            val gain = brain.scorer.rank(others + m) - beforeFast
            // A shortlist estimate only (the item it loses and its Trick Room duels are left out): pass 2 scores the real set.
            val ball = if (ballFits(m)) gain + speedFitRank(plan, m, m.planSpeed / 2) + weatherFitRank(data, others, m) else null
            First(e, gain + fit(m).rank, ball)
        }.sortedWith(compareBy({ -it.value }, { it.e.candidate.speciesId }, { it.e.candidate.buildLabel ?: "" }))
            .distinctBy { it.e.candidate.speciesId }

        val needs = brain.builds.needs(others)
        val otherMega = others.any { it.isMega }

        /**
         * [slot] holding an Iron Ball in place of its item, as a suggestion with its fit rank, or null when the ball doesn't help: the
         * pick no longer passes [keep] (a Flying type's Ground immunity was the point), halved it is still faster than [ballLine],
         * or the grade drops more than [IRON_BALL_GRADE_SLACK] against the item it held (Best 6's rule). A ball that grounds it beside
         * a partner's Earthquake costs [GROUNDED_QUAKE_RANK].
         */
        fun ironBallPick(e: PoolEntry, slot: TeamSlot, plainTotal: Double): Pair<Suggestion, Double>? {
            val ballSlot = slot.copy(item = IRON_BALL)
            val m = brain.member(ballSlot) ?: return null
            if (!keep(m) || m.speed > ballLine) return null
            val after = brain.scorer.score(others + m, deep = deep, checkCancel = checkCancel)
            if (after.total < plainTotal - IRON_BALL_GRADE_SLACK) return null
            val f = fit(m)
            val lines = ironBallReasons(f, m, e.candidate.source == BuildSource.OWNED_BUILD, reasonsFor(before, after, e.notes, m))
            return Suggestion(e.candidate.copy(slot = ballSlot), after.total - before.total, lines) to f.rank + groundedQuakeRank(others, m)
        }

        fun secondPass(first: List<First>): List<Suggestion> {
            val shortlist = first.take(maxOf(pass2, limit))
            val listed = shortlist.mapTo(HashSet()) { it.e }
            // Only an estimate that could reach the list (the [limit]th pick's, give or take the item it loses) is worth a build.
            val bar = (first.getOrNull(limit - 1)?.value ?: Double.NEGATIVE_INFINITY) - IRON_BALL_GRADE_SLACK
            val extra = if (!ballOpen) emptyList() else first.filter { f -> f.e !in listed && f.ball != null && f.ball > f.value && f.ball >= bar }
                .sortedWith(compareBy({ -it.ball!! }, { it.e.candidate.speciesId })).take(IRON_BALL_TRIES)
            /** A shortlisted pick with its set for this team, and its estimate (with an Iron Ball's when that is higher). */
            class Built(val e: PoolEntry, val slot: TeamSlot, val ballOnly: Boolean, val value: Double)
            val built = (shortlist.map { it.e to false } + extra.map { it.e to true }).map { (e, ballOnly) ->
                checkCancel()
                val c = e.candidate
                var slot = c.slot
                if (c.source == BuildSource.PROPOSED) {
                    val own = brain.builds.propose(slotWithSpecies(TeamSlot(), data.speciesById.getValue(c.speciesId)), others, needs).slot
                    if (brain.member(own)?.let(keep) == true) slot = own
                }
                if (slot.item == null || slot.item in heldBy) slot = withBestItem(slot, others, needs, heldBy, otherMega, keep)
                fun value(m: Member) = brain.scorer.rank(others + m) - beforeFast + fit(m).order()
                val m = brain.member(slot)!!
                if (!deep) return@map Built(e, slot, ballOnly, 0.0)
                // [ironBallPick]'s own limits: a ball it would turn down must not carry a pick too fast without it into the list.
                val ball = if (!ballFits(m)) null else brain.member(slot.copy(item = IRON_BALL))
                    ?.takeIf { keep(it) && it.speed <= ballLine && brain.scorer.rank(others + it) >= brain.scorer.rank(others + m) - IRON_BALL_GRADE_SLACK }
                Built(e, slot, ballOnly, maxOf(if (ballOnly) Double.NEGATIVE_INFINITY else value(m), ball?.let(::value) ?: Double.NEGATIVE_INFINITY))
            }
            fun clashes(s: Suggestion) = brain.member(s.candidate.slot)?.let { fit(it).clashes } == true
            val out = ArrayList<Pair<Suggestion, Double>>()
            val enough = maxOf(limit, DEEP_PICKS / 2)
            for (x in if (deep) built.sortedByDescending { it.value } else built) {
                checkCancel()
                // Enough picks that fit; or enough in all, with only clashing ones left. One listed for a ball the full score turned down
                // is not counted, so the next that fits is scored in its place.
                if (deep && (out.count { !clashes(it.first) } >= enough || out.size >= enough && x.value < -CLASH_COST / 2)) break
                val (e, slot, ballOnly) = Triple(x.e, x.slot, x.ballOnly)
                val c = e.candidate
                val m = brain.member(slot)!!
                val after = brain.scorer.score(others + m, deep = deep, checkCancel = checkCancel)
                val f = fit(m)
                val plain = Suggestion(c.copy(slot = slot), after.total - before.total, withFit(reasonsFor(before, after, e.notes, m), f)) to f.rank
                val ball = if (ballFits(m)) ironBallPick(e, slot, after.total) else null
                out += when {
                    ball != null && ball.first.gain + ball.second > plain.first.gain + plain.second + 1e-9 -> ball
                    ballOnly -> continue // past the shortlist, it joins only with the ball
                    else -> plain
                }
            }
            return out.sortedWith(compareBy({ deep && clashes(it.first) }, { -(it.first.gain + it.second) }, { it.first.candidate.speciesId })).map { it.first }.ballsOnMerit().take(limit)
        }

        val (extraOwned, extraOther) = extra.partition { it.candidate.owned }
        return secondPass(firstPass(extraOwned + brain.ownedPool)) to secondPass(firstPass(extraOther + if (only != null) brain.swapNotOwnedPool else brain.notOwnedPool))
    }

    /**
     * The list with each Iron Ball pick moved below every pick that suits Trick Room with no item and gains as much or more (owner
     * 2026-12-25): a naturally slow one ([Member.slow]), or a redirector not too fast for Trick Room (Follow Me goes first anyway:
     * [REDIRECT_SPEED_SHARE]). Over those the ball earns its place on its "+x.x" alone, so one that fits the team as well or better
     * stays ahead whatever their fit. Against the rest (picks too fast for Trick Room themselves) the order of gain plus fit stands.
     */
    private fun List<Suggestion>.ballsOnMerit(): List<Suggestion> {
        fun suitsTrickRoom(s: Suggestion): Boolean {
            val m = brain.member(s.candidate.slot) ?: return false
            return !m.ironBall && (m.slow || Role.REDIRECTION in m.roles && m.form.baseStats.spe < TRICK_ROOM_TOO_FAST)
        }
        val out = toMutableList()
        for (i in out.indices.reversed()) {
            val s = out[i]
            if (s.candidate.slot.item != IRON_BALL) continue
            val last = (out.size - 1 downTo i + 1).firstOrNull { k -> out[k].gain >= s.gain && suitsTrickRoom(out[k]) } ?: continue
            out.removeAt(i)
            out.add(last, s)
        }
        return out
    }

    /**
     * An Iron Ball pick's lines, three at most: "Iron Ball halves its Speed for Trick Room" first; for a saved build of the user's,
     * "Give it an Iron Ball" (its item changes); for a Flying type or Levitate user the grounded warning; then its other fit notes
     * (weather) and the team reasons.
     */
    private fun ironBallReasons(f: PickFit, m: Member, owned: Boolean, team: List<Reason>): List<Reason> {
        val ball = f.notes.firstOrNull { it.key == "fit:ironball" } ?: Reason("fit:ironball", IRON_BALL_LINE, 0.0, Tone.GOOD)
        val change = Reason("fit:giveball", GIVE_IRON_BALL, 0.0, Tone.INFO).takeIf { owned }
        val grounded = GROUNDED_NOTE.takeIf { m.airborne }
        val rest = f.notes.filter { it.key != "fit:ironball" && it.key != GROUNDED_NOTE.key }
        return (listOfNotNull(ball, change, grounded) + rest + team).distinctBy { it.text }.take(3)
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

/** Picks scored in full per [GapFiller.rank], half of them owned and half not (more when more are asked for). */
const val DEEP_PICKS = 12

/** More than any gain and fit together: puts a clashing pick below the rest. */
private const val CLASH_COST = 100.0

/** Fast picks past a shortlist that also get an Iron Ball try (see [GapFiller.rank]). */
const val IRON_BALL_TRIES = 5

/** A saved build's Iron Ball pick says its item changes (owner 2026-12-25). */
const val GIVE_IRON_BALL = "Give it an Iron Ball"
