package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The preview before Fit team / Fit whole team changes anything (owner 2026-12-26): what changes, and why, field by field. */
class FitPreviewTest {
    private val farigiraf = mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", item = "sitrusberry", nature = Nature.RELAXED, ability = "armortail")
    private val incineroar = mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", item = "sitrusberry", nature = Nature.ADAMANT, ability = "intimidate")

    @Test fun `SP in short form, HP to Speed, only spent stats`() {
        assertEquals("32 HP / 32 SpA / 2 Spe", spShort(Stats(32, 0, 0, 32, 0, 2)))
        assertEquals("32 HP / 2 Def / 32 Spe", spShort(Stats(32, 0, 2, 0, 0, 32)))
        assertEquals("None", spShort(Stats.ZERO))
    }

    @Test fun `the diff lists each changed field, old to new, in order`() {
        val old = incineroar.copy(sp = Stats(32, 0, 0, 32, 0, 2))
        val new = old.copy(
            item = "chopleberry", ability = "blaze", nature = Nature.CAREFUL, sp = Stats(32, 0, 2, 0, 0, 32),
            moves = listOf("fakeout", "flareblitz", "uturn", "partingshot"),
        )
        val c = slotChanges(data, old, new)
        assertEquals(listOf(FitField.ITEM, FitField.ABILITY, FitField.MOVE, FitField.NATURE, FitField.SP), c.map { it.field })
        assertEquals(listOf("Sitrus Berry", data.itemsById.getValue("chopleberry").name), listOf(c[0].old, c[0].new))
        assertEquals("Move 3", c[2].label)
        assertEquals("Knock Off" to "U-turn", c[2].old to c[2].new)
        assertEquals("Adamant" to "Careful", c[3].old to c[3].new)
        assertEquals("32 HP / 32 SpA / 2 Spe" to "32 HP / 2 Def / 32 Spe", c[4].old to c[4].new)
    }

    @Test fun `a move that only changed place is no change, an empty place reads None`() {
        val moved = incineroar.copy(moves = listOf("flareblitz", "fakeout", "knockoff", "partingshot"))
        assertTrue(slotChanges(data, incineroar, moved).isEmpty())
        assertTrue(slotChanges(data, incineroar, incineroar).isEmpty())
        val filled = slotChanges(data, incineroar.copy(moves = listOf("fakeout", "flareblitz", null, "partingshot")), incineroar)
        assertEquals(listOf("Move 3: None → Knock Off"), filled.map { "${it.label}: ${it.old} → ${it.new}" })
    }

    @Test fun `the score line shows the grade for a full team and so far otherwise`() {
        assertEquals("Grade B · 70 → 72", fitScoreLine(70.0, 72.0, 6, Grade.B, Grade.B))
        assertEquals("Grade B → A · 70 → 76", fitScoreLine(70.0, 76.0, 6, Grade.B, Grade.A))
        assertEquals("4/6 so far · 41 → 45", fitScoreLine(41.0, 45.0, 4, null, null))
        assertEquals("Grade B · 70.2 → 70.4", fitScoreLine(70.2, 70.4, 6, Grade.B, Grade.B))
    }

    @Test fun `TalkBack reads one sentence per change`() {
        val c = FieldChange(FitField.ITEM, "Item", "Life Orb", "Choice Specs", "Answers Garchomp")
        assertEquals("Clawitzer, item: Life Orb to Choice Specs. Answers Garchomp", changeSpoken("Clawitzer", c))
        assertEquals("Clawitzer, Stat Points: None to 32 HP", changeSpoken("Clawitzer", FieldChange(FitField.SP, "SP", "None", "32 HP")))
    }

    @Test fun `the preview names changed members with a reason per field and lists the rest once`() {
        val brain = BrainFixtures.brain()
        val team = BrainFixtures.sun
        val held = team.mapNotNullTo(HashSet()) { it.item }
        val slot = team[1]
        val species = data.speciesById.getValue(slot.speciesId!!)
        val item = data.items.first { it.id !in held && it.id != slot.item && it.id !in brain.megaStones }.id
        val move = species.learnset.first { it in data.movesById && it !in slot.moves }
        val changed = slot.copy(item = item, moves = slot.moves.toMutableList().also { it[3] = move })
        val proposed = team.toMutableList().also { it[1] = changed }
        val p = fitPreview(brain, team, proposed)
        assertEquals(listOf(1), p.members.map { it.slot })
        assertEquals(listOf(FitField.ITEM, FitField.MOVE), p.members[0].changes.map { it.field })
        assertTrue(p.members[0].changes.all { !it.why.isNullOrBlank() })
        assertEquals(team.count { it.speciesId != null } - 1, p.unchanged.size)
        assertEquals(team, p.team(emptySet()))
        assertEquals(proposed, p.team(p.slots))
        assertEquals(brain.score(team).total, p.before, 1e-9)
        assertEquals(brain.score(proposed).total, p.after, 1e-9)
    }

    @Test fun `nothing to change gives an empty preview`() {
        val p = fitPreview(BrainFixtures.brain(), BrainFixtures.sun, BrainFixtures.sun)
        assertTrue(p.members.isEmpty())
        assertTrue(p.fixes.isEmpty())
        assertEquals(p.before, p.after, 1e-9)
    }

    @Test fun `a real Fit whole team explains every change it makes, never a bare change`() {
        val brain = BrainFixtures.usageBrain()
        val team = six(farigiraf, incineroar, TeamSlot("garchomp"))
        val r = wholeFit(brain, team)!!
        val p = fitPreview(brain, team, r.slots)
        // Every new set is proposed but one that adds nothing to the score; what is proposed never scores under the team as it was.
        assertTrue(p.members.size <= r.changed)
        if (p.members.size > 1) p.members.forEach { m -> assertTrue("${m.name} ${m.gain}", m.gain!! > 0) }
        assertEquals(p.members.sortedByDescending { it.gain }, p.members)
        assertTrue("${p.before} ${p.after}", p.after >= p.before - 1e-6)
        assertEquals(brain.score(p.proposed).total, p.after, 1e-9)
        p.members.forEach { m ->
            assertFalse(m.changes.isEmpty())
            m.changes.forEach { c -> assertFalse("${m.name} ${c.label} has no reason", c.why.isNullOrBlank()) }
            println("${m.name}: " + m.changes.joinToString(" | ") { "${it.label} ${it.old} → ${it.new}: ${it.why}" })
        }
    }

    @Test fun `a real Fit team on one slot previews only that Pokémon, with a reason per field`() {
        val brain = BrainFixtures.usageBrain()
        val team = six(farigiraf, incineroar)
        val r = fitTeam(brain, team, 1)!!
        val p = fitPreview(brain, team, team.toMutableList().also { it[1] = r.slot })
        assertTrue(p.members.all { it.slot == 1 })
        assertEquals(r.slot != team[1], p.members.isNotEmpty())
        p.members.flatMap { it.changes }.forEach { c -> assertFalse("${c.label} has no reason", c.why.isNullOrBlank()) }
        assertEquals(listOf("Farigiraf"), p.unchanged)
    }

    @Test fun `typeList names up to three types, then a count`() {
        assertEquals("Water", typeList(listOf("Water")))
        assertEquals("Water and Ground", typeList(listOf("Water", "Ground")))
        assertEquals("Water, Ground and Rock", typeList(listOf("Water", "Ground", "Rock")))
        assertEquals("Water, Ground and 2 more", typeList(listOf("Water", "Ground", "Rock", "Fire")))
    }
}
