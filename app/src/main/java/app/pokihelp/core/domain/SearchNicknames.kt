package app.pokihelp.core.domain

/**
 * Short names players widely use for a Pokémon, item or move, so search finds "ttar" or "lefties". Keys are the short name as
 * typed (any case, spaces and marks ignored), values the game-data names they stand for. A species name also finds its forms
 * ("zard" finds Charizard-Mega-X). Only names in the bundled data belong here: a test checks every target.
 */
object SearchNicknames {
    val ENTRIES: Map<String, List<String>> = mapOf(
        // Pokémon
        "chomp" to listOf("Garchomp"),
        "gambit" to listOf("Kingambit"),
        "incin" to listOf("Incineroar"),
        "rilla" to listOf("Rillaboom"),
        "ttar" to listOf("Tyranitar"),
        "zard" to listOf("Charizard"),
        "pult" to listOf("Dragapult"),
        "fari" to listOf("Farigiraf"),
        "faris" to listOf("Farigiraf"),
        "dnite" to listOf("Dragonite"),
        "gardy" to listOf("Gardevoir"),
        "mence" to listOf("Salamence"),
        "whimsi" to listOf("Whimsicott"),
        "volc" to listOf("Volcarona"),
        "mimi" to listOf("Mimikyu"),
        "kanga" to listOf("Kangaskhan"),
        "gyara" to listOf("Gyarados"),
        "lax" to listOf("Snorlax"),
        "aegi" to listOf("Aegislash"),
        "talon" to listOf("Talonflame"),
        "pex" to listOf("Toxapex"),
        "hatt" to listOf("Hatterene"),
        "meta" to listOf("Metagross"),
        // Items
        "specs" to listOf("Choice Specs"),
        "scarf" to listOf("Choice Scarf"),
        "band" to listOf("Choice Band"),
        "sash" to listOf("Focus Sash"),
        "lefties" to listOf("Leftovers"),
        "av" to listOf("Assault Vest"),
        "lo" to listOf("Life Orb"),
        "wp" to listOf("Weakness Policy"),
        // Moves
        "eq" to listOf("Earthquake"),
        "tr" to listOf("Trick Room"),
        "tw" to listOf("Tailwind"),
        "cc" to listOf("Close Combat"),
        "sd" to listOf("Swords Dance"),
        "np" to listOf("Nasty Plot"),
        "dd" to listOf("Dragon Dance"),
    )

    private val BY_KEY: Map<String, List<String>> =
        ENTRIES.entries.associate { (k, v) -> normalizeForSearch(k) to v.map(::normalizeForSearch) }

    /** The squashed names [query] (already squashed) stands for; empty when it is no short name. */
    fun targets(query: String): List<String> = BY_KEY[query].orEmpty()
}
