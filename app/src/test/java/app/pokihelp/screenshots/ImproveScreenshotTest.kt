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
    private fun change(slot: Int, kind: ChangeKind, who: String, from: String, to: String, reason: String, gain: Double, source: String? = null) =
        Change(slot, kind, who, from, to, reason, gain, source) { it }

    private val options = listOf(
        change(
            3, ChangeKind.SWAP, "Slot 4", "Basculegion-M", "Raichu",
            "Beats their Pelipper: OHKO with Volt Tackle, its Hurricane needs 4 hits\nLoses: their Sneasler (its Close Combat OHKOs Raichu; Basculegion-M took 4 hits)\nLoses: their Incineroar (was a 2HKO with Wave Crash, Raichu can't KO it)",
            -0.4, "Live rank #14 · In 4 of 12 top teams",
        ),
    )
    private val held = listOf(
        HeldBack(Part.DISRUPTION, "One answer to set-up: Grimmsnarl's Fake Out vs Whimsicott's Tailwind and Salamence's Tailwind; nothing vs Floette-Eternal's Calm Mind and Gholdengo's Nasty Plot", 6.0, movable = true),
        HeldBack(Part.THREATS, "Their Rillaboom beats 4 of your 6", 3.87, movable = true),
    )

    // The owner's team on brain2k (2026-12-27 render): one swap with its duels, its cost and where it is played.
    private val found = Improvement(
        80.83, 83.53,
        listOf(
            change(
                5, ChangeKind.SWAP, "Slot 6", "Primarina", "Swampert",
                "Beats their Sylveon: 2HKO with Wave Crash, 2HKO each, you move first (Speed 72 vs 87 under Trick Room)\nBeats their Kingambit: 2HKO with High Horsepower, its Sucker Punch needs 3 hits\nLoses: their Whimsicott (it 2HKOs Swampert; Primarina took 3 hits)",
                2.71, "Live rank #45",
            ),
        ),
        options = options, heldBack = held, plan = "Trick Room · Trick Room window: Farigiraf sets it for Clawitzer and Swampert",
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
