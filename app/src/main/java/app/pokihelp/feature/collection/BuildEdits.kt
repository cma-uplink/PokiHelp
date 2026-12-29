package app.pokihelp.feature.collection

import app.pokihelp.feature.teams.legalSp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.slotWithMove

/** Longest build name (spec 6.6). */
const val BUILD_LABEL_MAX = 30

/** One-slot edits with the team editor's rules: an edit the species or data can't take leaves the slot as it was. */
class BuildEdits(private val data: GameData) {
    private fun species(s: TeamSlot) = s.speciesId?.let(data.speciesById::get)

    fun ability(s: TeamSlot, id: String): TeamSlot = if (species(s)?.let { id in abilityIds(it) } == true) s.copy(ability = id) else s
    fun item(s: TeamSlot, id: String?): TeamSlot = if (id != null && id !in data.itemsById) s else s.copy(item = id)
    fun nature(s: TeamSlot, n: Nature): TeamSlot = s.copy(nature = n)
    fun sp(s: TeamSlot, stat: Stat, value: Int): TeamSlot = s.copy(sp = withSp(s.sp, stat, value, data.rules.maxSpPerStat, data.rules.maxSpTotal))

    /** [s] with only what this data allows: an ability it no longer has becomes its first, an unknown item or a move it cannot learn goes, SP stays in the limits. */
    fun fitted(s: TeamSlot): TeamSlot {
        val sp = species(s) ?: return s
        return s.copy(
            ability = s.ability?.let { if (it in abilityIds(sp)) it else sp.abilities.slot0 }, item = s.item?.takeIf { it in data.itemsById },
            moves = s.moves.map { m -> m?.takeIf { it in sp.learnset && it in data.movesById } }, sp = legalSp(data, s.sp),
        )
    }
    fun move(s: TeamSlot, index: Int, id: String?): TeamSlot =
        if (id == null || species(s)?.learnset?.contains(id) == true) slotWithMove(s, index, id) else s
}
