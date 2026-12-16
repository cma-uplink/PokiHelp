package app.pokihelp.feature.teams.page

/** One difference between two analyses of a team. [weight]: how much it matters, for the order. */
data class Change(val key: String, val text: String, val good: Boolean, val weight: Int)

private fun rank(s: JobStatus) = when (s) { JobStatus.DONE -> 3; JobStatus.PARTLY -> 2; JobStatus.NOT_YET -> 1; JobStatus.MISSING -> 0 }

/**
 * What changed from [before] to [after], read from the tabs' own parts, most important first: answers to foes, jobs gained or
 * lost, weak counts, coverage gaps, then the grade's letter. A part either side lacks is left out; foes only compare when they
 * are the same list.
 */
fun compareAnalyses(before: TeamAnalysis, after: TeamAnalysis): List<Change> = buildList {
    val bt = before.threats; val at = after.threats
    if (bt != null && at != null && bt.foes == at.foes && bt.hasTeam && at.hasTeam) {
        val now = at.rows.associateBy { it.foe }
        bt.rows.forEach { r ->
            val n = now[r.foe]?.answers ?: return@forEach
            val name = r.species.name
            when {
                r.answers == 0 && n > 0 -> add(Change("threat:${r.foe}", "Answers $name", true, 6))
                r.answers > 0 && n == 0 -> add(Change("threat:${r.foe}", "No answer to $name now", false, 6))
                r.answers == 1 && n >= 2 -> add(Change("threat:${r.foe}", "Second answer to $name", true, 3))
                r.answers >= 2 && n == 1 -> add(Change("threat:${r.foe}", "Only one answer to $name now", false, 3))
            }
        }
    }
    val bj = before.summary?.jobs.orEmpty().associateBy { it.kind }
    after.summary?.jobs.orEmpty().forEach { j ->
        val was = bj[j.kind]?.status ?: return@forEach
        val lost = rank(was) >= 2 && rank(j.status) <= 1
        val gained = rank(was) <= 1 && rank(j.status) >= 2
        when {
            lost -> add(Change("job:${j.kind}", "Lost ${j.kind.label}", false, 5))
            gained && j.status == JobStatus.DONE -> add(Change("job:${j.kind}", "Adds ${j.kind.label}", true, 5))
            rank(j.status) != rank(was) -> add(Change("job:${j.kind}", "${j.kind.label}: ${was.label} to ${j.status.label}", rank(j.status) > rank(was), 2))
        }
    }
    val bd = before.defense?.types.orEmpty().associateBy { it.type }
    after.defense?.types.orEmpty().forEach { t ->
        val w = bd[t.type] ?: return@forEach
        if (w.counts.weak != t.counts.weak) {
            add(Change("type:${t.type}", "${t.type}: ${w.counts.weak} weak to ${t.counts.weak} weak", t.counts.weak < w.counts.weak, if (w.open != t.open) 4 else 1))
        } else if (w.open != t.open) add(Change("type:${t.type}", if (t.open) "Open to ${t.type} now" else "No longer open to ${t.type}", !t.open, 4))
    }
    val bo = before.offense?.takeIf { it.attacks }?.types.orEmpty().associateBy { it.type }
    after.offense?.takeIf { it.attacks }?.types.orEmpty().forEach { t ->
        val w = bo[t.type] ?: return@forEach
        if (w.gap && !t.gap) add(Change("gap:${t.type}", "Now hits ${t.type} hard", true, 2))
        if (!w.gap && t.gap) add(Change("gap:${t.type}", "Nothing hits ${t.type} hard now", false, 2))
    }
    val bg = before.summary?.score?.grade; val ag = after.summary?.score?.grade
    if (bg != null && ag != null && bg != ag) add(Change("grade", "Grade ${bg.label} to ${ag.label}", ag.ordinal < bg.ordinal, 2))
}.sortedWith(compareBy({ -it.weight }, { !it.good }))

/** Up to [max] lines for the strip, the most important first, with the most important worse one always among them. */
fun stripLines(changes: List<Change>, max: Int = 3): List<Change> {
    val top = changes.take(max)
    val bad = changes.firstOrNull { !it.good }
    return if (bad == null || bad in top) top else top.dropLast(1) + bad
}

/**
 * The strip's memory: the last analysis whose parts were all worked out. When a newer one for other slots is complete too, the
 * difference is the strip. A new foe list or format alone shows nothing: the slots did not change.
 */
class BeforeAfter {
    private var last: TeamAnalysis? = null

    /** The lines to show for [a], or null when there is nothing new to say. */
    fun next(a: TeamAnalysis): List<Change>? {
        if (!settled(a)) return null
        val was = last
        last = a
        if (was == null || was.input.slots == a.input.slots) return null
        return stripLines(compareAnalyses(was, a)).ifEmpty { null }
    }

    private fun settled(a: TeamAnalysis) = listOf(TeamTab.SUMMARY, TeamTab.DEFENSE, TeamTab.OFFENSE, TeamTab.THREATS).none { it in a.pending } && a.summary != null
}
