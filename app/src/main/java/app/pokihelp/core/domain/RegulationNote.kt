package app.pokihelp.core.domain

/** "Usage from Reg M-C. Pokémon new in Reg M-D have no numbers yet." when the usage regulation is not the app's; one wording everywhere. */
fun usageRegulationNote(dataRegulation: String, appRegulation: String): String? =
    if (dataRegulation.equals(appRegulation, ignoreCase = true)) null
    else "Usage from $dataRegulation. Pokémon new in $appRegulation have no numbers yet."
