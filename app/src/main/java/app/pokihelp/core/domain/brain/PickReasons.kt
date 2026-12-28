package app.pokihelp.core.domain.brain

/*
 * Best 6 and Build around pick reasons in battle terms (coordinator 2026-12-27, from 0.45.0 on the device: "Ground: 3 weak now (was 2)",
 * "Adds Intimidate" and "Fixes: only one spread move" are type counts and checklist items, not reasons). Each pick says its job in the
 * team's plan, how much of the top N it beats, and the duels it wins that the rest of the team answers least, each from the calc.
 */

/** Duel lines per pick at most. */
const val PICK_DUEL_LINES = 2

/**
 * [ms][i]'s reasons: "Job: Sets Trick Room for Meganium and Swampert · Fake Out", its switch-in role from [switches] ([pickSwitchLine]:
 * "Switches into Garchomp's Earthquake for Heatran: immune (Levitate), …"), a combo it plays with a teammate ([comboReasons]), "Beats 31 of the top 50", then up to [PICK_DUEL_LINES]
 * [beatsLine]s against the threats its teammates answer least ("Beats their Garchomp: OHKO with Ice Beam, its Earthquake needs 2 hits").
 * Every line names a job, a count of real duels, or a foe and a calc.
 */
internal fun pickReasons(b: DefaultTeamBrain, ms: List<Member>, i: Int, switches: SwitchInReport? = null): List<Reason> {
    val m = ms[i]
    val tr = ms.any { Role.TRICK_ROOM in it.roles }
    val cells = ms.map { it.cellsOn(ms, tr, b.doubles) }
    val mine = cells[i]
    val th = b.threats
    val beaten = th.indices.filter { beats(mine.getOrElse(it) { 0.0 }) }
    val out = ArrayList<Reason>(4)
    jobLine(ms, i)?.let { job ->
        out += Reason("pick:job", if (beaten.isEmpty()) job else "$job · beats ${beaten.size} of the top ${th.size}", 0.0, Tone.GOOD)
    }
    out += comboReasons(b, ms, i)
    switches?.let { pickSwitchLine(b.data, it, m) }?.let { out += Reason("pick:switch", it, 0.0, Tone.GOOD) }
    // The threats the rest of the team answers least come first; then the most used.
    val others = { k: Int -> cells.indices.sumOf { j -> if (j == i) 0.0 else answerOf(cells[j].getOrElse(k) { 0.0 }) } }
    beaten.sortedWith(compareBy({ minOf(2.0, others(it)) }, { it })).asSequence()
        .mapNotNull { k -> beatsLine(b, m, th[k], tr)?.let { k to it } }
        .take(PICK_DUEL_LINES).forEach { (k, line) -> out += Reason("pick:duel:${th[k].id}", line, 0.0, Tone.GOOD) }
    return out
}

/**
 * "Job: Sets Trick Room for Meganium and Swampert · Fake Out · Intimidate": [ms][i]'s jobs in the team's plan, the setter naming the
 * partners it moves first (Trick Room: the slow ones; Tailwind: the others). "Job: attacker" for a pure attacker; null with no member facts.
 */
internal fun jobLine(ms: List<Member>, i: Int): String? {
    val m = ms[i]
    val rest = ms.filterIndexed { j, _ -> j != i }
    val jobs = jobsOf(m)
    val parts = buildList {
        // Two setters: the one with a job of its own (an attacker or a redirector; the later one on a tie) is the backup.
        val backup = Job.TRICK_ROOM in jobs && ms.indices.any { j -> j != i && Role.TRICK_ROOM in ms[j].roles && (ms[j].support && !m.support || ms[j].support == m.support && j < i) }
        if (backup) add("backup Trick Room")
        else if (Job.TRICK_ROOM in jobs) add(setsFor("Trick Room", rest.filter { it.planSpeed <= SLOW_BASE_SPEED && Role.TRICK_ROOM !in it.roles }))
        if (Job.TAILWIND in jobs) add(setsFor("Tailwind", rest.filter { it.planSpeed > SLOW_BASE_SPEED && Job.ATTACKER in jobsOf(it) }))
        if (Job.SPEED_CONTROL in jobs) m.moves.firstOrNull { it.id in SPEED_CONTROL_MOVE_IDS }?.let { add("speed control with ${it.name}") }
        if (Job.FAKE_OUT in jobs) add("Fake Out")
        if (Job.REDIRECTION in jobs) m.moves.firstOrNull { it.id in REDIRECT_MOVES }?.let { add("redirects with ${it.name}") } ?: add("redirection")
        if (Job.INTIMIDATE in jobs) add("Intimidate")
        if (Job.SCREENS in jobs) m.moves.filter { it.id in SCREEN_MOVES }.takeIf { it.isNotEmpty() }?.let { s -> add(s.joinToString(" and ") { it.name }) }
        if (isEmpty() || Job.ATTACKER in jobs && size < 2) add("attacker")
    }
    return "Job: " + parts.joinToString(" · ").replaceFirstChar { it.uppercase() }
}

private fun setsFor(what: String, partners: List<Member>): String =
    if (partners.isEmpty()) "sets $what" else "sets $what for ${partners.take(2).joinToString(" and ") { it.name }}"

/** The moves [Job.SPEED_CONTROL] reads, for naming the one a pick runs. */
private val SPEED_CONTROL_MOVE_IDS = setOf("icywind", "electroweb", "thunderwave", "bulldoze", "rocktomb", "scaryface", "glare", "nuzzle")

/**
 * True when [text] is a type count or a checklist item rather than a battle reason: what Best 6 / Build around pick reasons must never
 * be (coordinator 2026-12-27). Used by the tests.
 */
fun isChecklistReason(text: String): Boolean = CHECKLIST_REASON.any { it.containsMatchIn(text) }

private val CHECKLIST_REASON = listOf(
    Regex("""\b\d+ weak\b"""), Regex("""\b\d+ resist"""), Regex("""\b\d+ immune\b"""), Regex("""^Covers its """), Regex("""^Adds """),
    Regex("""^Fixes: """), Regex("""^Brings """), Regex("""weakness\b"""),
)
