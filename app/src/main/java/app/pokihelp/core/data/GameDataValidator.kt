package app.pokihelp.core.data

import app.pokihelp.core.domain.ALL_TYPES

/** Cheap mirror of the pipeline's integrity checks, run on downloaded data before use. */
object GameDataValidator {
    /** Schema 2 added the calc's move flags, weights and Fling power. Older files parse, but are refused so the bundled copy wins. */
    const val SUPPORTED_SCHEMA = 2

    fun problems(d: GameData, minLegal: Int = 300, maxLegal: Int = 500): List<String> {
        val p = mutableListOf<String>()
        if (d.schemaVersion != SUPPORTED_SCHEMA) p += "unsupported schemaVersion ${d.schemaVersion}"
        val types = ALL_TYPES.toSet()
        for (s in d.species) {
            s.types.filter { it !in types }.forEach { p += "${s.id}: unknown type $it" }
            s.learnset.filter { it !in d.movesById }.forEach { p += "${s.id}: unknown move $it" }
            listOfNotNull(s.abilities.slot0, s.abilities.slot1, s.abilities.hidden)
                .filter { it !in d.abilitiesById }.forEach { p += "${s.id}: unknown ability $it" }
            s.megaItem?.takeIf { it !in d.itemsById }?.let { p += "${s.id}: unknown item $it" }
        }
        val legal = d.species.count { !it.isUpcoming }
        if (legal !in minLegal..maxLegal) p += "legal species count $legal outside $minLegal-$maxLegal"
        return p
    }
}
