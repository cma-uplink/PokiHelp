package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.HeldBack
import app.pokihelp.core.domain.brain.Improvement
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.feature.teams.page.ImproveBody
import org.junit.Test

/**
 * Improve team's sheet body (owner 2026-12-26 "stuck at 76"), with the words the owner's Reg M-D team got in ImproveOwnerTeamTest:
 * the changes found, and the same team at the top, where options and the held-back line explain what is left.
 */
class ImproveScreenshotTest(look: Look) : ScreenshotTest(look) {
    private fun change(slot: Int, kind: ChangeKind, who: String, from: String, to: String, reason: String, gain: Double) =
        Change(slot, kind, who, from, to, reason, gain) { it }

    private val options = listOf(
        change(3, ChangeKind.SWAP, "Slot 4", "Farigiraf", "Hatterene", "Dark: 1\u00A0weak now (was 2) · Fixes: Bug weakness · Costs: Ghost: 2\u00A0weak · 1\u00A0resist", -0.27),
        change(4, ChangeKind.SWAP, "Slot 5", "Corviknight", "Floette-Eternal", "Dark: 2\u00A0resist now (was 1) · Fixes: Fire weakness · Costs: Grass: 2\u00A0resist now (was 3)", -1.59),
        change(0, ChangeKind.SWAP, "Slot 1", "Politoed", "Torkoal", "Sets sun: Torkoal; used by Torkoal, Incineroar · Fixes: Grass weakness · Costs: Water: 2\u00A0weak · 1\u00A0resist", -1.88),
    )
    private val held = listOf(
        HeldBack(Part.TYPE_BALANCE, "Dark: 2 weak, 1 resist", 3.75, movable = true),
        HeldBack(Part.POWER, "Average base stats 497", 3.72, movable = true),
    )

    private val found = Improvement(
        68.13, 91.99,
        listOf(
            change(5, ChangeKind.SWAP, "Slot 6", "Rhyperior", "Incineroar", "Adds Fake Out", 15.82),
            change(2, ChangeKind.SWAP, "Slot 3", "Grimmsnarl", "Sinistcha", "Fixes: only one speed control", 10.5),
            change(0, ChangeKind.SWAP, "Slot 1", "Meganium", "Politoed", "Sets rain: Politoed; used by Politoed, Swampert", 6.03),
            change(4, ChangeKind.SWAP, "Slot 5", "Heatran", "Corviknight", "Fixes: Ground weakness", 3.53),
            change(1, ChangeKind.SWAP, "Slot 2", "Clawitzer", "Swampert", "Electric: 2\u00A0weak now (was 3) · 1\u00A0immune (was 0)", 3.27),
        ),
        options = options.take(1), heldBack = held,
    )
    private val top = Improvement(92.14, 92.14, emptyList(), options = options, heldBack = held)

    @Composable
    private fun Body(content: @Composable () -> Unit) =
        Column(Modifier.padding(horizontal = screenPadding(), vertical = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { content() }

    @Test fun improveFound() = snap("improve_found") {
        Body { ImproveBody(found, emptySet(), emptySet(), found.after, null, { _, _ -> }, { _, _ -> }, {}, {}) }
    }

    @Test fun improvePlateau() = snap("improve_plateau") {
        Body { ImproveBody(top.copy(timedOut = true), emptySet(), emptySet(), top.after, null, { _, _ -> }, { _, _ -> }, {}, {}) }
    }
}
