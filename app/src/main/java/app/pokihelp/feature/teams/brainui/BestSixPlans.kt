package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.PlanIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.FitLevel
import app.pokihelp.core.domain.brain.JobLine
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.PlanJob
import app.pokihelp.core.domain.brain.PlanReadiness
import app.pokihelp.core.domain.brain.PlanReport
import app.pokihelp.core.domain.brain.ReadyLevel
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamJob
import app.pokihelp.core.domain.brain.TeamPlan
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone

/** Two columns of plan cards from 360dp, and only while a large font still leaves each card room (small-brief layout rule). */
fun planColumns(widthDp: Float, fontScale: Float): Int = if (widthDp >= 360f && widthDp / fontScale >= 300f) 2 else 1

fun planIcon(plan: TeamPlan): ImageVector = when (plan) {
    TeamPlan.OVERALL -> VoxelIcons.teams
    TeamPlan.TRICK_ROOM -> PlanIcons.trickRoom
    TeamPlan.TAILWIND -> PlanIcons.tailwind
    TeamPlan.SUN -> PlanIcons.sun
    TeamPlan.RAIN -> PlanIcons.rain
    TeamPlan.SAND -> PlanIcons.sand
    TeamPlan.SNOW -> PlanIcons.snow
    TeamPlan.ATTACK -> PlanIcons.attack
    TeamPlan.BULKY -> PlanIcons.bulky
    TeamPlan.AROUND -> PlanIcons.around
}

/** The readiness line as a reason: a check when ready, a warning when thin or missing its setter. */
fun readinessReason(r: PlanReadiness): Reason = Reason(
    "ready", r.text, tone = when (r.level) { ReadyLevel.READY -> Tone.GOOD; ReadyLevel.THIN, ReadyLevel.NO_SETTER -> Tone.WARN; ReadyLevel.UNAVAILABLE -> Tone.BAD },
)

/** "Trick Room team", "Best overall": the result's heading. */
fun planHeading(plan: TeamPlan, aroundName: String?): String = when (plan) {
    TeamPlan.OVERALL -> "Best overall"
    TeamPlan.AROUND -> if (aroundName != null) "Built around $aroundName" else plan.label
    else -> "${plan.label} team"
}

val PLANS_HELP = HelpTopic(
    "Best 6 plans",
    listOf(
        "Pick what the six should be best at. The whole meta still counts, so a plan never trades away the matchups that matter.",
        "Trick Room makes slower Pokémon move first for 5 turns. Tailwind doubles your side's Speed for 4 turns.",
        "Sun, rain, sand and snow help some abilities, moves and types; a weather plan always brings a Pokémon that sets it.",
        "The line on each card counts your own Pokémon: setters, and the ones that gain from the plan.",
    ),
    "Trick Room: Hatterene sets it, then slow Torkoal moves before 43 of the top 50.",
)

/** Step 1, "Best 6 for what?": the plan cards as one radio group. */
@Composable
internal fun PlanGrid(chosen: TeamPlan, readiness: Map<TeamPlan, PlanReadiness>, onChoose: (TeamPlan) -> Unit, modifier: Modifier = Modifier) =
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = planColumns(maxWidth.value, LocalDensity.current.fontScale)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            TeamPlan.entries.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Rhythm.item)) {
                    row.forEach { p -> PlanCard(p, p == chosen, readiness[p], { onChoose(p) }, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

@Composable
private fun PlanCard(plan: TeamPlan, selected: Boolean, ready: PlanReadiness?, onClick: () -> Unit, modifier: Modifier) {
    val off = ready?.level == ReadyLevel.UNAVAILABLE
    val t = MaterialTheme.pokiType
    PixelCard(
        modifier.alpha(if (off) 0.6f else 1f)
            .selectable(selected, enabled = !off, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { if (off) stateDescription = "Not available" },
        selected = selected,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            PixelImage(planIcon(plan), PLAN_ICON, null)
            if (plan == TeamPlan.OVERALL) StatusTag("Default", PixelIcons.star, StatusTone.NEUTRAL)
            Spacer(Modifier.weight(1f))
            if (selected) PixelIcon(PixelIcons.check, null, size = 24.dp) // the choice is never shown by colour alone
        }
        Text(plan.label, style = t.cardTitle)
        Text(plan.line, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ready?.let { ReasonLine(readinessReason(it)) }
    }
}

private val PLAN_ICON: Dp = 28.dp
/** The slab a sprite tile or card draws below its own bounds. */
private val SPRITE_SLAB = 4.dp

/** The fit line: "Trick Room fit: Strong" with its icon and word, then the one reason. */
@Composable
internal fun PlanFitLine(report: PlanReport) {
    val (icon, tone) = when (report.level) {
        FitLevel.STRONG -> PixelIcons.check to StatusTone.GOOD
        FitLevel.GOOD -> PixelIcons.check to StatusTone.NEUTRAL
        FitLevel.THIN -> PixelIcons.warn to StatusTone.WARN
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text("${report.plan.label} fit", style = MaterialTheme.pokiType.cardTitle)
        StatusTag(report.level.label, icon, tone)
    }
    ReasonLine(Reason("fit", "${report.fitReason}.", tone = Tone.GOOD))
    report.payoff?.let { ReasonLine(Reason("payoff", it, tone = Tone.GOOD)) }
}

/** The six in threes, or in pairs when large text would break a name. */
fun sixColumns(widthDp: Float, fontScale: Float): Int = if (widthDp / fontScale >= 270f) 3 else 2

/** Why the overall six came out on top, from the parts of their score: what they answer, hit and bring. */
fun overallWhy(score: TeamScore): List<Reason> = buildList {
    fun part(p: Part) = score.parts.firstOrNull { it.part == p }
    part(Part.THREATS)?.reasons?.filter { it.key.startsWith("threat:") }?.takeIf { it.isNotEmpty() }?.let { all ->
        val answered = all.count { !it.key.endsWith(":0") }
        add(Reason("why:threats", "They have an answer to $answered of the ${all.size} top threats.", 0.0, if (answered * 4 >= all.size * 3) Tone.GOOD else Tone.WARN))
    }
    part(Part.COVERAGE)?.reasons?.takeIf { r -> r.none { it.key == "gap:all" } }?.let { r ->
        val missed = r.count { it.key != "gap:none" }
        add(Reason("why:coverage", if (missed == 0) "Their moves hit all 18 types super-effectively." else "Their moves hit ${18 - missed} of 18 types super-effectively.", 0.0, if (missed <= 4) Tone.GOOD else Tone.WARN))
    }
    listOf(Part.SPEED_CONTROL, Part.FAKE_OUT, Part.INTIMIDATE).mapNotNull { p -> part(p)?.reasons?.firstOrNull { it.tone == Tone.GOOD }?.text }
        .takeIf { it.isNotEmpty() }?.let { add(Reason("why:support", "Support is covered. ${it.joinToString(". ")}.", 0.0, Tone.GOOD)) }
}

/** The team at a glance, first on the result: each Pokémon with its name and its job in the plan. */
@Composable
internal fun SixCard(six: List<Pair<Species, PlanJob?>>) = PixelCard {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = sixColumns(maxWidth.value, LocalDensity.current.fontScale)
        Column(verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
            six.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    row.forEach { (sp, job) ->
                        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                            SpriteSlot(sp.spriteId, sp.types.first(), 48.dp, contentDescription = null)
                            Spacer(Modifier.height(SPRITE_SLAB))
                            Text(breakAfterHyphen(sp.name), Modifier.realName(sp.name), style = MaterialTheme.pokiType.cardTitle, textAlign = TextAlign.Center)
                            job?.let { Text(it.label, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** The blueprint as a checklist: who does each job and how, then the jobs nobody does. */
@Composable
internal fun JobCard(jobs: List<JobLine>) {
    if (jobs.isEmpty()) return
    SectionCard("What the team brings") { ReasonList(jobReasons(jobs)) }
}

/** "Pivot: Incineroar (Parting Shot)" with a check, then "Missing: redirection, pivot" as one information line. */
fun jobReasons(jobs: List<JobLine>): List<Reason> {
    val (done, missing) = jobs.partition { it.who.isNotEmpty() }
    return done.map { j -> Reason("job:${j.job}", "${j.job.label}: " + j.who.joinToString(", ") { (name, how) -> "$name ($how)" }, tone = Tone.GOOD) } +
        (if (missing.isEmpty()) emptyList() else listOf(Reason("job:missing", "Missing: " + missing.joinToString(", ") { it.job.label.replaceFirstChar(Char::lowercase) }, tone = Tone.WARN)))
}

/** "Compared with your best overall six" and "Watch out for", each only when it has lines. */
@Composable
internal fun PlanSections(report: PlanReport, nameOf: (String) -> String) {
    report.compare?.let { c ->
        SectionCard("Compared with your best overall six") {
            ReasonList(c.lines)
            val swaps = swapLine(c.swappedIn.map(nameOf), c.swappedOut.map(nameOf))
            ReasonLine(Reason("swaps", swaps))
        }
    }
    if (report.watch.isNotEmpty()) SectionCard("Watch out for") { ReasonList(report.watch) }
}

/** "In: Hatterene, Torkoal. Out: Garchomp, Rillaboom.", or that only the builds differ. */
fun swapLine(added: List<String>, removed: List<String>): String = when {
    added.isEmpty() && removed.isEmpty() -> "The same six Pokémon, judged and built for this plan."
    else -> listOfNotNull(added.takeIf { it.isNotEmpty() }?.let { "In: ${it.joinToString(", ")}." }, removed.takeIf { it.isNotEmpty() }?.let { "Out: ${it.joinToString(", ")}." }).joinToString(" ")
}

/** The job tag on a member card. */
@Composable
internal fun JobTag(job: PlanJob) = StatusTag(
    job.label,
    when (job) { PlanJob.SETTER, PlanJob.BACKUP_SETTER -> PixelIcons.sparkle; PlanJob.CHOSEN -> PixelIcons.star; PlanJob.SPEED -> PixelIcons.bolt; else -> PixelIcons.check },
    if (job == PlanJob.SETTER || job == PlanJob.CHOSEN) StatusTone.GOOD else StatusTone.NEUTRAL,
)

/** The first step's header: the question, its help, and one plain line. */
@Composable
internal fun PlanHeader() = Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Best 6 for what?", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title)
        HelpButton(PLANS_HELP)
    }
    Text("Pick what the team should be best at. The whole meta still counts.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val SAMPLE_READY = mapOf(
    TeamPlan.OVERALL to PlanReadiness(ReadyLevel.READY, "Ready: 12 Pokémon to pick from"),
    TeamPlan.TRICK_ROOM to PlanReadiness(ReadyLevel.READY, "Ready: 2 setters, 4 that gain from it"),
    TeamPlan.TAILWIND to PlanReadiness(ReadyLevel.READY, "Ready: 3 setters, 7 that gain from it"),
    TeamPlan.SUN to PlanReadiness(ReadyLevel.THIN, "Thin: 2 setters, 1 that gains from it"),
    TeamPlan.RAIN to PlanReadiness(ReadyLevel.NO_SETTER, "No setter yet: Pelipper or Politoed would fix it"),
    TeamPlan.SAND to PlanReadiness(ReadyLevel.THIN, "Thin: 1 setter, 1 that gains from it"),
    TeamPlan.SNOW to PlanReadiness(ReadyLevel.UNAVAILABLE, "Not possible yet: no Pokémon in Reg M-D can set it up"),
    TeamPlan.ATTACK to PlanReadiness(ReadyLevel.READY, "Ready: 5 fast, hard hitters"),
    TeamPlan.BULKY to PlanReadiness(ReadyLevel.READY, "Ready: 8 take hits well"),
    TeamPlan.AROUND to PlanReadiness(ReadyLevel.READY, "Ready: 12 Pokémon can join it"),
)

private val SAMPLE_REPORT = PlanReport(
    TeamPlan.TRICK_ROOM, 89.0, "2 Pokémon set Trick Room up, and 5 gain from it", null,
    List(6) { PlanJob.ATTACKER },
    app.pokihelp.core.domain.brain.PlanCompare(
        listOf(Reason("a", "Trick Room fit 89 of 100, against 70 for your best overall six.", 1.0, Tone.GOOD), Reason("b", "Your best overall six grades higher: A (80) against B (74).", -1.0, Tone.WARN)),
        listOf("Whimsicott", "Tyranitar"), listOf("Corviknight", "Snorlax"),
    ),
    listOf(Reason("w", "Tatsugiri-Droopy can Taunt Gengar and stop Trick Room.", tone = Tone.WARN)),
)

@Composable
private fun PlanSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
    PlanHeader()
    PlanGrid(TeamPlan.OVERALL, SAMPLE_READY, {})
    PixelButton("Build my team", {}, Modifier.fillMaxWidth(), icon = PixelIcons.sparkle)
    PixelCard { PlanFitLine(SAMPLE_REPORT) }
    JobCard(listOf(JobLine(TeamJob.SETTER, listOf("Gengar" to "Trick Room")), JobLine(TeamJob.PIVOT, listOf("Incineroar" to "Parting Shot")), JobLine(TeamJob.REDIRECTION, emptyList())))
    PlanSections(SAMPLE_REPORT) { it }
    PixelButton("Change plan", {}, style = PixelButtonStyle.Secondary)
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 2400) @Composable private fun Plans320() =
    PokiHelpTheme(darkTheme = false) { Surface { PlanSamples() } }
@Preview(showBackground = true, widthDp = 360, heightDp = 2000) @Composable private fun Plans360() =
    PokiHelpTheme(darkTheme = false) { Surface { PlanSamples() } }
@Preview(showBackground = true, widthDp = 411, heightDp = 2000, backgroundColor = 0xFF121430) @Composable private fun Plans411Dark() =
    PokiHelpTheme(darkTheme = true) { Surface { PlanSamples() } }
